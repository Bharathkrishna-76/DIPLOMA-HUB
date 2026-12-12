package com.diplomastudyhub

import com.diplomastudyhub.admin.AdminAnalyticsSnapshot
import com.diplomastudyhub.admin.AdminReportExporter
import com.diplomastudyhub.admin.DistributionCount
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.StaffAssignment
import com.diplomastudyhub.core.model.StateType
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.model.VisibilityScope
import com.diplomastudyhub.core.util.IndiaAcademicCatalogSeed
import com.diplomastudyhub.security.FileUploadValidator
import com.diplomastudyhub.security.GmailValidationResult
import com.diplomastudyhub.security.GmailVerifier
import com.diplomastudyhub.security.RoleGuard
import com.diplomastudyhub.updater.GitHubReleaseUpdater
import com.diplomastudyhub.updater.SemVerComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndCatalogUnitTest {

    private val activeStudent = UserProfile(
        uid = "student_1",
        displayName = "Aarav Sharma",
        email = "aarav@example.edu.in",
        role = UserRole.STUDENT.name,
        active = true,
        stateId = "maharashtra",
        boardId = "msbte",
        collegeId = "gp_pune",
        branchId = "cse",
        semester = 3,
    )

    private val activeStaff = UserProfile(
        uid = "staff_1",
        displayName = "Prof. Kulkarni",
        email = "kulkarni@polytechnic.edu.in",
        role = UserRole.STAFF.name,
        active = true,
    )

    private val superAdmin = UserProfile(
        uid = "admin_1",
        displayName = "Super Admin",
        email = RoleGuard.BOOTSTRAPPED_ADMIN_EMAIL,
        role = UserRole.SUPER_ADMIN.name,
        active = true,
    )

    private val publishedNationalMaterial = StudyMaterial(
        id = "mat_1",
        title = "Data Structures Notes Unit 1",
        branchId = "cse",
        semester = 3,
        subjectId = "ds301",
        visibilityScope = VisibilityScope.NATIONAL.name,
        status = MaterialStatus.PUBLISHED.name,
        uploadedBy = "staff_1",
    )

    @Test
    fun indiaCatalogContainsAll28StatesAnd8UnionTerritories() {
        val states = IndiaAcademicCatalogSeed.allStatesAndUTs.filter { it.type == StateType.STATE }
        val uts = IndiaAcademicCatalogSeed.allStatesAndUTs.filter { it.type == StateType.UNION_TERRITORY }
        assertEquals(28, states.size)
        assertEquals(8, uts.size)
        assertEquals(36, IndiaAcademicCatalogSeed.allStatesAndUTs.size)
    }

    @Test
    fun roleGuardBlocksStudentsFromStaffAndAdminDashboards() {
        assertFalse(RoleGuard.canAccessStaffDashboard(activeStudent))
        assertFalse(RoleGuard.canAccessAdminDashboard(activeStudent))
        assertTrue(RoleGuard.canAccessStaffDashboard(activeStaff))
        assertFalse(RoleGuard.canAccessAdminDashboard(activeStaff))
        assertTrue(RoleGuard.canAccessStaffDashboard(superAdmin))
        assertTrue(RoleGuard.canAccessAdminDashboard(superAdmin))
    }

    @Test
    fun roleGuardBlocksSuspendedUsersAndUnpublishedMaterialsForStudents() {
        val suspendedStudent = activeStudent.copy(active = false)
        assertFalse(RoleGuard.canReadMaterial(suspendedStudent, publishedNationalMaterial))

        val pendingMaterial = publishedNationalMaterial.copy(status = MaterialStatus.PENDING.name)
        assertFalse(RoleGuard.canReadMaterial(activeStudent, pendingMaterial))
        assertTrue(RoleGuard.canReadMaterial(activeStaff, pendingMaterial))
        assertTrue(RoleGuard.canReadMaterial(superAdmin, pendingMaterial))
    }

    @Test
    fun roleGuardEnforcesVisibilityScopesForStudents() {
        val otherStateMaterial = publishedNationalMaterial.copy(
            visibilityScope = VisibilityScope.STATE.name,
            stateId = "karnataka",
        )
        val sameBoardMaterial = publishedNationalMaterial.copy(
            visibilityScope = VisibilityScope.BOARD.name,
            boardId = "msbte",
        )
        val otherCollegeMaterial = publishedNationalMaterial.copy(
            visibilityScope = VisibilityScope.COLLEGE.name,
            collegeId = "gp_mumbai",
        )

        assertFalse(RoleGuard.canReadMaterial(activeStudent, otherStateMaterial))
        assertTrue(RoleGuard.canReadMaterial(activeStudent, sameBoardMaterial))
        assertFalse(RoleGuard.canReadMaterial(activeStudent, otherCollegeMaterial))
    }

    @Test
    fun staffBranchAssignmentAndSubmissionEditRulesEnforced() {
        val restrictedAssignment = StaffAssignment(
            staffUid = "staff_1",
            branchIds = listOf("cse", "ce"),
            canUploadAnyBranch = false,
            active = true,
        )
        assertTrue(RoleGuard.canStaffUploadToBranch(restrictedAssignment, "cse"))
        assertFalse(RoleGuard.canStaffUploadToBranch(restrictedAssignment, "mech"))
        assertFalse(RoleGuard.canStaffUploadToBranch(restrictedAssignment.copy(active = false), "cse"))
        // Missing assignment or empty branchIds with canUploadAnyBranch = false MUST be denied
        assertFalse(RoleGuard.canStaffUploadToBranch(null, "cse"))
        assertFalse(RoleGuard.canStaffUploadToBranch(restrictedAssignment.copy(branchIds = emptyList()), "cse"))
        assertFalse(RoleGuard.canStaffUploadToBranch(null, ""))

        // Admin-enabled canUploadAnyBranch allows any non-blank branch when active
        val anyBranchAssignment = restrictedAssignment.copy(canUploadAnyBranch = true)
        assertTrue(RoleGuard.canStaffUploadToBranch(anyBranchAssignment, "mech"))
        assertTrue(RoleGuard.canStaffUploadToBranch(anyBranchAssignment.copy(branchIds = emptyList()), "ece"))
        assertFalse(RoleGuard.canStaffUploadToBranch(anyBranchAssignment.copy(active = false), "mech"))

        val pendingOwn = publishedNationalMaterial.copy(status = MaterialStatus.PENDING.name)
        val rejectedOwn = publishedNationalMaterial.copy(status = MaterialStatus.REJECTED.name)
        assertTrue(RoleGuard.canStaffEditSubmission(activeStaff, pendingOwn))
        assertTrue(RoleGuard.canStaffEditSubmission(activeStaff, rejectedOwn))
        assertFalse(RoleGuard.canStaffEditSubmission(activeStaff, publishedNationalMaterial))
    }

    @Test
    fun adminReportExporterBuildsValidRfc4180CsvAndFormatsDurations() {
        assertEquals("0m", AdminReportExporter.formatDurationMinutes(0L))
        assertEquals("45m", AdminReportExporter.formatDurationMinutes(45L))
        assertEquals("2h", AdminReportExporter.formatDurationMinutes(120L))
        assertEquals("2h 15m", AdminReportExporter.formatDurationMinutes(135L))

        assertEquals("\"Hello, \"\"World\"\"\"", AdminReportExporter.escapeCsv("Hello, \"World\""))
        assertEquals("'=SUM(A1:A2)", AdminReportExporter.escapeCsv("=SUM(A1:A2)"))

        val studentWithTelemetry = activeStudent.copy(
            displayName = "Aarav, \"Topper\" Sharma",
            mobileNumber = "9876543210",
            collegeName = "Gov Polytechnic, Pune",
            totalActiveMinutes = 130L,
            totalReadingMinutes = 85L,
            documentsReadCount = 7L,
            lastReadTitle = "OS Unit 1 Notes",
        )
        val branches = listOf(BranchEntity(id = "cse", name = "Computer Science", shortCode = "CSE"))
        val colleges = listOf(CollegeEntity(id = "gp_pune", name = "Gov Polytechnic, Pune"))

        val studentsCsv = AdminReportExporter.buildStudentsCsv(
            students = listOf(studentWithTelemetry),
            branches = branches,
            colleges = colleges,
        )
        assertTrue(studentsCsv.startsWith("\uFEFFUID,Full Name,Email"))
        assertTrue(studentsCsv.contains("\"Aarav, \"\"Topper\"\" Sharma\""))
        assertTrue(studentsCsv.contains(",130,85,7,"))
        assertTrue(studentsCsv.contains("OS Unit 1 Notes"))

        val summaryCsv = AdminReportExporter.buildAnalyticsSummaryCsv(
            AdminAnalyticsSnapshot(
                totalStudents = 12,
                activeStudents = 11,
                totalActiveMinutes = 600L,
                totalReadingMinutes = 320L,
                totalDocumentsRead = 42L,
                totalStaff = 3,
                anyBranchStaffCount = 1,
                branchRestrictedStaffCount = 2,
                studentsByBranch = listOf(DistributionCount("cse", "CSE — Computer Science", 12)),
            )
        )
        assertTrue(summaryCsv.contains("Enrollment,Total Enrolled Students,12"))
        assertTrue(summaryCsv.contains("Staff Governance,Any-Branch Upload Enabled,1"))
        assertTrue(summaryCsv.contains("Staff Governance,Assigned-Branch Restricted,2"))

        val materialsCsv = AdminReportExporter.buildMaterialsCsv(listOf(publishedNationalMaterial.copy(viewCount = 19L)))
        assertTrue(materialsCsv.contains("Data Structures Notes Unit 1"))
        assertTrue(materialsCsv.contains(",19,"))
    }

    @Test
    fun fileUploadValidatorRejectsInvalidHeadersAndOversizedPdfs() {
        val validHeader = "%PDF-1.7".toByteArray(Charsets.US_ASCII)
        val invalidHeader = "PK\u0003\u0004".toByteArray(Charsets.US_ASCII)

        val validResult = FileUploadValidator.validateMetadataAndFile(
            title = "Operating Systems Question Bank",
            description = "Semester 4 important questions",
            branchId = "cse",
            subjectId = "os401",
            semester = 4,
            visibilityScope = VisibilityScope.STATE,
            stateId = "maharashtra",
            boardId = "",
            collegeId = "",
            fileName = "os_questions.pdf",
            mimeType = "application/pdf",
            fileSizeBytes = 1024L * 512L,
            headerBytes = validHeader,
            maxSizeMb = 25,
        )
        assertTrue(validResult.valid)

        val fakePdfResult = FileUploadValidator.validateMetadataAndFile(
            title = "Disguised Archive",
            description = "",
            branchId = "cse",
            subjectId = "os401",
            semester = 4,
            visibilityScope = VisibilityScope.NATIONAL,
            stateId = "",
            boardId = "",
            collegeId = "",
            fileName = "notes.pdf",
            mimeType = "application/pdf",
            fileSizeBytes = 2048L,
            headerBytes = invalidHeader,
        )
        assertFalse(fakePdfResult.valid)

        val oversizedResult = FileUploadValidator.validateMetadataAndFile(
            title = "Huge Manual",
            description = "",
            branchId = "cse",
            subjectId = "os401",
            semester = 4,
            visibilityScope = VisibilityScope.NATIONAL,
            stateId = "",
            boardId = "",
            collegeId = "",
            fileName = "manual.pdf",
            mimeType = "application/pdf",
            fileSizeBytes = 30L * 1024L * 1024L,
            headerBytes = validHeader,
            maxSizeMb = 25,
        )
        assertFalse(oversizedResult.valid)
    }

    @Test
    fun fileUploadValidatorSupportsDocxPptxAndIpynbAndRejectsBadFormats() {
        val zipHeader = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        val jsonHeader = """{"nbformat":4,"cells":[]}""".toByteArray(Charsets.UTF_8)
        val badHeader = "MZ\u0090\u0000".toByteArray(Charsets.US_ASCII)

        val validDocx = FileUploadValidator.validateMetadataAndFile(
            title = "DBMS Unit 2 Notes",
            description = "",
            branchId = "cse",
            subjectId = "dbms302",
            semester = 3,
            visibilityScope = VisibilityScope.NATIONAL,
            stateId = "",
            boardId = "",
            collegeId = "",
            fileName = "dbms_unit2.docx",
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            fileSizeBytes = 120_000L,
            headerBytes = zipHeader,
        )
        assertTrue(validDocx.valid)

        val validPptx = FileUploadValidator.validateMetadataAndFile(
            title = "Computer Networks Slides",
            description = "",
            branchId = "cse",
            subjectId = "cn401",
            semester = 4,
            visibilityScope = VisibilityScope.NATIONAL,
            stateId = "",
            boardId = "",
            collegeId = "",
            fileName = "cn_unit1.pptx",
            mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            fileSizeBytes = 420_000L,
            headerBytes = zipHeader,
        )
        assertTrue(validPptx.valid)

        val validIpynb = FileUploadValidator.validateMetadataAndFile(
            title = "Python Lab Notebook",
            description = "",
            branchId = "cse",
            subjectId = "py301",
            semester = 3,
            visibilityScope = VisibilityScope.NATIONAL,
            stateId = "",
            boardId = "",
            collegeId = "",
            fileName = "lab01.ipynb",
            mimeType = "application/x-ipynb+json",
            fileSizeBytes = 16_000L,
            headerBytes = jsonHeader,
        )
        assertTrue(validIpynb.valid)

        val fakeDocx = FileUploadValidator.validateMetadataAndFile(
            title = "Disguised Executable",
            description = "",
            branchId = "cse",
            subjectId = "py301",
            semester = 3,
            visibilityScope = VisibilityScope.NATIONAL,
            stateId = "",
            boardId = "",
            collegeId = "",
            fileName = "notes.docx",
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            fileSizeBytes = 10_000L,
            headerBytes = badHeader,
        )
        assertFalse(fakeDocx.valid)

        val disallowedExe = FileUploadValidator.validateMetadataAndFile(
            title = "Installer",
            description = "",
            branchId = "cse",
            subjectId = "py301",
            semester = 3,
            visibilityScope = VisibilityScope.NATIONAL,
            stateId = "",
            boardId = "",
            collegeId = "",
            fileName = "installer.apk",
            mimeType = "application/vnd.android.package-archive",
            fileSizeBytes = 50_000L,
            headerBytes = zipHeader,
        )
        assertFalse(disallowedExe.valid)
    }

    @Test
    fun semVerComparatorDetectsNewerGitHubReleaseTags() {
        assertTrue(SemVerComparator.isNewer("v1.1.0", "1.0"))
        assertTrue(SemVerComparator.isNewer("v1.10.0", "1.2.0"))
        assertTrue(SemVerComparator.isNewer("2.0.0", "1.9.9"))
        assertFalse(SemVerComparator.isNewer("v1.0.0", "1.0"))
        assertFalse(SemVerComparator.isNewer("v0.9.9", "1.0"))
        assertFalse(SemVerComparator.isNewer("invalid-tag", "1.0"))
    }

    @Test
    fun gitHubUpdaterValidatesRepoSlugTrustedHostsAndSha256() {
        assertTrue(GitHubReleaseUpdater.isValidRepoSlug("diploma-org/diploma-study-hub"))
        assertFalse(GitHubReleaseUpdater.isValidRepoSlug("https://github.com/org/repo"))
        assertFalse(GitHubReleaseUpdater.isValidRepoSlug("org/repo?foo=bar"))
        assertFalse(GitHubReleaseUpdater.isValidRepoSlug("just-one-segment"))

        assertTrue(GitHubReleaseUpdater.isTrustedGitHubUrl("https://github.com/org/repo/releases/download/v1.1.0/app.apk"))
        assertTrue(GitHubReleaseUpdater.isTrustedGitHubUrl("https://objects.githubusercontent.com/github-production-release-asset/app.apk"))
        assertTrue(GitHubReleaseUpdater.isTrustedGitHubUrl("https://release-assets.githubusercontent.com/app.apk"))
        assertFalse(GitHubReleaseUpdater.isTrustedGitHubUrl("http://github.com/org/repo/app.apk"))
        assertFalse(GitHubReleaseUpdater.isTrustedGitHubUrl("https://evilgithubusercontent.com/app.apk"))
        assertFalse(GitHubReleaseUpdater.isTrustedGitHubUrl("https://attacker.example/app.apk"))

        val sampleHash = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0"
        assertEquals(
            sampleHash,
            GitHubReleaseUpdater.parseExpectedSha256("$sampleHash  diploma-study-hub-v1.1.0.apk\n"),
        )
        assertNull(GitHubReleaseUpdater.parseExpectedSha256("not-a-valid-hash"))
    }

    @Test
    fun gmailVerifierEnforcesStrictGmailAddressesAndNormalization() {
        val valid = GmailVerifier.validateGmail("  Prof.Kulkarni2026@Gmail.COM ")
        assertTrue(valid is GmailValidationResult.Valid)
        assertEquals("prof.kulkarni2026@gmail.com", (valid as GmailValidationResult.Valid).normalizedEmail)

        val googlemail = GmailVerifier.validateGmail("faculty.cse@googlemail.com")
        assertTrue(googlemail is GmailValidationResult.Valid)
        assertEquals("faculty.cse@gmail.com", (googlemail as GmailValidationResult.Valid).normalizedEmail)

        assertTrue(GmailVerifier.validateGmail("") is GmailValidationResult.Invalid)
        assertTrue(GmailVerifier.validateGmail("prof@yahoo.com") is GmailValidationResult.Invalid)
        assertTrue(GmailVerifier.validateGmail("prof@college.edu.in") is GmailValidationResult.Invalid)
        assertTrue(GmailVerifier.validateGmail("short@gmail.com") is GmailValidationResult.Invalid)
        assertTrue(GmailVerifier.validateGmail("bad..dots@gmail.com") is GmailValidationResult.Invalid)
        assertTrue(GmailVerifier.validateGmail(".leadingdot@gmail.com") is GmailValidationResult.Invalid)
        assertTrue(GmailVerifier.validateGmail("trailingdot.@gmail.com") is GmailValidationResult.Invalid)
    }

    @Test
    fun personalDriveScriptTemplateBuildsStructuredPathAndLocksAdminEmail() {
        val folderPath = com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.buildStructuredFolderPath(
            collegeName = "Govt Polytechnic",
            branchName = "Computer Science",
            semester = 3,
            subjectName = "DBMS",
            category = "NOTES",
        )
        assertEquals(
            "Diploma Study Hub / Govt Polytechnic / Computer Science / Semester 3 / DBMS / NOTES",
            folderPath,
        )
        assertTrue(
            com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.isAppsScriptUrl(
                "https://script.google.com/macros/s/AKfycbxSampleId123/exec"
            )
        )
        assertFalse(
            com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.isAppsScriptUrl(
                "https://evil.example.com/macros/s/123/exec"
            )
        )
        assertFalse(com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.isAppsScriptUrl(""))
        assertTrue(
            com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.APPS_SCRIPT_CODE.contains(
                "echo.cloud76@gmail.com"
            )
        )
        assertTrue(
            com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.APPS_SCRIPT_CODE.contains(
                "Diploma Study Hub"
            )
        )
    }

    @Test
    fun appConfigGovernanceDefaultsAndNewModelsAreSafeOutOfTheBox() {
        val defaultConfig = com.diplomastudyhub.core.model.AppConfig()
        assertTrue(defaultConfig.driveConnected)
        assertTrue(defaultConfig.shareInviteEnabled)
        assertTrue(defaultConfig.webDownloadEnabled)
        assertTrue(defaultConfig.allowNewUserSignup)
        assertFalse(defaultConfig.maintenanceMode)
        assertEquals("echo.cloud76@gmail.com", defaultConfig.adminDriveEmail)
        assertEquals("Diploma Study Hub", defaultConfig.driveRootFolderName)
        assertEquals("", defaultConfig.backendBaseUrl)

        val assignment = com.diplomastudyhub.core.model.StaffAssignment(
            staffUid = "staff_1",
            branchIds = listOf("cse"),
            canPublishDirectly = true,
            active = true,
        )
        assertTrue(assignment.canPublishDirectly)

        val invite = com.diplomastudyhub.core.model.StudentInvite(
            email = "student@gmail.com",
            branchIds = listOf("cse", "ece"),
            canAccessAllBranches = false,
            status = com.diplomastudyhub.core.model.StaffInviteStatus.APPROVED.name,
        )
        assertEquals(com.diplomastudyhub.core.model.StaffInviteStatus.APPROVED, invite.parsedStatus)
        assertFalse(invite.canAccessAllBranches)
        assertEquals(listOf("cse", "ece"), invite.branchIds)
    }

    @Test
    fun catalogSyncResolverOverlaysRenamedBranchesAndSubjectsLive() {
        val liveBranches = listOf(
            com.diplomastudyhub.core.model.BranchEntity(
                id = "cse",
                name = "Computer Engineering (Standard)",
                shortCode = "COMP",
                totalSemesters = 6,
            ),
        )
        val liveSubjects = listOf(
            com.diplomastudyhub.core.model.SubjectEntity(
                id = "sub_ds",
                name = "Algorithms & Data Structures",
                code = "CO301",
                branchId = "cse",
                semester = 3,
            ),
        )
        val staleMaterial = com.diplomastudyhub.core.model.StudyMaterial(
            id = "m1",
            title = "Unit 1 Notes",
            branchId = "cse",
            branchName = "Old CSE Name",
            semester = 3,
            subjectId = "sub_ds",
            subjectName = "Old DS Name",
            subjectCode = "CS100",
        )

        val synced = com.diplomastudyhub.core.util.CatalogSyncResolver.applyLiveCatalogNames(
            materials = listOf(staleMaterial),
            branches = liveBranches,
            subjects = liveSubjects,
        )
        assertEquals("Computer Engineering (Standard)", synced.first().branchName)
        assertEquals("Algorithms & Data Structures", synced.first().subjectName)
        assertEquals("CO301", synced.first().subjectCode)

        assertEquals(
            "cse",
            com.diplomastudyhub.core.util.CatalogSyncResolver.resolveSelectedId("cse", listOf("cse", "mech")),
        )
        assertEquals(
            "mech",
            com.diplomastudyhub.core.util.CatalogSyncResolver.resolveSelectedId("deleted", listOf("mech")),
        )
        assertEquals(
            listOf(1, 2, 3, 4, 5, 6),
            com.diplomastudyhub.core.util.CatalogSyncResolver.resolveSemestersForBranch(liveBranches.first(), emptyList()),
        )
    }

    @Test
    fun roleGuardEnforcesStudentBranchScopeAndStaffStudentInviteScope() {
        val branches = listOf(
            com.diplomastudyhub.core.model.BranchEntity(id = "cse", name = "CSE", shortCode = "CSE"),
            com.diplomastudyhub.core.model.BranchEntity(id = "mech", name = "Mechanical", shortCode = "MECH"),
        )
        val cseMaterial = com.diplomastudyhub.core.model.StudyMaterial(
            id = "m_cse",
            branchId = "cse",
            status = com.diplomastudyhub.core.model.MaterialStatus.PUBLISHED.name,
            visibilityScope = com.diplomastudyhub.core.model.VisibilityScope.NATIONAL.name,
        )
        val mechMaterial = com.diplomastudyhub.core.model.StudyMaterial(
            id = "m_mech",
            branchId = "mech",
            status = com.diplomastudyhub.core.model.MaterialStatus.PUBLISHED.name,
            visibilityScope = com.diplomastudyhub.core.model.VisibilityScope.NATIONAL.name,
        )

        val scopedStudent = com.diplomastudyhub.core.model.UserProfile(
            uid = "stu1",
            role = com.diplomastudyhub.core.model.UserRole.STUDENT.name,
            active = true,
            canAccessAllBranches = false,
            allowedBranchIds = listOf("cse"),
        )
        assertTrue(com.diplomastudyhub.security.RoleGuard.canStudentAccessBranch(scopedStudent, "cse"))
        assertFalse(com.diplomastudyhub.security.RoleGuard.canStudentAccessBranch(scopedStudent, "mech"))
        assertEquals(listOf("cse"), com.diplomastudyhub.security.RoleGuard.allowedBranchesForStudent(scopedStudent, branches).map { it.id })
        assertTrue(com.diplomastudyhub.security.RoleGuard.canReadMaterial(scopedStudent, cseMaterial))
        assertFalse(com.diplomastudyhub.security.RoleGuard.canReadMaterial(scopedStudent, mechMaterial))

        val allBranchStudent = scopedStudent.copy(canAccessAllBranches = true, allowedBranchIds = emptyList())
        assertTrue(com.diplomastudyhub.security.RoleGuard.canReadMaterial(allBranchStudent, cseMaterial))
        assertTrue(com.diplomastudyhub.security.RoleGuard.canReadMaterial(allBranchStudent, mechMaterial))
        assertEquals(2, com.diplomastudyhub.security.RoleGuard.allowedBranchesForStudent(allBranchStudent, branches).size)

        val scopedStaff = com.diplomastudyhub.core.model.StaffAssignment(
            staffUid = "staff_cse",
            branchIds = listOf("cse"),
            canUploadAnyBranch = false,
            active = true,
        )
        assertTrue(com.diplomastudyhub.security.RoleGuard.canStaffGrantStudentBranchScope(scopedStaff, listOf("cse"), false))
        assertFalse(com.diplomastudyhub.security.RoleGuard.canStaffGrantStudentBranchScope(scopedStaff, listOf("mech"), false))
        assertFalse(com.diplomastudyhub.security.RoleGuard.canStaffGrantStudentBranchScope(scopedStaff, emptyList(), true))

        val anyBranchStaff = scopedStaff.copy(canUploadAnyBranch = true)
        assertTrue(com.diplomastudyhub.security.RoleGuard.canStaffGrantStudentBranchScope(anyBranchStaff, emptyList(), true))
        assertTrue(com.diplomastudyhub.security.RoleGuard.canStaffGrantStudentBranchScope(anyBranchStaff, listOf("mech"), false))
    }
}

