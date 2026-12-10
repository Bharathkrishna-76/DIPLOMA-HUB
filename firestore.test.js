const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_A_UID = "student_a_101";
const STUDENT_B_UID = "student_b_202";
const STAFF_UID = "staff_cse_301";
const ADMIN_UID = "super_admin_999";
const ADMIN_EMAIL = "echo.cloud76@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validUserPayload(uid, email, role = "STUDENT", active = true) {
  const ts = pastDate(10000);
  return {
    uid,
    displayName: "Test User",
    email,
    role,
    active,
    stateId: "maharashtra",
    boardId: "msbte",
    collegeId: "gpm_mumbai",
    branchId: "cse",
    semester: 3,
    onboardingCompleted: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMaterialPayload(uploadedBy, status = "PENDING", branchId = "cse") {
  const ts = pastDate(10000);
  return {
    title: "Data Structures Unit 1 Notes",
    description: "Complete handwritten and typed diploma lecture notes covering stacks and queues.",
    category: "NOTES",
    stateId: "maharashtra",
    boardId: "msbte",
    collegeId: "gpm_mumbai",
    branchId,
    branchName: "Computer Science Engineering",
    semester: 3,
    subjectId: "cs301",
    subjectName: "Data Structures Using C",
    subjectCode: "CS301",
    visibilityScope: "BOARD",
    driveFileId: "drive_file_abc123",
    fileName: "ds_unit1.pdf",
    fileSizeBytes: 1024000,
    mimeType: "application/pdf",
    uploadedBy,
    publisherName: "Prof. Sharma",
    uploadedAt: ts,
    status,
    rejectionReason: "",
    approvedBy: status === "PUBLISHED" ? ADMIN_UID : "",
    viewCount: 0,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("materials").where("status", "==", "PUBLISHED").get());
  await assertFails(unauthDb.collection("branches").where("active", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(STUDENT_A_UID).get());
  await assertFails(unauthDb.collection("auditLogs").get());
});

test("Email spoofing attack without email_verified fails admin access", async () => {
  const spoofedDb = testEnv
    .authenticatedContext("attacker_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofedDb.collection("branches").doc("cse").set({
      name: "Computer Science Engineering",
      shortCode: "CSE",
      description: "Core CSE branch",
      totalSemesters: 6,
      active: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Student self-registration enforces STUDENT role and blocks privilege escalation & ghost fields", async () => {
  const studentDb = testEnv
    .authenticatedContext(STUDENT_A_UID, { email: "studentA@example.com", email_verified: true })
    .firestore();

  // Valid STUDENT registration succeeds
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_A_UID).set(
      validUserPayload(STUDENT_A_UID, "studentA@example.com", "STUDENT", true)
    )
  );

  // Student updating allowed academic preferences succeeds
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_A_UID).update({
      semester: 4,
      branchId: "ece",
      updatedAt: pastDate(1000),
    })
  );

  // Student attempting role escalation fails
  await assertFails(
    studentDb.collection("users").doc(STUDENT_A_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: pastDate(500),
    })
  );

  // Shadow update with ghost field fails
  await assertFails(
    studentDb.collection("users").doc(STUDENT_A_UID).update({
      isVerified: true,
      updatedAt: pastDate(500),
    })
  );

  // Student B cannot self-register as STAFF
  const studentBDb = testEnv
    .authenticatedContext(STUDENT_B_UID, { email: "studentB@example.com", email_verified: true })
    .firestore();
  await assertFails(
    studentBDb.collection("users").doc(STUDENT_B_UID).set(
      validUserPayload(STUDENT_B_UID, "studentB@example.com", "STAFF", true)
    )
  );
});

test("PII Isolation: Student cannot read another student's profile", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(STUDENT_B_UID).set(
      validUserPayload(STUDENT_B_UID, "studentB@example.com", "STUDENT", true)
    );
  });

  const studentADb = testEnv
    .authenticatedContext(STUDENT_A_UID, { email: "studentA@example.com", email_verified: true })
    .firestore();

  await assertFails(studentADb.collection("users").doc(STUDENT_B_UID).get());
  await assertFails(studentADb.collection("users").get());
});

