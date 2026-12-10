package com.diplomastudyhub.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.diplomastudyhub.core.model.DocumentFormat
import com.diplomastudyhub.core.model.StudyMaterial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Context.studyCompanionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "diploma_hub_study_companion"
)

enum class ReaderThemeMode(val label: String) {
    DAY("Day"),
    SEPIA("Sepia"),
    NIGHT("Night");

    companion object {
        fun fromRaw(raw: String?): ReaderThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DAY
    }
}

data class OfflineVaultEntry(
    val materialId: String,
    val title: String,
    val subjectName: String = "",
    val branchName: String = "",
    val semester: Int = 1,
    val category: String = "",
    val fileName: String = "",
    val mimeType: String = DocumentFormat.PDF.primaryMimeType,
    val fileSizeBytes: Long = 0L,
    val savedAtMs: Long = 0L,
) {
    val format: DocumentFormat
        get() = DocumentFormat.detectOrDefault(fileName, mimeType)
}

data class ReadingProgressEntry(
    val materialId: String,
    val title: String,
    val fileName: String = "",
    val mimeType: String = DocumentFormat.PDF.primaryMimeType,
    val currentPage: Int = 0,
    val totalPages: Int = 1,
    val updatedAtMs: Long = 0L,
) {
    val progressFraction: Float
        get() = if (totalPages <= 0) 0f else ((currentPage + 1).toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
}

data class DocumentNoteEntry(
    val materialId: String,
    val materialTitle: String,
    val pageLabel: String = "",
    val noteText: String = "",
    val updatedAtMs: Long = 0L,
)

data class StudyInsights(
    val currentStreakDays: Int = 0,
    val lastStudyDateIso: String = "",
    val totalDocsRead: Int = 0,
    val focusSessionsCompleted: Int = 0,
    val totalFocusMinutes: Int = 0,
)

/**
 * Strictly app-private study companion store (DataStore + internal filesDir/secure_offline_vault/).
 * Never writes to Downloads or external storage, and never exposes shareable URIs.
 */
class StudyCompanionStore(private val context: Context) {

    private val offlineVaultKey = stringPreferencesKey("offline_vault_entries_v1")
    private val readingProgressKey = stringPreferencesKey("reading_progress_v1")
    private val documentNotesKey = stringPreferencesKey("document_notes_v1")
    private val readerThemeKey = stringPreferencesKey("reader_theme_mode_v1")
    private val studyInsightsKey = stringPreferencesKey("study_insights_v1")

    private val vaultDir: File
        get() = File(context.filesDir, "secure_offline_vault").apply {
            if (!exists()) mkdirs()
        }

    private fun vaultFileFor(materialId: String): File {
        val safeId = materialId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "doc" }
        return File(vaultDir, "$safeId.vault")
    }

    val readerThemeFlow: Flow<ReaderThemeMode> = context.studyCompanionDataStore.data.map { prefs ->
        ReaderThemeMode.fromRaw(prefs[readerThemeKey])
    }

    val offlineEntriesFlow: Flow<List<OfflineVaultEntry>> = context.studyCompanionDataStore.data.map { prefs ->
        parseOfflineEntries(prefs[offlineVaultKey])
            .filter { entry ->
                val f = vaultFileFor(entry.materialId)
                f.exists() && f.length() > 0L
            }
            .sortedByDescending { it.savedAtMs }
    }

    val readingProgressListFlow: Flow<List<ReadingProgressEntry>> = context.studyCompanionDataStore.data.map { prefs ->
        parseReadingProgress(prefs[readingProgressKey]).sortedByDescending { it.updatedAtMs }
    }

    val documentNotesFlow: Flow<List<DocumentNoteEntry>> = context.studyCompanionDataStore.data.map { prefs ->
        parseDocumentNotes(prefs[documentNotesKey]).sortedByDescending { it.updatedAtMs }
    }

    val studyInsightsFlow: Flow<StudyInsights> = context.studyCompanionDataStore.data.map { prefs ->
        parseInsights(prefs[studyInsightsKey])
    }

    suspend fun setReaderTheme(mode: ReaderThemeMode) {
        context.studyCompanionDataStore.edit { prefs ->
            prefs[readerThemeKey] = mode.name
        }
    }

    /**
     * Copies an already-streamed document into app-private storage (filesDir/secure_offline_vault/).
     * Invisible to system Downloads, file managers, and third-party apps; readable ONLY inside the app.
     */
    suspend fun saveToOfflineLocker(
        materialId: String,
        title: String,
        fileName: String,
        mimeType: String,
        sourceFile: File,
        subjectName: String = "",
        branchName: String = "",
        semester: Int = 1,
        category: String = "",
    ): Result<OfflineVaultEntry> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceFile.exists() && sourceFile.length() > 0L) {
                "Document is not loaded yet."
            }
            val dest = vaultFileFor(materialId)
            val tmp = File(vaultDir, "${dest.name}.tmp")
            sourceFile.inputStream().use { input ->
                tmp.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            val entry = OfflineVaultEntry(
                materialId = materialId,
                title = title.ifBlank { fileName.ifBlank { "Document" } },
                subjectName = subjectName,
                branchName = branchName,
                semester = semester,
                category = category,
                fileName = fileName,
                mimeType = mimeType,
                fileSizeBytes = dest.length(),
                savedAtMs = System.currentTimeMillis(),
            )
            context.studyCompanionDataStore.edit { prefs ->
                val current = parseOfflineEntries(prefs[offlineVaultKey])
                    .filterNot { it.materialId == materialId }
                    .toMutableList()
                current.add(0, entry)
                prefs[offlineVaultKey] = serializeOfflineEntries(current.take(60))
            }
            entry
        }
    }

    fun getOfflineFile(materialId: String): File? {
        val f = vaultFileFor(materialId)
        return if (f.exists() && f.length() > 0L) f else null
    }

    suspend fun removeFromOfflineLocker(materialId: String) = withContext(Dispatchers.IO) {
        runCatching { vaultFileFor(materialId).delete() }
        context.studyCompanionDataStore.edit { prefs ->
            val updated = parseOfflineEntries(prefs[offlineVaultKey])
                .filterNot { it.materialId == materialId }
            prefs[offlineVaultKey] = serializeOfflineEntries(updated)
        }
    }

    suspend fun saveReadingProgress(
        materialId: String,
        title: String,
        fileName: String,
        mimeType: String,
        currentPage: Int,
        totalPages: Int,
    ) {
        if (materialId.isBlank()) return
        context.studyCompanionDataStore.edit { prefs ->
            val current = parseReadingProgress(prefs[readingProgressKey])
                .filterNot { it.materialId == materialId }
                .toMutableList()
            current.add(
                0,
                ReadingProgressEntry(
                    materialId = materialId,
                    title = title.ifBlank { "Document" },
                    fileName = fileName,
                    mimeType = mimeType,
                    currentPage = currentPage.coerceAtLeast(0),
                    totalPages = totalPages.coerceAtLeast(1),
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
            prefs[readingProgressKey] = serializeReadingProgress(current.take(25))
        }
    }

    suspend fun saveDocumentNote(
        materialId: String,
        materialTitle: String,
        pageLabel: String,
        noteText: String,
    ) {
        if (materialId.isBlank()) return
        val clean = noteText.trim()
        context.studyCompanionDataStore.edit { prefs ->
            val current = parseDocumentNotes(prefs[documentNotesKey])
                .filterNot { it.materialId == materialId }
                .toMutableList()
            if (clean.isNotBlank()) {
                current.add(
                    0,
                    DocumentNoteEntry(
                        materialId = materialId,
                        materialTitle = materialTitle.ifBlank { "Document" },
                        pageLabel = pageLabel,
                        noteText = clean.take(4000),
                        updatedAtMs = System.currentTimeMillis(),
                    )
                )
            }
            prefs[documentNotesKey] = serializeDocumentNotes(current.take(100))
        }
    }

    suspend fun deleteDocumentNote(materialId: String) {
        context.studyCompanionDataStore.edit { prefs ->
            val updated = parseDocumentNotes(prefs[documentNotesKey])
                .filterNot { it.materialId == materialId }
            prefs[documentNotesKey] = serializeDocumentNotes(updated)
        }
    }

    suspend fun recordDocumentOpened() {
        val today = todayIso()
        val yesterday = yesterdayIso()
        context.studyCompanionDataStore.edit { prefs ->
            val cur = parseInsights(prefs[studyInsightsKey])
            val nextStreak = when (cur.lastStudyDateIso) {
                today -> cur.currentStreakDays.coerceAtLeast(1)
                yesterday -> cur.currentStreakDays + 1
                else -> 1
            }
            val updated = cur.copy(
                currentStreakDays = nextStreak,
                lastStudyDateIso = today,
                totalDocsRead = cur.totalDocsRead + 1,
            )
            prefs[studyInsightsKey] = serializeInsights(updated)
        }
    }

    suspend fun recordFocusSession(minutes: Int) {
        val safeMinutes = minutes.coerceIn(1, 180)
        val today = todayIso()
        val yesterday = yesterdayIso()
        context.studyCompanionDataStore.edit { prefs ->
            val cur = parseInsights(prefs[studyInsightsKey])
            val nextStreak = when (cur.lastStudyDateIso) {
                today -> cur.currentStreakDays.coerceAtLeast(1)
                yesterday -> cur.currentStreakDays + 1
                else -> 1
            }
            val updated = cur.copy(
                currentStreakDays = nextStreak,
                lastStudyDateIso = today,
                focusSessionsCompleted = cur.focusSessionsCompleted + 1,
                totalFocusMinutes = cur.totalFocusMinutes + safeMinutes,
            )
            prefs[studyInsightsKey] = serializeInsights(updated)
        }
    }

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun yesterdayIso(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun parseOfflineEntries(raw: String?): List<OfflineVaultEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("materialId")
                if (id.isBlank()) return@mapNotNull null
                OfflineVaultEntry(
                    materialId = id,
                    title = obj.optString("title"),
                    subjectName = obj.optString("subjectName"),
                    branchName = obj.optString("branchName"),
                    semester = obj.optInt("semester", 1),
                    category = obj.optString("category"),
                    fileName = obj.optString("fileName"),
                    mimeType = obj.optString("mimeType", DocumentFormat.PDF.primaryMimeType),
                    fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                    savedAtMs = obj.optLong("savedAtMs", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeOfflineEntries(list: List<OfflineVaultEntry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("materialId", e.materialId)
                    put("title", e.title)
                    put("subjectName", e.subjectName)
                    put("branchName", e.branchName)
                    put("semester", e.semester)
                    put("category", e.category)
                    put("fileName", e.fileName)
                    put("mimeType", e.mimeType)
                    put("fileSizeBytes", e.fileSizeBytes)
                    put("savedAtMs", e.savedAtMs)
                }
            )
        }
        return arr.toString()
    }

    private fun parseReadingProgress(raw: String?): List<ReadingProgressEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("materialId")
                if (id.isBlank()) return@mapNotNull null
                ReadingProgressEntry(
                    materialId = id,
                    title = obj.optString("title"),
                    fileName = obj.optString("fileName"),
                    mimeType = obj.optString("mimeType", DocumentFormat.PDF.primaryMimeType),
                    currentPage = obj.optInt("currentPage", 0),
                    totalPages = obj.optInt("totalPages", 1),
                    updatedAtMs = obj.optLong("updatedAtMs", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeReadingProgress(list: List<ReadingProgressEntry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("materialId", e.materialId)
                    put("title", e.title)
                    put("fileName", e.fileName)
                    put("mimeType", e.mimeType)
                    put("currentPage", e.currentPage)
                    put("totalPages", e.totalPages)
                    put("updatedAtMs", e.updatedAtMs)
                }
            )
        }
        return arr.toString()
    }

    private fun parseDocumentNotes(raw: String?): List<DocumentNoteEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("materialId")
                if (id.isBlank()) return@mapNotNull null
                DocumentNoteEntry(
                    materialId = id,
                    materialTitle = obj.optString("materialTitle"),
                    pageLabel = obj.optString("pageLabel"),
                    noteText = obj.optString("noteText"),
                    updatedAtMs = obj.optLong("updatedAtMs", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeDocumentNotes(list: List<DocumentNoteEntry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("materialId", e.materialId)
                    put("materialTitle", e.materialTitle)
                    put("pageLabel", e.pageLabel)
                    put("noteText", e.noteText)
                    put("updatedAtMs", e.updatedAtMs)
                }
            )
        }
        return arr.toString()
    }

    private fun parseInsights(raw: String?): StudyInsights {
        if (raw.isNullOrBlank()) return StudyInsights()
        return runCatching {
            val obj = JSONObject(raw)
            StudyInsights(
                currentStreakDays = obj.optInt("currentStreakDays", 0),
                lastStudyDateIso = obj.optString("lastStudyDateIso", ""),
                totalDocsRead = obj.optInt("totalDocsRead", 0),
                focusSessionsCompleted = obj.optInt("focusSessionsCompleted", 0),
                totalFocusMinutes = obj.optInt("totalFocusMinutes", 0),
            )
        }.getOrDefault(StudyInsights())
    }

    private fun serializeInsights(insights: StudyInsights): String =
        JSONObject().apply {
            put("currentStreakDays", insights.currentStreakDays)
            put("lastStudyDateIso", insights.lastStudyDateIso)
            put("totalDocsRead", insights.totalDocsRead)
            put("focusSessionsCompleted", insights.focusSessionsCompleted)
            put("totalFocusMinutes", insights.totalFocusMinutes)
        }.toString()
}
