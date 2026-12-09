package com.diplomastudyhub.updater

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(val currentVersion: String) : AppUpdateUiState
    data class UpdateAvailable(val release: GitHubReleaseInfo) : AppUpdateUiState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : AppUpdateUiState {
        val progressFraction: Float?
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
    }
    data class VerifyingChecksum(val release: GitHubReleaseInfo) : AppUpdateUiState
    data class ReadyToInstall(val release: GitHubReleaseInfo, val apkFile: File) : AppUpdateUiState
    data class NeedsInstallPermission(
        val release: GitHubReleaseInfo,
        val apkFile: File,
        val settingsIntent: Intent,
    ) : AppUpdateUiState
    data class Error(val message: String, val release: GitHubReleaseInfo? = null) : AppUpdateUiState
}

class AppUpdateViewModel(
    private val updater: GitHubReleaseUpdater,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val currentVersionCode: Int = BuildConfig.VERSION_CODE,
) : ViewModel() {

    private val _uiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private val _showPopup = MutableStateFlow(false)
    val showPopup: StateFlow<Boolean> = _showPopup.asStateFlow()

    private var lastCheckedKey: String = ""
    private var checkJob: Job? = null
    private var checkSequence: Long = 0L

    /**
     * Automatically checks GitHub Releases when the app opens (and re-checks if
     * Firestore appConfig updates the repo slug/minVersionCode or when an Admin/Staff user
     * signs in and unlocks the ADMIN_STAFF_TEST pre-release track).
     */
    fun checkAutomaticallyIfNeeded(
        repoSlug: String,
        minRequiredVersionCode: Int,
        channel: UpdateChannel = UpdateChannel.STABLE,
    ) {
        val cleanRepo = repoSlug.trim()
        val key = "$cleanRepo|$minRequiredVersionCode|${channel.name}"
        if (cleanRepo.isBlank() || key == lastCheckedKey) return
        val current = _uiState.value
        if (current is AppUpdateUiState.Downloading || current is AppUpdateUiState.VerifyingChecksum) {
            return
        }
        lastCheckedKey = key
        checkForUpdates(
            repoSlug = cleanRepo,
            minRequiredVersionCode = minRequiredVersionCode,
            manualTrigger = false,
            channel = channel,
        )
    }

    fun checkForUpdates(
        repoSlug: String,
        minRequiredVersionCode: Int,
        manualTrigger: Boolean,
        channel: UpdateChannel = UpdateChannel.STABLE,
    ) {
        val cleanRepo = repoSlug.trim()
        if (cleanRepo.isBlank()) {
            if (manualTrigger) {
                _uiState.value = AppUpdateUiState.Error(
                    "GitHub Releases repo is not set yet. Build via GitHub Actions or set owner/repo in Super Admin Settings."
                )
                _showPopup.value = true
            }
            return
        }

        checkJob?.cancel()
        val token = ++checkSequence
        checkJob = viewModelScope.launch {
            _uiState.value = AppUpdateUiState.Checking
            if (manualTrigger) _showPopup.value = true

            val result = updater.checkLatestRelease(
                repoSlug = cleanRepo,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                minRequiredVersionCode = minRequiredVersionCode,
                channel = channel,
            )

            if (token != checkSequence) return@launch

            result.onSuccess { release ->
                if (release != null) {
                    _uiState.value = AppUpdateUiState.UpdateAvailable(release)
                    _showPopup.value = true
                } else {
                    _uiState.value = AppUpdateUiState.UpToDate(currentVersionName)
                    _showPopup.value = manualTrigger
                }
            }.onFailure { err ->
                if (manualTrigger) {
                    _uiState.value = AppUpdateUiState.Error(err.message ?: "Unable to check GitHub Releases.")
                    _showPopup.value = true
                } else {
                    _uiState.value = AppUpdateUiState.Idle
                }
            }
        }
    }

    fun startDownloadAndInstall(activityContext: Context, release: GitHubReleaseInfo) {
        viewModelScope.launch {
            _uiState.value = AppUpdateUiState.Downloading(release, 0L, release.apkSizeBytes)
            val result = updater.downloadAndVerifyApk(
                release = release,
                onProgress = { downloaded, total ->
                    _uiState.value = AppUpdateUiState.Downloading(release, downloaded, total)
                },
                onVerifyingChecksum = {
                    _uiState.value = AppUpdateUiState.VerifyingChecksum(release)
                },
            )
            result.onSuccess { apkFile ->
                triggerInstall(activityContext, release, apkFile)
            }.onFailure { err ->
                _uiState.value = AppUpdateUiState.Error(
                    message = err.message ?: "Download failed. Check your connection and retry.",
                    release = release,
                )
            }
        }
    }

    fun triggerInstall(activityContext: Context, release: GitHubReleaseInfo, apkFile: File) {
        when (val launch = updater.launchInAppInstall(activityContext, apkFile)) {
            InstallLaunchResult.Launched -> {
                _uiState.value = AppUpdateUiState.ReadyToInstall(release, apkFile)
            }
            is InstallLaunchResult.NeedsUnknownSourcesPermission -> {
                _uiState.value = AppUpdateUiState.NeedsInstallPermission(release, apkFile, launch.settingsIntent)
            }
            is InstallLaunchResult.Error -> {
                _uiState.value = AppUpdateUiState.Error(launch.message, release)
            }
        }
    }

    fun reopenPopup() {
        _showPopup.value = true
    }

    fun dismissPopup() {
        val current = _uiState.value
        val forced = when (current) {
            is AppUpdateUiState.UpdateAvailable -> current.release.isForceUpdate
            is AppUpdateUiState.Downloading -> true
            is AppUpdateUiState.VerifyingChecksum -> true
            is AppUpdateUiState.ReadyToInstall -> current.release.isForceUpdate
            is AppUpdateUiState.NeedsInstallPermission -> current.release.isForceUpdate
            else -> false
        }
        if (!forced) {
            _showPopup.value = false
        }
    }

    /** Clears any Admin/Staff pre-release test update prompt if the user signs out on a shared device. */
    fun clearPreReleaseIfSignedOut() {
        val current = _uiState.value
        val isPreRelease = when (current) {
            is AppUpdateUiState.UpdateAvailable -> current.release.isPreRelease
            is AppUpdateUiState.ReadyToInstall -> current.release.isPreRelease
            is AppUpdateUiState.NeedsInstallPermission -> current.release.isPreRelease
            is AppUpdateUiState.Error -> current.release?.isPreRelease == true
            else -> false
        }
        if (isPreRelease) {
            _uiState.value = AppUpdateUiState.Idle
            _showPopup.value = false
            lastCheckedKey = ""
        }
    }
}