test("Materials RBAC: Student reads only PUBLISHED; cannot read PENDING or upload", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("materials").doc("mat_pub").set(
      validMaterialPayload(STAFF_UID, "PUBLISHED", "cse")
    );
    await db.collection("materials").doc("mat_pending").set(
      validMaterialPayload(STAFF_UID, "PENDING", "cse")
    );
  });

  const studentDb = testEnv
    .authenticatedContext(STUDENT_A_UID, { email: "studentA@example.com", email_verified: true })
    .firestore();

  // Filtered Kotlin query succeeds
  await assertSucceeds(studentDb.collection("materials").where("status", "==", "PUBLISHED").get());
  await assertSucceeds(studentDb.collection("materials").doc("mat_pub").get());

  // Unfiltered query or PENDING material read fails
  await assertFails(studentDb.collection("materials").get());
  await assertFails(studentDb.collection("materials").doc("mat_pending").get());

  // Student cannot upload material
  await assertFails(
    studentDb.collection("materials").doc("mat_student_upload").set(
      validMaterialPayload(STUDENT_A_UID, "PENDING", "cse")
    )
  );
});

test("Staff RBAC: Can submit PENDING for assigned branch, edit own PENDING, NEVER self-approve or exceed scope", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_UID).set(
      validUserPayload(STAFF_UID, "staff@college.edu", "STAFF", true)
    );
    await db.collection("staffAssignments").doc(STAFF_UID).set({
      staffUid: STAFF_UID,
      staffName: "Prof. Sharma",
      staffEmail: "staff@college.edu",
      stateIds: ["maharashtra"],
      boardIds: ["msbte"],
      collegeIds: ["gpm_mumbai"],
      branchIds: ["cse"],
      canEditOwnPending: true,
      canReplaceOwn: true,
      active: true,
      assignedBy: ADMIN_UID,
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    });
  });

  const staffDb = testEnv
    .authenticatedContext(STAFF_UID, { email: "staff@college.edu", email_verified: true })
    .firestore();

  // Staff submits PENDING material for assigned branch 'cse' -> succeeds
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_staff_1").set(
      validMaterialPayload(STAFF_UID, "PENDING", "cse")
    )
  );

  // Staff tries to submit directly as PUBLISHED -> fails
  await assertFails(
    staffDb.collection("materials").doc("mat_staff_pub").set(
      validMaterialPayload(STAFF_UID, "PUBLISHED", "cse")
    )
  );

  // Staff tries to submit for unassigned branch 'mech' -> fails
  await assertFails(
    staffDb.collection("materials").doc("mat_staff_mech").set(
      validMaterialPayload(STAFF_UID, "PENDING", "mech")
    )
  );

  // Staff updates own PENDING submission keeping PENDING -> succeeds
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_staff_1").update({
      title: "Data Structures Unit 1 Revised Notes",
      updatedAt: pastDate(1000),
    })
  );

  // Staff attempts to self-approve -> fails
  await assertFails(
    staffDb.collection("materials").doc("mat_staff_1").update({
      status: "PUBLISHED",
      approvedBy: STAFF_UID,
      updatedAt: pastDate(500),
    })
  );

  // Staff can list own uploads matching Kotlin query
  await assertSucceeds(
    staffDb.collection("materials").where("uploadedBy", "==", STAFF_UID).get()
  );
});

