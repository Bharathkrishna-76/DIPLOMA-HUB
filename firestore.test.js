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
