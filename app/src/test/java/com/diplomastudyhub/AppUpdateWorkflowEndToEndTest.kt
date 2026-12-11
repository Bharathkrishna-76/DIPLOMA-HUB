package com.diplomastudyhub

import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.diplomastudyhub.core.theme.DiplomaStudyHubTheme
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.updater.AppUpdateDialog
import com.diplomastudyhub.updater.AppUpdateUiState
import com.diplomastudyhub.updater.AppUpdateViewModel
import com.diplomastudyhub.updater.GitHubReleaseUpdater
import com.diplomastudyhub.updater.SemVerComparator
import com.diplomastudyhub.updater.UpdateChannel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateWorkflowEndToEndTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var server: HttpServer
    private lateinit var baseUrl: String

    private val apkPayload: ByteArray = ByteArray(32 * 1024) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }
    private val apkSha256Hex: String = sha256Hex(apkPayload)

    @Volatile
    private var servedStableTag: String = "v1.0.2"

    @Volatile
    private var servedTestTags: List<String> = emptyList()

    @Volatile
    private var servedSha256Override: String? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.cacheDir, "app_updates").deleteRecursively()

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()
        val port = server.address.port
        baseUrl = "http://127.0.0.1:$port"

        server.createContext("/repos/test-owner/diploma-study-hub/releases/latest") { exchange ->
            val json = releaseJson(tag = servedStableTag, prerelease = false).toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, json.size.toLong())
            exchange.responseBody.use { it.write(json) }
        }

        server.createContext("/repos/test-owner/diploma-study-hub/releases") { exchange ->
            val items = mutableListOf<String>()
            servedTestTags.forEach { testTag ->
                items += releaseJson(tag = testTag, prerelease = true)
            }
            items += releaseJson(tag = servedStableTag, prerelease = false)
            val json = "[${items.joinToString(",")}]".toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, json.size.toLong())
            exchange.responseBody.use { it.write(json) }
        }

        server.createContext("/download/") { exchange ->
            val path = exchange.requestURI.path
            if (path.endsWith(".sha256")) {
                val checksum = servedSha256Override ?: apkSha256Hex
                val body = "$checksum  diploma-study-hub.apk\n".toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/plain")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            } else {
                exchange.responseHeaders.add("Content-Type", "application/vnd.android.package-archive")
                exchange.sendResponseHeaders(200, apkPayload.size.toLong())
                exchange.responseBody.use { it.write(apkPayload) }
            }
        }

        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
        File(context.cacheDir, "app_updates").deleteRecursively()
    }

    private fun releaseJson(tag: String, prerelease: Boolean): String {
        val apkName = "diploma-study-hub-$tag.apk"
        val title = if (prerelease) {
            "Diploma Study Hub $tag (Admin & Staff Test)"
        } else {
            "Diploma Study Hub $tag"
        }
        val body = if (prerelease) {
            "Admin & Staff test build to verify options before rollout to all student accounts."
        } else {
            "Production rollout build with verified features for all accounts."
        }
        return """
            {
              "tag_name": "$tag",
              "name": "$title",
              "body": "$body",
              "draft": false,
              "prerelease": $prerelease,
              "published_at": "2026-12-08T10:00:00Z",
              "html_url": "https://github.com/test-owner/diploma-study-hub/releases/tag/$tag",
              "assets": [
                {
                  "name": "$apkName",
                  "browser_download_url": "$baseUrl/download/$apkName",
                  "size": ${apkPayload.size}
                },
                {
                  "name": "$apkName.sha256",
                  "browser_download_url": "$baseUrl/download/$apkName.sha256",
                  "size": 128
                }
              ]
            }
        """.trimIndent()
    }

    @Test
    fun autoPopupOnAppOpen_downloadsVerifiesSha256AndPreparesInAppInstall() {
        val updater = GitHubReleaseUpdater(
            context = context,
            apiBaseUrl = baseUrl,
            allowLoopbackForTests = true,
        )
        val viewModel = AppUpdateViewModel(
            updater = updater,
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
        )

        composeRule.setContent {
            val localContext = LocalContext.current
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val showPopup by viewModel.showPopup.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                viewModel.checkAutomaticallyIfNeeded(
                    repoSlug = "test-owner/diploma-study-hub",
                    minRequiredVersionCode = 1,
                    channel = UpdateChannel.STABLE,
                )
            }

            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                if (showPopup && uiState !is AppUpdateUiState.Idle) {
                    AppUpdateDialog(
                        uiState = uiState,
                        onStartDownload = { release ->
                            viewModel.startDownloadAndInstall(localContext, release)
                        },
                        onInstallApk = { release, apkFile ->
                            viewModel.triggerInstall(localContext, release, apkFile)
                        },
                        onDismiss = { viewModel.dismissPopup() },
                    )
                }
            }
        }

        // Step 1: Opening the app automatically detects v1.0.2 > 1.0.0 and opens the popup.
        waitForCondition("update popup to appear automatically on app open") {
            viewModel.showPopup.value && viewModel.uiState.value is AppUpdateUiState.UpdateAvailable
        }

        composeRule.onNodeWithText("New Update Available").assertIsDisplayed()
        composeRule.onNodeWithText("STABLE ROLLOUT").assertIsDisplayed()
        composeRule.onNodeWithText("Diploma Study Hub v1.0.2").assertIsDisplayed()
        composeRule.onNodeWithTag("update_download_install_button").assertIsDisplayed()

        // Step 2: Tapping "Download & Install" downloads the APK over HTTP, verifies SHA-256,
        // and transitions into in-app install readiness or Android unknown-sources permission flow.
        composeRule.onNodeWithTag("update_download_install_button").performClick()

        waitForCondition("APK download, SHA-256 verification, and install trigger to finish") {
            val state = viewModel.uiState.value
            state is AppUpdateUiState.ReadyToInstall || state is AppUpdateUiState.NeedsInstallPermission
        }

        val finalState = viewModel.uiState.value
        val downloadedApk = when (finalState) {
            is AppUpdateUiState.ReadyToInstall -> {
                composeRule.onNodeWithTag("update_install_now_button").assertIsDisplayed()
                finalState.apkFile
            }
            is AppUpdateUiState.NeedsInstallPermission -> {
                composeRule.onNodeWithTag("update_allow_install_button").assertIsDisplayed()
                assertEquals(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    finalState.settingsIntent.action,
                )
                assertEquals(
                    "package:${context.packageName}",
                    finalState.settingsIntent.data?.toString(),
                )
                finalState.apkFile
            }
            else -> throw AssertionError("Unexpected terminal updater state: $finalState")
        }

        // Step 3: Verify downloaded APK bytes, SHA-256, and FileProvider URI generation.
        assertTrue("Downloaded APK should exist in cacheDir/app_updates", downloadedApk.exists())
        assertEquals(apkPayload.size.toLong(), downloadedApk.length())
        assertEquals(apkSha256Hex, sha256Hex(downloadedApk.readBytes()))

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            downloadedApk,
        )
        assertNotNull(contentUri)
        assertEquals("content", contentUri.scheme)
        assertEquals("${context.packageName}.fileprovider", contentUri.authority)
    }

    @Test
    fun workflow1TestTrack_showsPreReleaseOnlyForAdminAndStaff_hiddenFromStudents() {
        // Stable is still v1.0.0; Workflow 1 published test builds v1.0.1-test.1 and v1.0.1-test.2.
        servedStableTag = "v1.0.0"
        servedTestTags = listOf("v1.0.1-test.1", "v1.0.1-test.2")

        val updater = GitHubReleaseUpdater(
            context = context,
            apiBaseUrl = baseUrl,
            allowLoopbackForTests = true,
        )

        // 1. Student account (STABLE track) must NOT see the test pre-release build.
        val studentViewModel = AppUpdateViewModel(
            updater = updater,
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
        )
        val adminStaffViewModel = AppUpdateViewModel(
            updater = updater,
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
        )

        composeRule.setContent {
            val adminState by adminStaffViewModel.uiState.collectAsStateWithLifecycle()
            val adminShowPopup by adminStaffViewModel.showPopup.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                studentViewModel.checkAutomaticallyIfNeeded(
                    repoSlug = "test-owner/diploma-study-hub",
                    minRequiredVersionCode = 1,
                    channel = UpdateChannel.STABLE,
                )
                // Simulates Admin/Staff opening the app (root STABLE check first, then role switches to ADMIN_STAFF_TEST)
                adminStaffViewModel.checkAutomaticallyIfNeeded(
                    repoSlug = "test-owner/diploma-study-hub",
                    minRequiredVersionCode = 1,
                    channel = UpdateChannel.STABLE,
                )
                adminStaffViewModel.checkAutomaticallyIfNeeded(
                    repoSlug = "test-owner/diploma-study-hub",
                    minRequiredVersionCode = 1,
                    channel = UpdateChannel.ADMIN_STAFF_TEST,
                )
            }

            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                if (adminShowPopup && adminState !is AppUpdateUiState.Idle) {
                    AppUpdateDialog(
                        uiState = adminState,
                        onStartDownload = {},
                        onInstallApk = { _, _ -> },
                        onDismiss = { adminStaffViewModel.dismissPopup() },
                    )
                }
            }
        }

        // Student stays silently UpToDate with no popup
        waitForCondition("student check to complete as UpToDate") {
            studentViewModel.uiState.value is AppUpdateUiState.UpToDate
        }
        assertFalse("Student must never receive Admin/Staff pre-release pop-up", studentViewModel.showPopup.value)

        // Admin & Staff automatically receive the newest test build (v1.0.1-test.2) pop-up!
        waitForCondition("Admin & Staff test update popup to appear") {
            adminStaffViewModel.showPopup.value &&
                adminStaffViewModel.uiState.value is AppUpdateUiState.UpdateAvailable
        }
        val available = adminStaffViewModel.uiState.value as AppUpdateUiState.UpdateAvailable
        assertEquals("v1.0.1-test.2", available.release.tagName)
        assertTrue("Expected pre-release flag to be true", available.release.isPreRelease)
        assertEquals(UpdateChannel.ADMIN_STAFF_TEST, available.release.channel)

        composeRule.onNodeWithText("Test Update (Admin & Staff)").assertIsDisplayed()
        composeRule.onNodeWithText("TEST • ADMIN & STAFF").assertIsDisplayed()
        composeRule.onNodeWithTag("update_download_install_button").assertIsDisplayed()

        // Signing out on a shared device clears the pre-release prompt cleanly
        adminStaffViewModel.clearPreReleaseIfSignedOut()
        assertFalse(adminStaffViewModel.showPopup.value)
        assertEquals(AppUpdateUiState.Idle, adminStaffViewModel.uiState.value)
    }

    @Test
    fun workflow2ProductionRollout_upgradesBothTestedAdminStaffAndStudents() = runBlocking {
        // Admin & Staff already tested v1.0.1-test.2; now Workflow 2 rolls out stable v1.0.1 to ALL accounts!
        servedStableTag = "v1.0.1"
        servedTestTags = listOf("v1.0.1-test.1", "v1.0.1-test.2")

        val updater = GitHubReleaseUpdater(
            context = context,
            apiBaseUrl = baseUrl,
            allowLoopbackForTests = true,
        )

        // 1. Admin/Staff currently on 1.0.1-test.2 graduates cleanly to stable v1.0.1
        val adminUpdate = updater.checkLatestRelease(
            repoSlug = "test-owner/diploma-study-hub",
            currentVersionName = "1.0.1-test.2",
            currentVersionCode = 1000102,
            minRequiredVersionCode = 1,
            channel = UpdateChannel.ADMIN_STAFF_TEST,
        ).getOrThrow()
        assertNotNull("Admin/Staff on 1.0.1-test.2 must receive promoted stable v1.0.1", adminUpdate)
        assertEquals("v1.0.1", adminUpdate!!.tagName)
        assertFalse("Promoted production release must not be flagged pre-release", adminUpdate.isPreRelease)
        assertEquals(UpdateChannel.STABLE, adminUpdate.channel)

        // 2. Student currently on 1.0.0 now receives stable v1.0.1 rollout
        val studentUpdate = updater.checkLatestRelease(
            repoSlug = "test-owner/diploma-study-hub",
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
            minRequiredVersionCode = 1,
            channel = UpdateChannel.STABLE,
        ).getOrThrow()
        assertNotNull("Student on 1.0.0 must receive production rollout v1.0.1", studentUpdate)
        assertEquals("v1.0.1", studentUpdate!!.tagName)
        assertFalse(studentUpdate.isPreRelease)

        // 3. Once on 1.0.1, neither Student nor Admin/Staff gets re-prompted for older test builds
        val afterRolloutAdmin = updater.checkLatestRelease(
            repoSlug = "test-owner/diploma-study-hub",
            currentVersionName = "1.0.1",
            currentVersionCode = 1000199,
            minRequiredVersionCode = 1,
            channel = UpdateChannel.ADMIN_STAFF_TEST,
        ).getOrThrow()
        assertNull("Already on stable 1.0.1 should not prompt for older 1.0.1-test.2", afterRolloutAdmin)
    }

    @Test
    fun tamperedApkChecksum_isRejectedAndDeleted() = runBlocking {
        servedSha256Override = "0".repeat(64)

        val updater = GitHubReleaseUpdater(
            context = context,
            apiBaseUrl = baseUrl,
            allowLoopbackForTests = true,
        )
        val release = updater.checkLatestRelease(
            repoSlug = "test-owner/diploma-study-hub",
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
            minRequiredVersionCode = 1,
            channel = UpdateChannel.STABLE,
        ).getOrThrow()
        assertNotNull("Expected release metadata to be returned", release)

        val downloadResult = updater.downloadAndVerifyApk(
            release = release!!,
            onProgress = { _, _ -> },
            onVerifyingChecksum = {},
        )

        assertTrue("Tampered APK must fail verification", downloadResult.isFailure)
        assertTrue(
            "Expected SecurityException for SHA-256 mismatch, got: ${downloadResult.exceptionOrNull()}",
            downloadResult.exceptionOrNull() is SecurityException,
        )
        val cachedFiles = File(context.cacheDir, "app_updates").listFiles().orEmpty()
        assertTrue("Tampered APK must be deleted from cacheDir", cachedFiles.isEmpty())
    }

    @Test
    fun upToDateVersion_staysSilentOnAppOpen_andShowsDialogOnManualCheck() {
        servedStableTag = "v1.0.2"
        val updater = GitHubReleaseUpdater(
            context = context,
            apiBaseUrl = baseUrl,
            allowLoopbackForTests = true,
        )
        val viewModel = AppUpdateViewModel(
            updater = updater,
            currentVersionName = "1.0.2",
            currentVersionCode = 1000299,
        )

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val showPopup by viewModel.showPopup.collectAsStateWithLifecycle()
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                if (showPopup && uiState !is AppUpdateUiState.Idle) {
                    AppUpdateDialog(
                        uiState = uiState,
                        onStartDownload = {},
                        onInstallApk = { _, _ -> },
                        onDismiss = { viewModel.dismissPopup() },
                    )
                }
            }
        }

        viewModel.checkAutomaticallyIfNeeded("test-owner/diploma-study-hub", minRequiredVersionCode = 1)
        waitForCondition("automatic check to complete as UpToDate") {
            viewModel.uiState.value is AppUpdateUiState.UpToDate
        }

        assertFalse("Automatic check should not show popup when already up to date", viewModel.showPopup.value)

        viewModel.checkForUpdates("test-owner/diploma-study-hub", minRequiredVersionCode = 1, manualTrigger = true)
        waitForCondition("manual check to show UpToDate dialog") {
            viewModel.showPopup.value && viewModel.uiState.value is AppUpdateUiState.UpToDate
        }
        composeRule.onNodeWithText("You're Up to Date").assertIsDisplayed()
    }

    @Test
    fun forceUpdateFromMinVersionCode_blocksDismissalInDialog() {
        val updater = GitHubReleaseUpdater(
            context = context,
            apiBaseUrl = baseUrl,
            allowLoopbackForTests = true,
        )
        val viewModel = AppUpdateViewModel(
            updater = updater,
            currentVersionName = "1.0.2",
            currentVersionCode = 1,
        )

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val showPopup by viewModel.showPopup.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                viewModel.checkAutomaticallyIfNeeded(
                    repoSlug = "test-owner/diploma-study-hub",
                    minRequiredVersionCode = 5,
                )
            }

            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                if (showPopup && uiState !is AppUpdateUiState.Idle) {
                    AppUpdateDialog(
                        uiState = uiState,
                        onStartDownload = {},
                        onInstallApk = { _, _ -> },
                        onDismiss = { viewModel.dismissPopup() },
                    )
                }
            }
        }

        waitForCondition("forced update popup to appear automatically") {
            viewModel.showPopup.value && viewModel.uiState.value is AppUpdateUiState.UpdateAvailable
        }

        composeRule.onNodeWithText("Required Update Available").assertIsDisplayed()
        composeRule.onNodeWithTag("update_later_button").assertDoesNotExist()

        viewModel.dismissPopup()
        assertTrue("Forced update popup must remain open after dismiss attempt", viewModel.showPopup.value)
    }

    @Test
    fun productionTrustPolicy_andSemVer2PreReleaseOrdering() {
        assertTrue(GitHubReleaseUpdater.isTrustedGitHubUrl("https://github.com/owner/repo/releases/download/v1.0.1/app.apk"))
        assertTrue(GitHubReleaseUpdater.isTrustedGitHubUrl("https://objects.githubusercontent.com/github-production-release-asset/app.apk"))
        assertTrue(GitHubReleaseUpdater.isTrustedGitHubUrl("https://api.github.com/repos/owner/repo/releases/latest"))

        assertFalse(GitHubReleaseUpdater.isTrustedGitHubUrl("http://github.com/owner/repo/releases/download/v1.0.1/app.apk"))
        assertFalse(GitHubReleaseUpdater.isTrustedGitHubUrl("https://evil.example.com/app.apk"))
        assertFalse(GitHubReleaseUpdater.isTrustedGitHubUrl("http://127.0.0.1:8080/app.apk"))

        // SemVer 2.0 progression: 1.0.0 < 1.0.1-test.1 < 1.0.1-test.2 < 1.0.1-test.10 < 1.0.1 < 1.0.2-test.1 < 1.0.2
        assertTrue(SemVerComparator.isNewer("v1.0.1-test.1", "1.0.0"))
        assertTrue(SemVerComparator.isNewer("v1.0.1-test.2", "1.0.1-test.1"))
        assertTrue(SemVerComparator.isNewer("v1.0.1-test.10", "1.0.1-test.2"))
        assertTrue(SemVerComparator.isNewer("v1.0.1", "1.0.1-test.10"))
        assertTrue(SemVerComparator.isNewer("v1.0.2-test.1", "1.0.1"))
        assertTrue(SemVerComparator.isNewer("v1.0.2", "1.0.2-test.1"))

        assertFalse(SemVerComparator.isNewer("v1.0.1-test.2", "1.0.1"))
        assertFalse(SemVerComparator.isNewer("v1.0.1-test.1", "1.0.1-test.2"))
        assertFalse(SemVerComparator.isNewer("v1.0.1", "1.0.1"))

        val parsed = GitHubReleaseUpdater.parseExpectedSha256("$apkSha256Hex  diploma-study-hub-v1.0.2.apk\n")
        assertEquals(apkSha256Hex, parsed)
    }

    @Test
    fun bothReleaseWorkflows_configureStagedAdminStaffTestAndAllAccountsRollout() {
        val repoRoot = locateRepoRoot()
        val testReleaseYml = File(repoRoot, ".github/workflows/release-test.yml").readText()
        val prodReleaseYml = File(repoRoot, ".github/workflows/release.yml").readText()
        val ciYml = File(repoRoot, ".github/workflows/android-ci.yml").readText()
        val testingYml = File(repoRoot, ".github/workflows/testing.yml").readText()

        // JDK 21 across all workflows
        assertTrue("release-test.yml must use JDK 21", testReleaseYml.contains("java-version: '21'"))
        assertTrue("release.yml must use JDK 21", prodReleaseYml.contains("java-version: '21'"))
        assertTrue("android-ci.yml must use JDK 21", ciYml.contains("java-version: '21'"))
        assertTrue("testing.yml must use JDK 21", testingYml.contains("java-version: '21'"))

        // Workflow 1: Admin & Staff Test Pre-Release (must NOT combine paths-ignore with tags in on.push!)
        assertTrue("release-test.yml must auto-trigger on push to main", testReleaseYml.contains("- main"))
        assertTrue("release-test.yml must support manual workflow_dispatch", testReleaseYml.contains("workflow_dispatch:"))
        assertFalse(
            "release-test.yml must not combine paths-ignore and tags in on.push (invalid GitHub Actions schema)",
            testReleaseYml.contains("paths-ignore:") && testReleaseYml.contains("tags:"),
        )
        assertTrue("release-test.yml must publish as prerelease=true", testReleaseYml.contains("prerelease: true"))
        assertTrue("release-test.yml must keep make_latest=false", testReleaseYml.contains("make_latest: false"))
        assertTrue("release-test.yml must run unit tests", testReleaseYml.contains(":app:testDebugUnitTest"))
        assertTrue("release-test.yml must verify APK integrity and SHA-256", testReleaseYml.contains("unzip -tq") && testReleaseYml.contains("sha256sum"))

        // Workflow 2: Production Rollout to All Accounts
        assertFalse("release.yml must NOT auto-trigger on main branch pushes", prodReleaseYml.contains("branches:\n      - main"))
        assertTrue("release.yml must exclude pre-release tags", prodReleaseYml.contains("'!v*-*-*'"))
        assertTrue("release.yml must require Admin/Staff confirmation gate", prodReleaseYml.contains("confirm_tested:"))
        assertTrue("release.yml must publish as prerelease=false", prodReleaseYml.contains("prerelease: false"))
        assertTrue("release.yml must set make_latest=true", prodReleaseYml.contains("make_latest: true"))
        assertTrue("release.yml must allocate higher production versionCode slot (+ 99)", prodReleaseYml.contains("+ 99"))
        assertTrue("release.yml must run unit tests", prodReleaseYml.contains(":app:testDebugUnitTest"))
        assertTrue("release.yml must verify APK integrity and SHA-256", prodReleaseYml.contains("unzip -tq") && prodReleaseYml.contains("sha256sum"))
        assertTrue("release.yml must publish via action-gh-release", prodReleaseYml.contains("softprops/action-gh-release@v2"))

        // Workflow 3: GitHub Pages deployment + static site files
        val pagesYml = File(repoRoot, ".github/workflows/pages.yml").readText()
        assertTrue("pages.yml must deploy docs/ via actions/deploy-pages", pagesYml.contains("actions/deploy-pages@v4"))
        assertTrue("pages.yml must upload docs path", pagesYml.contains("path: docs"))
        assertTrue("pages.yml must support manual workflow_dispatch", pagesYml.contains("workflow_dispatch:"))
        assertTrue(
            "pages.yml must ensure docs/.nojekyll exists",
            pagesYml.contains("docs/.nojekyll") || pagesYml.contains("'.nojekyll'"),
        )
        assertTrue("docs/index.html must exist for GitHub Pages", File(repoRoot, "docs/index.html").exists())
        assertTrue("docs/privacy.html must exist for GitHub Pages", File(repoRoot, "docs/privacy.html").exists())
        assertTrue("docs/styles.css must exist for GitHub Pages", File(repoRoot, "docs/styles.css").exists())

        // Node 24 action upgrades, Gradle 9.3.1 direct provisioning & Android SDK 36.1 + keystore CI preparation
        listOf(testReleaseYml, prodReleaseYml, ciYml, testingYml).forEach { yml ->
            assertFalse("Workflow must not use deprecated actions/checkout@v4", yml.contains("actions/checkout@v4"))
            assertFalse("Workflow must not use deprecated actions/setup-java@v4", yml.contains("actions/setup-java@v4"))
            assertFalse("Workflow must not use deprecated gradle/actions/setup-gradle@v4", yml.contains("gradle/actions/setup-gradle@v4"))
            assertTrue("Android workflow must provision Gradle 9.3.1 directly", yml.contains("gradle-version: '9.3.1'"))
            assertFalse("Android workflow must not depend on ./gradlew existing in git", yml.contains("./gradlew"))
            assertTrue("Android workflow must install platforms;android-36.1", yml.contains("platforms;android-36.1"))
            assertTrue("Android workflow must decode debug.keystore.base64", yml.contains("debug.keystore.base64"))
        }
        assertFalse("testing.yml must not use deprecated actions/setup-node@v4", testingYml.contains("actions/setup-node@v4"))
        assertFalse("pages.yml must not use deprecated actions/checkout@v4", pagesYml.contains("actions/checkout@v4"))
    }

    private fun waitForCondition(
        description: String,
        timeoutMs: Long = 10_000L,
        predicate: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeRule.waitForIdle()
            if (predicate()) return
            Thread.sleep(25L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        assertTrue("Timed out after ${timeoutMs}ms waiting for $description", predicate())
    }

    private fun locateRepoRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(5) {
            val candidate = dir
            if (candidate != null && File(candidate, ".github/workflows/release.yml").exists()) {
                return candidate
            }
            dir = candidate?.parentFile
        }
        throw AssertionError("Could not locate .github/workflows/release.yml from ${System.getProperty("user.dir")}")
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
