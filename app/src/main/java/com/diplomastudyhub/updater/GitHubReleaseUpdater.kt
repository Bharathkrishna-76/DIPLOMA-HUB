package com.diplomastudyhub.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class UpdateChannel {
    /** Production rollout track for all accounts (Students, Staff, and Admin). */
    STABLE,

    /** Internal pre-release test track visible ONLY to Super Admin and Staff before rollout. */
    ADMIN_STAFF_TEST,
}

@JsonClass(generateAdapter = true)
data class GitHubReleaseAssetDto(
    val name: String = "",
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class GitHubLatestReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @Json(name = "published_at") val publishedAt: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
    val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val publishedAt: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val checksumUrl: String?,
    val isForceUpdate: Boolean,
    val isPreRelease: Boolean = false,
    val channel: UpdateChannel = UpdateChannel.STABLE,
)

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data class NeedsUnknownSourcesPermission(val settingsIntent: Intent) : InstallLaunchResult
    data class Error(val message: String) : InstallLaunchResult
}

object SemVerComparator {
    private val VERSION_NUMBER_REGEX = Regex("\\d+")

    fun parseNumericParts(version: String): List<Int> {
        val cleaned = version.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return VERSION_NUMBER_REGEX.findAll(cleaned)
            .mapNotNull { it.value.toIntOrNull() }
            .toList()
    }

