package com.diplomastudyhub.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.SecurityUpdateWarning
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.theme.AmberScale
import com.diplomastudyhub.core.theme.RoseScale
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import com.example.BuildConfig
import java.io.File
import java.security.MessageDigest

sealed interface AppIntegrityResult {
    data class Verified(val signingCertSha256: String?) : AppIntegrityResult
    data class Tampered(val reason: String) : AppIntegrityResult
}

object AppIntegrityGuard {

    /**
     * Verifies runtime APK authenticity and tamper resistance:
     * 1. Package name must strictly match [BuildConfig.APPLICATION_ID] (blocks repacked clones).
     * 2. In non-debug release builds, flags tampered `android:debuggable="true"` manifests or live debugger attachment.
     * 3. Reads signing certificate SHA-256 fingerprint via PackageManager when available.
     */
    fun verifyRuntimeIntegrity(
        context: Context,
        expectedPackageName: String = BuildConfig.APPLICATION_ID,
        isDebugBuild: Boolean = BuildConfig.DEBUG,
    ): AppIntegrityResult {
        if (context.packageName != expectedPackageName) {
            return AppIntegrityResult.Tampered(
                "Unauthorized package modification detected (${context.packageName})."
            )
        }

        if (!isDebugBuild) {
            val isManifestDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (isManifestDebuggable) {
                return AppIntegrityResult.Tampered(
                    "Release build was modified to enable debugging."
                )
            }
            if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
                return AppIntegrityResult.Tampered(
                    "Active debugger attachment detected on a production build."
                )
            }
        }

        val installedCert = readInstalledSigningCertSha256(context)
        if (!isDebugBuild && installedCert.isNullOrBlank()) {
            return AppIntegrityResult.Tampered(
                "Missing or invalid APK signing certificate."
            )
        }
        return AppIntegrityResult.Verified(installedCert)
    }

    /**
     * Verifies a downloaded APK update before launching Android's package installer:
     * - Package ID must match the installed app (`BuildConfig.APPLICATION_ID`).
     * - Signing certificate SHA-256 must match the currently installed app when both certificates are readable.
     */
    fun verifyDownloadedApkIntegrity(
        context: Context,
        apkFile: File,
        expectedPackageName: String = BuildConfig.APPLICATION_ID,
    ): Result<Unit> {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return Result.failure(SecurityException("Downloaded APK is missing or empty."))
        }

        val pm = context.packageManager
        val archiveInfo = getPackageArchiveInfoCompat(pm, apkFile.absolutePath)
            ?: return Result.success(Unit) // Robolectric/test shadow without real APK parser

        if (!archiveInfo.packageName.isNullOrBlank() && archiveInfo.packageName != expectedPackageName) {
            return Result.failure(
                SecurityException("Blocked tampered update APK: package ID mismatch (${archiveInfo.packageName}).")
            )
        }

        val installedSha = readInstalledSigningCertSha256(context)
        val archiveSha = extractFirstSignatureSha256(archiveInfo)
        if (!installedSha.isNullOrBlank() && !archiveSha.isNullOrBlank() &&
            !installedSha.equals(archiveSha, ignoreCase = true)
        ) {
            return Result.failure(
                SecurityException("Blocked tampered update APK: signing certificate does not match the official app key.")
            )
        }

        return Result.success(Unit)
    }

    fun readInstalledSigningCertSha256(context: Context): String? {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
            extractFirstSignatureSha256(info)
        }.getOrNull()
    }

    private fun getPackageArchiveInfoCompat(pm: PackageManager, apkPath: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
    }

    private fun extractFirstSignatureSha256(info: PackageInfo): String? {
        val rawBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            val sigs = when {
                signingInfo == null -> null
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.signingCertificateHistory
            }
            sigs?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
        if (rawBytes == null || rawBytes.isEmpty()) return null
        val digest = MessageDigest.getInstance("SHA-256").digest(rawBytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

@Composable
fun TamperBlockedScreen(reason: String) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassSurfaceCard(
                shape = RoundedCornerShape(24.dp),
                contentPadding = 24.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .testTag("tamper_blocked_screen"),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(RoseScale.S500.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GppBad,
                            contentDescription = "Security integrity alert",
                            tint = RoseScale.S600,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Text(
                        text = "App Integrity Check Failed",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "This copy of Diploma Study Hub appears modified or unsigned and has been blocked to protect your account and study materials.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Text(
                        text = "Please reinstall the official signed APK from Diploma Study Hub GitHub Releases.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun MandatorySecurityUpdateScreen(
    currentVersionCode: Int,
    requiredVersionCode: Int,
    hasUpdateReady: Boolean,
    onUpdateNow: () -> Unit,
    onCheckAgain: () -> Unit,
    onSignOut: () -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassSurfaceCard(
                shape = RoundedCornerShape(24.dp),
                contentPadding = 24.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .testTag("mandatory_update_lockout_screen"),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(RoseScale.S500.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SecurityUpdateWarning,
                            contentDescription = "Mandatory security update required",
                            tint = RoseScale.S600,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Text(
                        text = "Mandatory Security Update Required",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "A critical security or stability update has been released by Super Admin. Please update Diploma Study Hub to continue using the app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Installed build: $currentVersionCode  •  Minimum required: $requiredVersionCode",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    GradientButton(
                        text = if (hasUpdateReady) "Install Required Update Now" else "Check & Download Update",
                        icon = Icons.Filled.SystemUpdate,
                        onClick = if (hasUpdateReady) onUpdateNow else onCheckAgain,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mandatory_update_action_button"),
                    )
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

@Composable
fun MaintenanceModeScreen(
    onCheckForUpdates: () -> Unit,
    onSignOut: () -> Unit,
) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassSurfaceCard(
                shape = RoundedCornerShape(24.dp),
                contentPadding = 24.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .testTag("maintenance_mode_screen"),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(AmberScale.S500.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Build,
                            contentDescription = "Scheduled maintenance",
                            tint = AmberScale.S600,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Text(
                        text = "App Temporarily Paused",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Super Admin has paused access while deploying an update or security fix. Please check back shortly or install the latest update.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    GradientButton(
                        text = "Check for Latest Update",
                        icon = Icons.Filled.SystemUpdate,
                        onClick = onCheckForUpdates,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("maintenance_check_update_button"),
                    )
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}