test("Super Admin governance: manages academic catalog, approves materials, writes audit logs", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("materials").doc("mat_pending_1").set(
      validMaterialPayload(STAFF_UID, "PENDING", "cse")
    );
  });

  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Add branch
  await assertSucceeds(
    adminDb.collection("branches").doc("cse").set({
      name: "Computer Science Engineering",
      shortCode: "CSE",
      description: "Diploma in Computer Science Engineering",
      totalSemesters: 6,
      active: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Approve pending material
  await assertSucceeds(
    adminDb.collection("materials").doc("mat_pending_1").update({
      status: "PUBLISHED",
      approvedBy: ADMIN_UID,
      approvedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Create audit log (append-only)
  await assertSucceeds(
    adminDb.collection("auditLogs").doc("log_1").set({
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      actorRole: "SUPER_ADMIN",
      action: "APPROVE_MATERIAL",
      targetType: "material",
      targetId: "mat_pending_1",
      summary: "Approved Data Structures Unit 1 Notes",
      createdAt: pastDate(1000),
    })
  );

  // Audit logs cannot be modified or deleted even by Admin
  await assertFails(
    adminDb.collection("auditLogs").doc("log_1").update({ summary: "Tampered" })
  );
  await assertFails(adminDb.collection("auditLogs").doc("log_1").delete());
});

test("Bookmarks isolation: Student manages only own bookmarks on existing materials", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("materials").doc("mat_pub").set(
      validMaterialPayload(STAFF_UID, "PUBLISHED", "cse")
    );
  });

  const studentADb = testEnv
    .authenticatedContext(STUDENT_A_UID, { email: "studentA@example.com", email_verified: true })
    .firestore();
  const studentBDb = testEnv
    .authenticatedContext(STUDENT_B_UID, { email: "studentB@example.com", email_verified: true })
    .firestore();

  const bmId = `${STUDENT_A_UID}_mat_pub`;
  await assertSucceeds(
    studentADb.collection("bookmarks").doc(bmId).set({
      userId: STUDENT_A_UID,
      materialId: "mat_pub",
      materialTitle: "Data Structures Unit 1 Notes",
      subjectName: "Data Structures Using C",
      branchName: "Computer Science Engineering",
      semester: 3,
      category: "NOTES",
      createdAt: pastDate(1000),
    })
  );

  // Scoped query succeeds; unfiltered query fails
  await assertSucceeds(
    studentADb.collection("bookmarks").where("userId", "==", STUDENT_A_UID).get()
  );
  await assertFails(studentADb.collection("bookmarks").get());

  // Cross-user read & delete fail
  await assertFails(studentBDb.collection("bookmarks").doc(bmId).get());
  await assertFails(studentBDb.collection("bookmarks").doc(bmId).delete());

  // Owner delete succeeds
  await assertSucceeds(studentADb.collection("bookmarks").doc(bmId).delete());
});

test("Verified Gmail Staff Invites: Super Admin approves valid Gmail; non-Gmail and unverified claims are blocked", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const staffGmail = "prof.verma@gmail.com";
  const newStaffUid = "staff_invited_404";

  // Super Admin approves a verified Gmail invite -> succeeds
  await assertSucceeds(
    adminDb.collection("staffInvites").doc(staffGmail).set({
      email: staffGmail,
      displayName: "Prof. Verma",
      branchIds: ["cse", "ece"],
      gmailVerified: true,
      status: "APPROVED",
      invitedBy: ADMIN_UID,
      claimedByUid: "",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Non-Gmail address is rejected even for Super Admin
  await assertFails(
    adminDb.collection("staffInvites").doc("prof.verma@yahoo.com").set({
      email: "prof.verma@yahoo.com",
      displayName: "Prof. Verma",
      branchIds: ["cse"],
      gmailVerified: true,
      status: "APPROVED",
      invitedBy: ADMIN_UID,
      claimedByUid: "",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Unverified Gmail invite (gmailVerified: false) is rejected
  await assertFails(
    adminDb.collection("staffInvites").doc("unverified.user@gmail.com").set({
      email: "unverified.user@gmail.com",
      displayName: "Unverified",
      branchIds: ["cse"],
      gmailVerified: false,
      status: "APPROVED",
      invitedBy: ADMIN_UID,
      claimedByUid: "",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Student cannot create or list staffInvites
  const studentDb = testEnv
    .authenticatedContext(STUDENT_A_UID, { email: "randomstudent@gmail.com", email_verified: true })
    .firestore();
  await assertFails(studentDb.collection("staffInvites").get());
  await assertFails(studentDb.collection("staffInvites").doc(staffGmail).get());

  // Unverified token with matching Gmail CANNOT claim STAFF role
  const unverifiedClaimerDb = testEnv
    .authenticatedContext("spoof_staff_uid", { email: staffGmail, email_verified: false })
    .firestore();
  await assertFails(
    unverifiedClaimerDb.collection("users").doc("spoof_staff_uid").set(
      validUserPayload("spoof_staff_uid", staffGmail, "STAFF", true)
    )
  );

  // Verified Google Sign-In matching APPROVED invite claims STAFF role, initial assignment, and marks invite CLAIMED
  const invitedStaffDb = testEnv
    .authenticatedContext(newStaffUid, { email: staffGmail, email_verified: true })
    .firestore();

  await assertSucceeds(invitedStaffDb.collection("staffInvites").doc(staffGmail).get());
  await assertSucceeds(
    invitedStaffDb.collection("users").doc(newStaffUid).set(
      validUserPayload(newStaffUid, staffGmail, "STAFF", true)
    )
  );
  await assertSucceeds(
    invitedStaffDb.collection("staffAssignments").doc(newStaffUid).set({
      staffUid: newStaffUid,
      staffName: "Prof. Verma",
      staffEmail: staffGmail,
      stateIds: [],
      boardIds: [],
      collegeIds: [],
      branchIds: ["cse", "ece"],
      canEditOwnPending: true,
      canReplaceOwn: true,
      active: true,
      assignedBy: ADMIN_UID,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    invitedStaffDb.collection("staffInvites").doc(staffGmail).update({
      status: "CLAIMED",
      claimedByUid: newStaffUid,
      updatedAt: pastDate(1000),
    })
  );

  // Uninvited Student CANNOT self-promote to STAFF via update
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_A_UID).set(
      validUserPayload(STUDENT_A_UID, "randomstudent@gmail.com", "STUDENT", true)
    )
  );
  await assertFails(
    studentDb.collection("users").doc(STUDENT_A_UID).update({
      role: "STAFF",
      onboardingCompleted: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Custom categories, optional institutions, and student detailed profile fields", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const studentDb = testEnv
    .authenticatedContext(STUDENT_A_UID, { email: "studentA@gmail.com", email_verified: true })
    .firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_UID).set(
      validUserPayload(STAFF_UID, "staff@gmail.com", "STAFF", true)
    );
    await db.collection("staffAssignments").doc(STAFF_UID).set({
      staffUid: STAFF_UID,
      staffName: "Prof. Sharma",
      staffEmail: "staff@gmail.com",
      stateIds: [],
      boardIds: [],
      collegeIds: [],
      branchIds: ["cse"],
      canEditOwnPending: true,
      canReplaceOwn: true,
      active: true,
      assignedBy: ADMIN_UID,
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    });
  });

  const staffDb = testEnv
    .authenticatedContext(STAFF_UID, { email: "staff@gmail.com", email_verified: true })
    .firestore();

  // Admin can add optional institution without stateId/boardId
  await assertSucceeds(
    adminDb.collection("colleges").doc("inst_demo").set({
      name: "Central Technical Institute",
      code: "CTI",
      stateId: "",
      boardId: "",
      city: "Metro",
      active: true,
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );

  // Admin and Active Staff can create custom categories; Students cannot
  await assertSucceeds(
    adminDb.collection("categories").doc("formula_sheets").set({
      name: "Formula Sheets",
      code: "FORMULA_SHEETS",
      description: "Quick revision formulas",
      createdBy: ADMIN_UID,
      active: true,
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    staffDb.collection("categories").doc("micro_projects").set({
      name: "Micro Projects",
      code: "MICRO_PROJECTS",
      description: "Project guidelines",
      createdBy: STAFF_UID,
      active: true,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    studentDb.collection("categories").doc("student_cat").set({
      name: "Student Cat",
      code: "STUDENT_CAT",
      description: "",
      createdBy: STUDENT_A_UID,
      active: true,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Staff can submit material using a custom category
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_custom_cat").set({
      ...validMaterialPayload(STAFF_UID, "PENDING", "cse"),
      category: "MICRO_PROJECTS",
    })
  );

  // Student can save first-time detailed profile (mobileNumber, collegeName, courseName)
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_A_UID).set(
      validUserPayload(STUDENT_A_UID, "studentA@gmail.com", "STUDENT", true)
    )
  );
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_A_UID).update({
      displayName: "Aarav Kumar",
      mobileNumber: "9876543210",
      collegeName: "Central Technical Institute",
      courseName: "Diploma in Computer Science",
      semester: 4,
      onboardingCompleted: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("Multi-format study materials: PDF, Word, PowerPoint, and Jupyter Notebook allowed; executable/disallowed MIME rejected", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_UID).set(
      validUserPayload(STAFF_UID, "staff@gmail.com", "STAFF", true)
    );
    await db.collection("staffAssignments").doc(STAFF_UID).set({
      staffUid: STAFF_UID,
      staffName: "Prof. Sharma",
      staffEmail: "staff@gmail.com",
      stateIds: [],
      boardIds: [],
      collegeIds: [],
      branchIds: ["cse"],
      canEditOwnPending: true,
      canReplaceOwn: true,
      active: true,
      assignedBy: ADMIN_UID,
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    });
  });

  const staffDb = testEnv
    .authenticatedContext(STAFF_UID, { email: "staff@gmail.com", email_verified: true })
    .firestore();

  const allowedFormats = [
    { id: "mat_docx", fileName: "unit1_notes.docx", mimeType: "application/vnd.openxmlformats-officedocument.wordprocessingml.document" },
    { id: "mat_pptx", fileName: "unit2_slides.pptx", mimeType: "application/vnd.openxmlformats-officedocument.presentationml.presentation" },
    { id: "mat_ipynb", fileName: "lab1_python.ipynb", mimeType: "application/x-ipynb+json" },
    { id: "mat_ipynb_json", fileName: "lab2_python.ipynb", mimeType: "application/json" },
  ];

  for (const fmt of allowedFormats) {
    await assertSucceeds(
      staffDb.collection("materials").doc(fmt.id).set({
        ...validMaterialPayload(STAFF_UID, "PENDING", "cse"),
        driveOwnerEmail: ADMIN_EMAIL,
        driveFolderPath: "Diploma Study Hub/CSE/Semester 3/NOTES",
        fileName: fmt.fileName,
        mimeType: fmt.mimeType,
      })
    );
  }

  // Staff replacing own PENDING document with another allowed format succeeds
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_docx").update({
      fileName: "unit1_revised.pptx",
      mimeType: "application/vnd.openxmlformats-officedocument.presentationml.presentation",
      updatedAt: pastDate(1000),
    })
  );

  // Disallowed executable or HTML MIME types are rejected even for Super Admin
  await assertFails(
    adminDb.collection("materials").doc("mat_bad_exe").set({
      ...validMaterialPayload(ADMIN_UID, "PUBLISHED", "cse"),
      fileName: "payload.exe",
      mimeType: "application/x-msdownload",
    })
  );
  await assertFails(
    staffDb.collection("materials").doc("mat_bad_html").set({
      ...validMaterialPayload(STAFF_UID, "PENDING", "cse"),
      fileName: "index.html",
      mimeType: "text/html",
    })
  );
});

test("Staff upload enforces registered-branch-only default and canUploadAnyBranch Admin toggle", async () => {
  const UNASSIGNED_STAFF_UID = "staff_no_assignment_1";
  const RESTRICTED_STAFF_UID = "staff_branch_restricted_1";
  const ANY_BRANCH_STAFF_UID = "staff_any_branch_1";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(UNASSIGNED_STAFF_UID).set(
      validUserPayload(UNASSIGNED_STAFF_UID, "bharath7676krishna@gmail.com", "STAFF", true)
    );
    await db.collection("users").doc(RESTRICTED_STAFF_UID).set(
      validUserPayload(RESTRICTED_STAFF_UID, "faculty.cse@gmail.com", "STAFF", true)
    );
    await db.collection("users").doc(ANY_BRANCH_STAFF_UID).set(
      validUserPayload(ANY_BRANCH_STAFF_UID, "faculty.lead@gmail.com", "STAFF", true)
    );
    await db.collection("staffAssignments").doc(RESTRICTED_STAFF_UID).set({
      staffUid: RESTRICTED_STAFF_UID,
      staffEmail: "faculty.cse@gmail.com",
      branchIds: ["cse"],
      canUploadAnyBranch: false,
      active: true,
      assignedBy: ADMIN_UID,
      updatedAt: pastDate(10000),
    });
    await db.collection("staffAssignments").doc(ANY_BRANCH_STAFF_UID).set({
      staffUid: ANY_BRANCH_STAFF_UID,
      staffEmail: "faculty.lead@gmail.com",
      branchIds: ["cse"],
      canUploadAnyBranch: true,
      active: true,
      assignedBy: ADMIN_UID,
      updatedAt: pastDate(10000),
    });
    await db.collection("branches").doc("cse").set({
      name: "Computer Science Engineering",
      shortCode: "CSE",
      description: "CSE Branch",
      totalSemesters: 6,
      active: true,
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    });
  });

  const unassignedDb = testEnv
    .authenticatedContext(UNASSIGNED_STAFF_UID, {
      email: "bharath7676krishna@gmail.com",
      email_verified: true,
    })
    .firestore();
  const restrictedDb = testEnv
    .authenticatedContext(RESTRICTED_STAFF_UID, {
      email: "faculty.cse@gmail.com",
      email_verified: true,
    })
    .firestore();
  const anyBranchDb = testEnv
    .authenticatedContext(ANY_BRANCH_STAFF_UID, {
      email: "faculty.lead@gmail.com",
      email_verified: true,
    })
    .firestore();

  // Unassigned staff can still list own uploads and active branches
  await assertSucceeds(
    unassignedDb.collection("materials").where("uploadedBy", "==", UNASSIGNED_STAFF_UID).get()
  );
  await assertSucceeds(
    unassignedDb.collection("branches").where("active", "==", true).get()
  );
  // Without an active staffAssignment, uploading is DENIED
  await assertFails(
    unassignedDb.collection("materials").doc("mat_unassigned_1").set(
      validMaterialPayload(UNASSIGNED_STAFF_UID, "PENDING", "cse")
    )
  );

  // Restricted staff (canUploadAnyBranch == false) can upload ONLY to registered branch ("cse")
  await assertSucceeds(
    restrictedDb.collection("materials").doc("mat_restricted_cse").set(
      validMaterialPayload(RESTRICTED_STAFF_UID, "PENDING", "cse")
    )
  );
  await assertFails(
    restrictedDb.collection("materials").doc("mat_restricted_mech").set(
      validMaterialPayload(RESTRICTED_STAFF_UID, "PENDING", "mech")
    )
  );
  // Still cannot self-publish directly
  await assertFails(
    restrictedDb.collection("materials").doc("mat_restricted_pub").set(
      validMaterialPayload(RESTRICTED_STAFF_UID, "PUBLISHED", "cse")
    )
  );

  // Staff with Admin-enabled canUploadAnyBranch == true can upload PENDING to ANY branch
  await assertSucceeds(
    anyBranchDb.collection("materials").doc("mat_any_mech").set(
      validMaterialPayload(ANY_BRANCH_STAFF_UID, "PENDING", "mech")
    )
  );
  await assertSucceeds(
    anyBranchDb.collection("materials").doc("mat_any_ece").set(
      validMaterialPayload(ANY_BRANCH_STAFF_UID, "PENDING", "ece")
    )
  );
  // Still cannot list all materials without uploadedBy/PUBLISHED filter
  await assertFails(anyBranchDb.collection("materials").get());
});

test("Students can update own reading & active telemetry fields without role escalation; Super Admin can list all students", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STUDENT_A_UID).set(
      validUserPayload(STUDENT_A_UID, "student@gmail.com", "STUDENT", true)
    );
    await db.collection("users").doc(ADMIN_UID).set(
      validUserPayload(ADMIN_UID, ADMIN_EMAIL, "SUPER_ADMIN", true)
    );
  });

  const studentDb = testEnv
    .authenticatedContext(STUDENT_A_UID, { email: "student@gmail.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Student updates own telemetry fields cleanly
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_A_UID).update({
      totalActiveMinutes: 45,
      totalReadingMinutes: 28,
      documentsReadCount: 4,
      lastReadTitle: "Operating Systems Unit 1 Notes",
      lastActiveAt: pastDate(500),
      lastReadAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Negative telemetry values are rejected
  await assertFails(
    studentDb.collection("users").doc(STUDENT_A_UID).update({
      totalReadingMinutes: -5,
      updatedAt: pastDate(400),
    })
  );

  // Student cannot sneak role escalation alongside telemetry
  await assertFails(
    studentDb.collection("users").doc(STUDENT_A_UID).update({
      totalActiveMinutes: 50,
      role: "SUPER_ADMIN",
      updatedAt: pastDate(300),
    })
  );

  // Super Admin can read all user profiles with telemetry for Analytics & CSV reports
  await assertSucceeds(adminDb.collection("users").get());
});

test("Built-in cloud vault binary chunks enforce parent material RBAC and clean rollback", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_UID).set(
      validUserPayload(STAFF_UID, "staff@gmail.com", "STAFF", true)
    );
    await db.collection("staffAssignments").doc(STAFF_UID).set({
      staffUid: STAFF_UID,
      staffName: "Prof. Sharma",
      staffEmail: "staff@gmail.com",
      stateIds: [],
      boardIds: [],
      collegeIds: [],
      branchIds: ["cse"],
      canUploadAnyBranch: false,
      canEditOwnPending: true,
      canReplaceOwn: true,
      active: true,
      assignedBy: ADMIN_UID,
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    });
    await db.collection("users").doc(STUDENT_A_UID).set(
      validUserPayload(STUDENT_A_UID, "studentA@gmail.com", "STUDENT", true)
    );
  });

  const staffDb = testEnv
    .authenticatedContext(STAFF_UID, { email: "staff@gmail.com", email_verified: true })
    .firestore();
  const studentDb = testEnv
    .authenticatedContext(STUDENT_A_UID, { email: "studentA@gmail.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const { createRequire } = require("node:module");
  const rutRequire = createRequire(require.resolve("@firebase/rules-unit-testing"));
  const compatFirebase = rutRequire("firebase/compat/app").default;
  rutRequire("firebase/compat/firestore");
  const pdfBytes = compatFirebase.firestore.Blob.fromUint8Array(new Uint8Array([37, 80, 68, 70, 45, 49, 46, 52]));

  // Staff creates PENDING material in assigned branch and writes binary chunk 0000
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_vault_1").set({
      ...validMaterialPayload(STAFF_UID, "PENDING", "cse"),
      driveFileId: "firestore:mat_vault_1",
    })
  );
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_vault_1").collection("chunks").doc("0000").set({
      index: 0,
      totalChunks: 1,
      data: pdfBytes,
      uploadedBy: STAFF_UID,
    })
  );

  // Student CANNOT read chunks of PENDING material or write/delete chunks
  await assertFails(
    studentDb.collection("materials").doc("mat_vault_1").collection("chunks").doc("0000").get()
  );
  await assertFails(
    studentDb.collection("materials").doc("mat_vault_1").collection("chunks").get()
  );
  await assertFails(
    studentDb.collection("materials").doc("mat_vault_1").collection("chunks").doc("0001").set({
      index: 1,
      totalChunks: 2,
      data: pdfBytes,
      uploadedBy: STUDENT_A_UID,
    })
  );

  // Super Admin approves material -> Student CAN now read binary chunks
  await assertSucceeds(
    adminDb.collection("materials").doc("mat_vault_1").update({
      status: "PUBLISHED",
      approvedBy: ADMIN_UID,
      approvedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    studentDb.collection("materials").doc("mat_vault_1").collection("chunks").get()
  );

  // Staff CANNOT overwrite or delete chunks after material is PUBLISHED
  await assertFails(
    staffDb.collection("materials").doc("mat_vault_1").collection("chunks").doc("0000").delete()
  );

  // Staff CAN roll back (delete) their own PENDING material + chunks if upload fails mid-way
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_vault_rollback").set({
      ...validMaterialPayload(STAFF_UID, "PENDING", "cse"),
      driveFileId: "firestore:mat_vault_rollback",
    })
  );
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_vault_rollback").collection("chunks").doc("0000").set({
      index: 0,
      totalChunks: 2,
      data: pdfBytes,
      uploadedBy: STAFF_UID,
    })
  );
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_vault_rollback").collection("chunks").doc("0000").delete()
  );
  await assertSucceeds(
    staffDb.collection("materials").doc("mat_vault_rollback").delete()
  );
});


