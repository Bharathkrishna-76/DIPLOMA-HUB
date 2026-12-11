package com.diplomastudyhub.core.util

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object FormatUtils {
    private val shortDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    fun formatDate(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        return shortDateFormat.format(date)
    }

    fun formatDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        return dateTimeFormat.format(date)
    }

    fun formatEpoch(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Recently"
        return shortDateFormat.format(Date(epochMillis))
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "PDF"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun toSafeId(raw: String): String {
        val cleaned = raw.trim().lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(64)
        return if (cleaned.isNotEmpty()) cleaned else "item_${System.currentTimeMillis()}"
    }

    /**
     * Splits a filename into `(baseName, extensionWithDot)` so users can rename documents cleanly
     * without accidentally removing or breaking the file extension (e.g. `.pdf`, `.docx`).
     */
    fun splitFileName(rawFileName: String): Pair<String, String> {
        val trimmed = rawFileName.trim().substringAfterLast('/').substringAfterLast('\\')
        if (trimmed.isEmpty()) return "document" to ".pdf"
        val lastDot = trimmed.lastIndexOf('.')
        if (lastDot <= 0 || lastDot == trimmed.lastIndex) {
            return trimmed to ".pdf"
        }
        val base = trimmed.substring(0, lastDot).trim()
        val ext = trimmed.substring(lastDot).trim().lowercase(Locale.US)
        val safeExt = if (ext.matches(Regex("^\\.[a-z0-9]{1,8}$"))) ext else ".pdf"
        return (base.ifBlank { "document" }) to safeExt
    }

    /**
     * Builds a sanitized, human-readable filename preserving the original file extension.
     */
    fun buildCleanFileName(customBaseName: String, originalFileName: String): String {
        val (origBase, ext) = splitFileName(originalFileName)
        var candidate = customBaseName.trim()
        if (candidate.lowercase(Locale.US).endsWith(ext)) {
            candidate = candidate.dropLast(ext.length).trim()
        }
        val sanitized = candidate
            .replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim('.', ' ')
            .take(240 - ext.length)
        val finalBase = sanitized.ifBlank { origBase }
        return "$finalBase$ext"
    }

    /**
     * Converts a raw attached filename (e.g. `unit_1-thermodynamics_notes.pdf`) into a clean
     * suggested title (`Unit 1 Thermodynamics Notes`) for easy editing.
     */
    fun suggestReadableTitle(rawFileName: String): String {
        val (base, _) = splitFileName(rawFileName)
        return base
            .replace(Regex("[_\\-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.length <= 3 && word.all { it.isUpperCase() || it.isDigit() }) word
                else word.replaceFirstChar { ch -> ch.titlecase(Locale.getDefault()) }
            }
            .take(180)
    }
}
