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
}
