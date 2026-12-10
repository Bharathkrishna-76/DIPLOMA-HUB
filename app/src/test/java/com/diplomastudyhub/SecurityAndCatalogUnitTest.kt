package com.diplomastudyhub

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
        val assignment = StaffAssignment(
            staffUid = "staff_1",
            branchIds = listOf("cse", "ce"),
            active = true,
        )
        assertTrue(RoleGuard.canStaffUploadToBranch(assignment, "cse"))
        assertFalse(RoleGuard.canStaffUploadToBranch(assignment, "mech"))
        assertFalse(RoleGuard.canStaffUploadToBranch(assignment.copy(active = false), "cse"))

        val pendingOwn = publishedNationalMaterial.copy(status = MaterialStatus.PENDING.name)
        val rejectedOwn = publishedNationalMaterial.copy(status = MaterialStatus.REJECTED.name)
        assertTrue(RoleGuard.canStaffEditSubmission(activeStaff, pendingOwn))
        assertTrue(RoleGuard.canStaffEditSubmission(activeStaff, rejectedOwn))
        assertFalse(RoleGuard.canStaffEditSubmission(activeStaff, publishedNationalMaterial))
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
}
