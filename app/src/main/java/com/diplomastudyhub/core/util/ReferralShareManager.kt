package com.diplomastudyhub.core.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.updater.GitHubReleaseUpdater
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

enum class ReferralShareResult {
    LAUNCHED,
    COPIED,
    FALLBACK_CHOOSER,
    FAILED,
}

data class ReferralPayload(
    val referralCode: String,
    val shareUrl: String,
    val message: String,
)

object ReferralShareManager {

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val WHATSAPP_PACKAGE = "com.whatsapp"
    private const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"
    private const val TELEGRAM_PACKAGE = "org.telegram.messenger"

    /**
     * Generates a stable, human-friendly invite code (e.g. `DSH-7K4M9P`) from the user's UID
     * so each student, staff member, or admin has a consistent referral link without requiring
     * extra database migrations.
     */
    fun generateReferralCode(userId: String): String {
        val cleanId = userId.trim()
        if (cleanId.isEmpty()) return "DSH-STUDY1"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(cleanId.toByteArray(StandardCharsets.UTF_8))
        val suffix = buildString(6) {
            for (i in 0 until 6) {
                val idx = (digest[i].toInt() and 0xFF) % CODE_ALPHABET.length
                append(CODE_ALPHABET[idx])
            }
        }
        return "DSH-$suffix"
    }