    fun parsePreReleaseIdentifiers(version: String): List<String> {
        val withoutBuild = version.trim().removePrefix("v").removePrefix("V").substringBefore('+')
        val dashIndex = withoutBuild.indexOf('-')
        if (dashIndex == -1) return emptyList()
        return withoutBuild.substring(dashIndex + 1)
            .split('.')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    /**
     * SemVer 2.0 comparison:
     * - Compares numeric major.minor.patch parts first.
     * - For identical base versions, a stable release (no pre-release suffix) is newer than a pre-release
     *   (e.g., `1.0.1` > `1.0.1-test.2` > `1.0.1-test.1` > `1.0.0`).
     * - Numeric pre-release identifiers compare as integers (`test.10` > `test.2`).
     */
    fun compare(versionA: String, versionB: String): Int {
        val partsA = parseNumericParts(versionA)
        val partsB = parseNumericParts(versionB)
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val a = partsA.getOrElse(i) { 0 }
            val b = partsB.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }

        val preA = parsePreReleaseIdentifiers(versionA)
        val preB = parsePreReleaseIdentifiers(versionB)
        if (preA.isEmpty() && preB.isEmpty()) return 0
        if (preA.isEmpty()) return 1 // Stable > Pre-release
        if (preB.isEmpty()) return -1 // Pre-release < Stable

        val maxPre = maxOf(preA.size, preB.size)
        for (i in 0 until maxPre) {
            if (i >= preA.size) return -1
            if (i >= preB.size) return 1
            val idA = preA[i]
            val idB = preB[i]
            val numA = idA.toIntOrNull()
            val numB = idB.toIntOrNull()
            val cmp = when {
                numA != null && numB != null -> numA.compareTo(numB)
                numA != null -> -1 // Numeric identifiers have lower precedence than non-numeric
                numB != null -> 1
                else -> idA.compareTo(idB, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    /** Returns true if [remoteTag] represents a strictly newer version than [currentVersion]. */
    fun isNewer(remoteTag: String, currentVersion: String): Boolean {
        if (parseNumericParts(remoteTag).isEmpty()) return false
        return compare(remoteTag, currentVersion) > 0
    }
}

class GitHubReleaseUpdater(
    private val context: Context,
    private val apiBaseUrl: String = DEFAULT_GITHUB_API_BASE_URL,
    private val okHttpClient: OkHttpClient = defaultOkHttpClient(),
    private val allowLoopbackForTests: Boolean = false,
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    suspend fun checkLatestRelease(
        repoSlug: String,
        currentVersionName: String,
        currentVersionCode: Int,
        minRequiredVersionCode: Int,
        channel: UpdateChannel = UpdateChannel.STABLE,
    ): Result<GitHubReleaseInfo?> = withContext(Dispatchers.IO) {
        try {
            val cleanRepo = repoSlug.trim()
            if (!isValidRepoSlug(cleanRepo)) {
                return@withContext Result.failure(
                    IllegalArgumentException("GitHub repository is not configured. Set owner/repo in Super Admin Settings.")
                )
            }

            val base = apiBaseUrl.trimEnd('/')
            val apiUrl = when (channel) {
                UpdateChannel.STABLE -> "$base/repos/$cleanRepo/releases/latest"
                UpdateChannel.ADMIN_STAFF_TEST -> "$base/repos/$cleanRepo/releases?per_page=15"
            }

            val request = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "DiplomaStudyHub-Android/$currentVersionName")
                .get()
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext Result.success(null)
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("GitHub Releases returned HTTP ${response.code}.")
                    )
                }
                val rawBody = response.body?.string()
                    ?: return@withContext Result.failure(IllegalStateException("Empty GitHub release response."))

                val selectedDto: GitHubLatestReleaseDto = when (channel) {
                    UpdateChannel.STABLE -> {
                        val adapter = moshi.adapter(GitHubLatestReleaseDto::class.java)
                        val dto = adapter.fromJson(rawBody)
                            ?: return@withContext Result.failure(IllegalStateException("Unable to parse GitHub release metadata."))
                        // Strictly block drafts and pre-releases on the STABLE (all-accounts) track.
                        if (dto.draft || dto.prerelease || dto.tagName.isBlank()) {
                            return@withContext Result.success(null)
                        }
                        dto
                    }

                    UpdateChannel.ADMIN_STAFF_TEST -> {
                        val listType = Types.newParameterizedType(List::class.java, GitHubLatestReleaseDto::class.java)
                        val adapter = moshi.adapter<List<GitHubLatestReleaseDto>>(listType)
                        val releases = adapter.fromJson(rawBody).orEmpty()
                        // Pick the highest SemVer non-draft release (including pre-release test builds AND stable rollouts)
                        // that has an attached Android APK asset.
                        val candidates = releases.filter { dto ->
                            !dto.draft &&
                                dto.tagName.isNotBlank() &&
                                dto.assets.any { it.name.endsWith(".apk", ignoreCase = true) }
                        }
                        if (candidates.isEmpty()) {
                            return@withContext Result.success(null)
                        }
                        candidates.maxWith { a, b -> SemVerComparator.compare(a.tagName, b.tagName) }
                    }
                }

                val isForce = minRequiredVersionCode > currentVersionCode
                val isNewer = SemVerComparator.isNewer(selectedDto.tagName, currentVersionName)
                if (!isNewer && !isForce) {
                    return@withContext Result.success(null)
                }

                val apkAsset = selectedDto.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                } ?: return@withContext Result.failure(
                    IllegalStateException("Release ${selectedDto.tagName} does not contain an Android .apk asset yet.")
                )

                if (!isAllowedDownloadUrl(apkAsset.browserDownloadUrl)) {
                    return@withContext Result.failure(
                        SecurityException("Blocked untrusted APK download host.")
                    )
                }

                val checksumAsset = selectedDto.assets.firstOrNull {
                    it.name.endsWith(".sha256", ignoreCase = true) ||
                        it.name.equals("${apkAsset.name}.sha256", ignoreCase = true)
                }
                val verifiedChecksumUrl = checksumAsset?.browserDownloadUrl?.takeIf { isAllowedDownloadUrl(it) }
                val effectiveChannel = if (selectedDto.prerelease) {
                    UpdateChannel.ADMIN_STAFF_TEST
                } else {
                    UpdateChannel.STABLE
                }

                Result.success(
                    GitHubReleaseInfo(
                        tagName = selectedDto.tagName,
                        title = selectedDto.name.ifBlank { "Diploma Study Hub ${selectedDto.tagName}" },
                        releaseNotes = selectedDto.body.ifBlank {
                            if (selectedDto.prerelease) {
                                "Admin & Staff test build for verifying options before rolling out to all student accounts."
                            } else {
                                "Performance improvements, bug fixes, and latest academic updates."
                            }
                        },
                        publishedAt = selectedDto.publishedAt,
                        apkName = apkAsset.name,
                        apkDownloadUrl = apkAsset.browserDownloadUrl,
                        apkSizeBytes = apkAsset.size,
                        checksumUrl = verifiedChecksumUrl,
                        isForceUpdate = isForce,
                        isPreRelease = selectedDto.prerelease,
                        channel = effectiveChannel,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Downloads the release APK into app-private cache (`cacheDir/app_updates/`)
     * and verifies SHA-256 integrity against the release `.sha256` file when present.
     */
    suspend fun downloadAndVerifyApk(
        release: GitHubReleaseInfo,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit,
        onVerifyingChecksum: () -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!isAllowedDownloadUrl(release.apkDownloadUrl)) {
                return@withContext Result.failure(SecurityException("Blocked untrusted APK download URL."))
            }

            val updatesDir = File(context.cacheDir, "app_updates").apply { mkdirs() }
            // Remove older cached APKs before downloading
            updatesDir.listFiles()?.forEach { it.delete() }

            val safeTag = release.tagName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetApk = File(updatesDir, "diploma_study_hub_$safeTag.apk")

            val request = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "DiplomaStudyHub-Android")
                .get()
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString()
                if (!isAllowedDownloadUrl(finalUrl)) {
                    return@withContext Result.failure(
                        SecurityException("Blocked redirect to untrusted download host.")
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("APK download failed (HTTP ${response.code}).")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty APK download stream."))

                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(targetApk).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                        output.flush()
                    }
                }

                if (downloaded <= 0L) {
                    targetApk.delete()
                    return@withContext Result.failure(IllegalStateException("Downloaded APK file is empty."))
                }

                // Verify SHA-256 integrity if release published a .sha256 checksum asset
                if (!release.checksumUrl.isNullOrBlank()) {
                    onVerifyingChecksum()
                    val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                    val expectedHex = fetchExpectedSha256(release.checksumUrl)
                    if (expectedHex != null && !actualHex.equals(expectedHex, ignoreCase = true)) {
                        targetApk.delete()
                        return@withContext Result.failure(
                            SecurityException("APK SHA-256 verification failed. File was discarded for safety.")
                        )
                    }
                }

                val integrityCheck = com.diplomastudyhub.security.AppIntegrityGuard.verifyDownloadedApkIntegrity(
                    context = context,
                    apkFile = targetApk,
                )
                if (integrityCheck.isFailure) {
                    targetApk.delete()
                    return@withContext Result.failure(
                        integrityCheck.exceptionOrNull()
                            ?: SecurityException("Downloaded APK failed anti-tamper signature verification.")
                    )
                }

                Result.success(targetApk)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchExpectedSha256(checksumUrl: String): String? {
        if (!isAllowedDownloadUrl(checksumUrl)) return null
        val req = Request.Builder()
            .url(checksumUrl)
            .header("User-Agent", "DiplomaStudyHub-Android")
            .get()
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                parseExpectedSha256(resp.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    private fun isAllowedDownloadUrl(rawUrl: String): Boolean {
        if (isTrustedGitHubUrl(rawUrl)) return true
        if (!allowLoopbackForTests) return false
        return try {
            val uri = URI(rawUrl.trim())
            val host = uri.host?.lowercase() ?: return false
            (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)) &&
                (host == "127.0.0.1" || host == "localhost")
        } catch (_: Exception) {
            false
        }
    }

    fun launchInAppInstall(activityContext: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return InstallLaunchResult.Error("Downloaded APK file is missing. Please download again.")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activityContext.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activityContext.packageName}"),
            )
            return InstallLaunchResult.NeedsUnknownSourcesPermission(settingsIntent)
        }

        return try {
            val apkUri = FileProvider.getUriForFile(
                activityContext,
                "${activityContext.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activityContext.startActivity(installIntent)
            InstallLaunchResult.Launched
        } catch (e: Exception) {
            InstallLaunchResult.Error(e.message ?: "Unable to open Android package installer.")
        }
    }

    companion object {
        const val DEFAULT_GITHUB_API_BASE_URL = "https://api.github.com"
        private val REPO_SLUG_REGEX = Regex("^[a-zA-Z0-9_.-]{1,64}/[a-zA-Z0-9_.-]{1,100}$")
        private val SHA256_REGEX = Regex("\\b([a-fA-F0-9]{64})\\b")

        private fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun isValidRepoSlug(repoSlug: String): Boolean = REPO_SLUG_REGEX.matches(repoSlug.trim())

        fun isTrustedGitHubUrl(rawUrl: String): Boolean {
            return try {
                val uri = URI(rawUrl.trim())
                if (!uri.scheme.equals("https", ignoreCase = true)) return false
                val host = uri.host?.lowercase() ?: return false
                host == "github.com" ||
                    host == "api.github.com" ||
                    host.endsWith(".githubusercontent.com")
            } catch (_: Exception) {
                false
            }
        }

        fun parseExpectedSha256(content: String): String? =
            SHA256_REGEX.find(content)?.groupValues?.getOrNull(1)?.lowercase()
    }
}
