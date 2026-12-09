package com.diplomastudyhub.updater

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.diplomastudyhub.core.util.FormatUtils
import com.example.BuildConfig

@Composable
fun AppUpdateDialog(
    uiState: AppUpdateUiState,
    onStartDownload: (GitHubReleaseInfo) -> Unit,
    onInstallApk: (GitHubReleaseInfo, java.io.File) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val current = uiState
        if (current is AppUpdateUiState.NeedsInstallPermission) {
            onInstallApk(current.release, current.apkFile)
        }
    }

    val isBlocking = when (uiState) {
        is AppUpdateUiState.Downloading,
        is AppUpdateUiState.VerifyingChecksum -> true
        is AppUpdateUiState.UpdateAvailable -> uiState.release.isForceUpdate
        is AppUpdateUiState.ReadyToInstall -> uiState.release.isForceUpdate
        is AppUpdateUiState.NeedsInstallPermission -> uiState.release.isForceUpdate
        else -> false
    }

    AlertDialog(
        onDismissRequest = { if (!isBlocking) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isBlocking,
            dismissOnClickOutside = !isBlocking,
        ),
        icon = {
            Icon(
                imageVector = when (uiState) {
                    is AppUpdateUiState.UpToDate -> Icons.Filled.CheckCircle
                    is AppUpdateUiState.VerifyingChecksum -> Icons.Filled.Security
                    is AppUpdateUiState.ReadyToInstall,
                    is AppUpdateUiState.NeedsInstallPermission -> Icons.Filled.InstallMobile
                    else -> Icons.Filled.SystemUpdate
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
        },
        title = {
            Text(
                text = when (uiState) {
                    is AppUpdateUiState.Checking -> "Checking GitHub Releases..."
                    is AppUpdateUiState.UpToDate -> "You're Up to Date"
                    is AppUpdateUiState.UpdateAvailable -> when {
                        uiState.release.isPreRelease && uiState.release.isForceUpdate -> "Required Test Update"
                        uiState.release.isPreRelease -> "Test Update (Admin & Staff)"
                        uiState.release.isForceUpdate -> "Required Update Available"
                        else -> "New Update Available"
                    }
                    is AppUpdateUiState.Downloading -> "Downloading Update..."
                    is AppUpdateUiState.VerifyingChecksum -> "Verifying Package Integrity..."
                    is AppUpdateUiState.ReadyToInstall -> "Ready to Install"
                    is AppUpdateUiState.NeedsInstallPermission -> "Allow In-App Install"
                    is AppUpdateUiState.Error -> "Update Check Failed"
                    AppUpdateUiState.Idle -> "App Update"
                },
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                when (uiState) {
                    AppUpdateUiState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text("Fetching the latest signed APK from GitHub Releases...")
                        }
                    }

                    is AppUpdateUiState.UpToDate -> {
                        Text("Diploma Study Hub v${uiState.currentVersion} is already the latest version.")
                    }

                    is AppUpdateUiState.UpdateAvailable -> {
                        ReleaseSummaryBody(release = uiState.release)
                    }

                is AppUpdateUiState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Downloading ${uiState.release.apkName} inside the app...",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val fraction = uiState.progressFraction
                        if (fraction != null) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "${(fraction * 100).toInt()}% • ${FormatUtils.formatFileSize(uiState.bytesDownloaded)} / ${FormatUtils.formatFileSize(uiState.totalBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "${FormatUtils.formatFileSize(uiState.bytesDownloaded)} downloaded",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is AppUpdateUiState.VerifyingChecksum -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Verifying SHA-256 checksum before launching the installer...")
                    }
                }

                is AppUpdateUiState.ReadyToInstall -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${uiState.release.title} has been downloaded and verified.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "Tap Install Now if the Android installer sheet did not open automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is AppUpdateUiState.NeedsInstallPermission -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Because Diploma Study Hub updates directly from GitHub Releases, Android needs permission to install updates from this app.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "Tap Allow Install Permission, enable 'Allow from this source', then return to finish installing ${uiState.release.tagName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is AppUpdateUiState.Error -> {
                    Text(
                        text = uiState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                AppUpdateUiState.Idle -> Unit
            }
            }
        },
        confirmButton = {
            when (uiState) {
                is AppUpdateUiState.UpdateAvailable -> {
                    Button(
                        onClick = { onStartDownload(uiState.release) },
                        modifier = Modifier.testTag("update_download_install_button"),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download & Install")
                    }
                }

                is AppUpdateUiState.ReadyToInstall -> {
                    Button(
                        onClick = { onInstallApk(uiState.release, uiState.apkFile) },
                        modifier = Modifier.testTag("update_install_now_button"),
                    ) {
                        Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Install Now")
                    }
                }

                is AppUpdateUiState.NeedsInstallPermission -> {
                    Button(
                        onClick = { unknownSourcesLauncher.launch(uiState.settingsIntent) },
                        modifier = Modifier.testTag("update_allow_install_button"),
                    ) {
                        Text("Allow Install Permission")
                    }
                }

                is AppUpdateUiState.Error -> {
                    if (uiState.release != null) {
                        Button(onClick = { onStartDownload(uiState.release) }) {
                            Text("Retry Download")
                        }
                    } else {
                        Button(onClick = onDismiss) { Text("Close") }
                    }
                }

                is AppUpdateUiState.UpToDate -> {
                    Button(onClick = onDismiss) { Text("OK") }
                }

                else -> Unit
            }
        },
        dismissButton = {
            if (!isBlocking && uiState !is AppUpdateUiState.UpToDate && uiState !is AppUpdateUiState.Checking) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("update_later_button"),
                ) {
                    Text("Later")
                }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReleaseSummaryBody(release: GitHubReleaseInfo) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME} → ${release.tagName}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Surface(
                color = if (release.isPreRelease) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("update_channel_badge"),
            ) {
                Text(
                    text = if (release.isPreRelease) "TEST • ADMIN & STAFF" else "STABLE ROLLOUT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (release.isPreRelease) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            if (release.apkSizeBytes > 0L) {
                Text(
                    text = FormatUtils.formatFileSize(release.apkSizeBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
        Text(
            text = release.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = release.releaseNotes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
            )
        }
        Text(
            text = if (release.isPreRelease) {
                "Pre-release test build for Admin & Staff only. Verify all options here before rolling out to all student accounts."
            } else {
                "Downloads directly from GitHub Releases and installs inside the app (no Play Store required)."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun HomeUpdateAvailableCard(
    release: GitHubReleaseInfo,
    onOpenUpdatePopup: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_update_banner_card"),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            val stackButton = maxWidth < 310.dp || LocalDensity.current.fontScale >= 1.25f
            if (stackButton) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (release.isPreRelease) {
                                    "Test Update ${release.tagName} (Admin & Staff)"
                                } else {
                                    "App Update ${release.tagName} Available"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = if (release.isPreRelease) {
                                    "Pre-release build to verify options before student rollout."
                                } else {
                                    "Download & install directly inside Diploma Study Hub."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                    Button(
                        onClick = onOpenUpdatePopup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("home_update_banner_button"),
                    ) {
                        Text("Update")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (release.isPreRelease) {
                                "Test Update ${release.tagName} (Admin & Staff)"
                            } else {
                                "App Update ${release.tagName} Available"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = if (release.isPreRelease) {
                                "Pre-release build to verify options before student rollout."
                            } else {
                                "Download & install directly inside Diploma Study Hub."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                    Button(
                        onClick = onOpenUpdatePopup,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("home_update_banner_button"),
                    ) {
                        Text("Update")
                    }
                }
            }
        }
    }
}
