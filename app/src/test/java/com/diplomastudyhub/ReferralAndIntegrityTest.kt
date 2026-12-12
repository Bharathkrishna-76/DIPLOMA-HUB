package com.diplomastudyhub

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.util.ReferralShareManager
import com.diplomastudyhub.notifications.sortByNewlyUpdated
import com.diplomastudyhub.notifications.updateMarkerKey
import com.diplomastudyhub.security.AppIntegrityGuard
import com.diplomastudyhub.security.AppIntegrityResult
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReferralAndIntegrityTest {

    @Test
    fun referralCode_isDeterministicAndHumanFriendly() {
        val codeA1 = ReferralShareManager.generateReferralCode("uid_student_42")
        val codeA2 = ReferralShareManager.generateReferralCode("uid_student_42")
        val codeB = ReferralShareManager.generateReferralCode("uid_student_99")

        assertEquals(codeA1, codeA2)
        assertNotEquals(codeA1, codeB)
        assertTrue(codeA1.matches(Regex("^DSH-[A-Z2-9]{6}$")))
        assertEquals("DSH-STUDY1", ReferralShareManager.generateReferralCode("   "))
    }

    @Test
    fun downloadShareUrl_validatesRepoSlugAndSanitizesRefCode() {
        val url = ReferralShareManager.buildDownloadShareUrl(
            githubRepoSlug = "MyOrg/DiplomaStudyHub",
            referralCode = "DSH-7K4M9P",
        )
        assertEquals("https://myorg.github.io/DiplomaStudyHub/download.html?ref=DSH-7K4M9P", url)

        val fromFullGithubUrl = ReferralShareManager.buildDownloadShareUrl(
            githubRepoSlug = "https://github.com/MyOrg/DiplomaStudyHub.git",
            referralCode = "DSH-7K4M9P",
        )
        assertEquals("https://myorg.github.io/DiplomaStudyHub/download.html?ref=DSH-7K4M9P", fromFullGithubUrl)

        val fromPagesUrl = ReferralShareManager.buildDownloadShareUrl(
            githubRepoSlug = "https://myorg.github.io/DiplomaStudyHub/",
            referralCode = "DSH-7K4M9P",
        )
        assertEquals("https://myorg.github.io/DiplomaStudyHub/download.html?ref=DSH-7K4M9P", fromPagesUrl)

        val sanitized = ReferralShareManager.buildDownloadShareUrl(
            githubRepoSlug = "MyOrg/DiplomaStudyHub",
            referralCode = "DSH-7K<script>",
        )
        assertEquals("https://myorg.github.io/DiplomaStudyHub/download.html?ref=DSH-7Kscript", sanitized)

        assertEquals(
            "",
            ReferralShareManager.buildDownloadShareUrl(
                githubRepoSlug = "https://evil.example/repo",
                referralCode = "DSH-7K4M9P",
            ),
        )
    }

    @Test
    fun referralPayload_includesSenderBranchCodeAndDownloadUrl() {
        val user = UserProfile(
            uid = "student_abc_123",
            displayName = "Priya Nair",
            email = "priya@example.edu.in",
            role = UserRole.STUDENT.name,
            courseName = "Computer Engineering",
        )
        val payload = ReferralShareManager.buildPayload(
            user = user,
            githubRepoSlug = "EchoCloud/DiplomaStudyHub",
            branchLabel = "Computer Engineering",
        )

        assertTrue(payload.referralCode.startsWith("DSH-"))
        assertEquals(
            "https://echocloud.github.io/DiplomaStudyHub/download.html?ref=${payload.referralCode}",
            payload.shareUrl,
        )
        assertTrue(payload.message.contains("Priya Nair"))
        assertTrue(payload.message.contains("Computer Engineering"))
        assertTrue(payload.message.contains(payload.referralCode))
        assertTrue(payload.message.contains(payload.shareUrl))
    }

    @Test
    fun runtimeIntegrity_verifiesValidPackageAndBlocksRepackagedOrDebuggableRelease() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val validResult = AppIntegrityGuard.verifyRuntimeIntegrity(
            context = context,
            expectedPackageName = context.packageName,
            isDebugBuild = true,
        )
        assertTrue(validResult is AppIntegrityResult.Verified)

        val cloneResult = AppIntegrityGuard.verifyRuntimeIntegrity(
            context = context,
            expectedPackageName = "com.official.different.package",
            isDebugBuild = true,
        )
        assertTrue(cloneResult is AppIntegrityResult.Tampered)

        val originalFlags = context.applicationInfo.flags
        try {
            context.applicationInfo.flags = originalFlags or ApplicationInfo.FLAG_DEBUGGABLE
            val debuggableRelease = AppIntegrityGuard.verifyRuntimeIntegrity(
                context = context,
                expectedPackageName = context.packageName,
                isDebugBuild = false,
            )
            assertTrue(debuggableRelease is AppIntegrityResult.Tampered)
        } finally {
            context.applicationInfo.flags = originalFlags
        }
    }

    @Test
    fun downloadedApkIntegrity_rejectsMissingOrEmptyFile() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val missingFile = File(context.cacheDir, "does_not_exist.apk")
        missingFile.delete()
        assertTrue(AppIntegrityGuard.verifyDownloadedApkIntegrity(context, missingFile).isFailure)

        val emptyFile = File(context.cacheDir, "empty_update.apk")
        emptyFile.writeBytes(ByteArray(0))
        try {
            assertTrue(AppIntegrityGuard.verifyDownloadedApkIntegrity(context, emptyFile).isFailure)
        } finally {
            emptyFile.delete()
        }
    }

    @Test
    fun newlyUpdatedDocuments_sortsNewestFirstAndChangesMarkerOnUpdate() {
        val older = StudyMaterial(
            id = "doc_old",
            title = "Old Notes",
            uploadedAt = Timestamp(1_700_000_000L, 0),
        )
        val newer = StudyMaterial(
            id = "doc_new",
            title = "Updated Lab Manual",
            uploadedAt = Timestamp(1_700_000_100L, 0),
            updatedAt = Timestamp(1_700_005_000L, 0),
        )
        val sorted = listOf(older, newer).sortByNewlyUpdated()
        assertEquals("doc_new", sorted.first().id)

        val initialKey = newer.updateMarkerKey()
        val edited = newer.copy(updatedAt = Timestamp(1_700_009_000L, 0))
        val editedKey = edited.updateMarkerKey()
        assertNotEquals(initialKey, editedKey)
    }

    @Test
    fun documentRenameHelpers_preserveExtensionAndSanitizeFileName() {
        assertEquals(
            "IMG_20261211" to ".pdf",
            com.diplomastudyhub.core.util.FormatUtils.splitFileName("IMG_20261211.PDF"),
        )
        assertEquals(
            "Unit 1 Thermodynamics Notes.pdf",
            com.diplomastudyhub.core.util.FormatUtils.buildCleanFileName(
                customBaseName = "Unit 1: Thermodynamics/Notes.pdf",
                originalFileName = "WA0042.pdf",
            ),
        )
        assertEquals(
            "Lab Manual Sem 3.docx",
            com.diplomastudyhub.core.util.FormatUtils.buildCleanFileName(
                customBaseName = "Lab Manual Sem 3",
                originalFileName = "doc_final.docx",
            ),
        )
        assertEquals(
            "Unit 1 Thermodynamics Notes",
            com.diplomastudyhub.core.util.FormatUtils.suggestReadableTitle("unit_1-thermodynamics_notes.pdf"),
        )
    }
}