    /**
     * Normalizes `owner/repo`, `https://github.com/owner/repo(.git)`, or
     * `https://<owner>.github.io/<repo>/...` into a validated `owner/repo` slug.
     * Rejects arbitrary or untrusted domains by returning an empty string.
     */
    fun normalizeRepoSlug(rawInput: String): String {
        val trimmed = rawInput.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        if (GitHubReleaseUpdater.isValidRepoSlug(trimmed)) return trimmed

        return try {
            val uri = java.net.URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            if (scheme != "https" && scheme != "http") return ""
            val host = uri.host?.lowercase() ?: return ""
            val segments = (uri.path ?: "")
                .split('/')
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            val candidate = when {
                host == "github.com" || host == "www.github.com" -> {
                    if (segments.size < 2) ""
                    else "${segments[0]}/${segments[1].removeSuffix(".git")}"
                }
                host.endsWith(".github.io") -> {
                    val owner = host.removeSuffix(".github.io")
                    val repo = segments.firstOrNull().orEmpty()
                    if (owner.isBlank() || repo.isBlank()) "" else "$owner/$repo"
                }
                else -> ""
            }
            if (GitHubReleaseUpdater.isValidRepoSlug(candidate)) candidate else ""
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Resolves the direct APK downloader URL (`https://<owner>.github.io/<repo>/download.html?ref=<CODE>`)
     * from a validated `owner/repo` slug (or GitHub/Pages URL). Opening or pasting this URL in a browser
     * immediately starts downloading ONLY the latest APK without redirecting to a GitHub page.
     */
    fun buildDownloadShareUrl(githubRepoSlug: String, referralCode: String): String {
        val cleanRepo = normalizeRepoSlug(githubRepoSlug)
        if (cleanRepo.isEmpty()) return ""
        val parts = cleanRepo.split('/', limit = 2)
        if (parts.size != 2) return ""
        val owner = parts[0].lowercase()
        val repo = parts[1]
        val baseUrl = "https://$owner.github.io/$repo/download.html"
        val cleanCode = referralCode.trim().replace(Regex("[^A-Za-z0-9_-]"), "")
        return if (cleanCode.isNotEmpty()) "$baseUrl?ref=$cleanCode" else baseUrl
    }

    /**
     * Builds the complete referral payload with personalized message, invite code, and download URL.
     */
    fun buildPayload(
        user: UserProfile,
        githubRepoSlug: String,
        branchLabel: String = "",
    ): ReferralPayload {
        val code = generateReferralCode(user.uid)
        val shareUrl = buildDownloadShareUrl(githubRepoSlug, code)
        val senderName = user.displayName.trim().ifBlank { "A friend" }
        val cleanBranch = branchLabel.trim().ifBlank { user.courseName.trim() }

        val message = buildString {
            append("Hey! ")
            append(senderName)
            append(" invited you to try Diploma Study Hub")
            if (cleanBranch.isNotBlank()) {
                append(" ($cleanBranch)")
            }
            append(" — verified polytechnic notes, previous question papers, lab manuals & model papers in one app.\n\n")
            append("Invite Code: $code")
            if (shareUrl.isNotBlank()) {
                append("\nDownload App: $shareUrl")
            }
        }

        return ReferralPayload(
            referralCode = code,
            shareUrl = shareUrl,
            message = message,
        )
    }

    fun copyToClipboard(context: Context, label: String, text: String): ReferralShareResult {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return ReferralShareResult.FAILED
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            ReferralShareResult.COPIED
        } catch (_: Exception) {
            ReferralShareResult.FAILED
        }
    }

    fun shareViaWhatsApp(context: Context, payload: ReferralPayload): ReferralShareResult {
        val pm = context.packageManager
        val targetPackage = listOf(WHATSAPP_PACKAGE, WHATSAPP_BUSINESS_PACKAGE).firstOrNull { pkg ->
            val probe = buildPlainTextSendIntent(payload.message).setPackage(pkg)
            probe.resolveActivity(pm) != null
        }

        if (targetPackage != null) {
            return runCatching {
                val intent = buildPlainTextSendIntent(payload.message)
                    .setPackage(targetPackage)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                ReferralShareResult.LAUNCHED
            }.getOrElse {
                shareViaWhatsAppWebOrChooser(context, payload)
            }
        }
        return shareViaWhatsAppWebOrChooser(context, payload)
    }

    private fun shareViaWhatsAppWebOrChooser(context: Context, payload: ReferralPayload): ReferralShareResult {
        val encoded = URLEncoder.encode(payload.message, StandardCharsets.UTF_8.name())
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (waIntent.resolveActivity(context.packageManager) != null) {
            return runCatching {
                context.startActivity(waIntent)
                ReferralShareResult.LAUNCHED
            }.getOrElse {
                shareViaSystemChooser(context, payload)
            }
        }
        return shareViaSystemChooser(context, payload)
    }

    fun shareViaTelegram(context: Context, payload: ReferralPayload): ReferralShareResult {
        val directIntent = buildPlainTextSendIntent(payload.message)
            .setPackage(TELEGRAM_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (directIntent.resolveActivity(context.packageManager) != null) {
            return runCatching {
                context.startActivity(directIntent)
                ReferralShareResult.LAUNCHED
            }.getOrElse {
                shareViaSystemChooser(context, payload)
            }
        }
        val encodedText = URLEncoder.encode(payload.message, StandardCharsets.UTF_8.name())
        val encodedUrl = URLEncoder.encode(payload.shareUrl, StandardCharsets.UTF_8.name())
        val webUri = if (payload.shareUrl.isNotBlank()) {
            "https://t.me/share/url?url=$encodedUrl&text=$encodedText"
        } else {
            "https://t.me/share/url?text=$encodedText"
        }
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (webIntent.resolveActivity(context.packageManager) != null) {
            return runCatching {
                context.startActivity(webIntent)
                ReferralShareResult.LAUNCHED
            }.getOrElse {
                shareViaSystemChooser(context, payload)
            }
        }
        return shareViaSystemChooser(context, payload)
    }

    fun shareViaSms(context: Context, payload: ReferralPayload): ReferralShareResult {
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
            putExtra("sms_body", payload.message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (smsIntent.resolveActivity(context.packageManager) != null) {
            return runCatching {
                context.startActivity(smsIntent)
                ReferralShareResult.LAUNCHED
            }.getOrElse {
                shareViaSystemChooser(context, payload)
            }
        }
        return shareViaSystemChooser(context, payload)
    }

    fun shareViaSystemChooser(context: Context, payload: ReferralPayload): ReferralShareResult {
        return try {
            val sendIntent = buildPlainTextSendIntent(payload.message)
            val chooser = Intent.createChooser(sendIntent, "Refer Diploma Study Hub to Friends").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            ReferralShareResult.FALLBACK_CHOOSER
        } catch (_: Exception) {
            ReferralShareResult.FAILED
        }
    }

    internal fun buildPlainTextSendIntent(message: String): Intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Join me on Diploma Study Hub")
        putExtra(Intent.EXTRA_TEXT, message)
    }
}
