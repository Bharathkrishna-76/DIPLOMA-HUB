package com.diplomastudyhub.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.diplomastudyhub.core.model.DocumentFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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

enum class HighlightColor(val label: String, val argbHex: Long, val dotArgbHex: Long) {
    YELLOW("Yellow", 0x6BFFEB3B, 0xFFFACC15),
    GREEN("Green", 0x624ADE80, 0xFF22C55E),
    PINK("Pink", 0x62FB7185, 0xFFF43F5E),
    BLUE("Blue", 0x6238BDF8, 0xFF0EA5E9);

    companion object {
        fun fromRaw(raw: String?): HighlightColor =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: YELLOW
    }
}

data class DocumentHighlightEntry(
    val id: String,
    val materialId: String,
    val pageIndex: Int = 0,
    val leftFraction: Float = 0.08f,
    val topFraction: Float = 0.1f,
    val rightFraction: Float = 0.92f,
    val bottomFraction: Float = 0.16f,
    val colorName: String = HighlightColor.YELLOW.name,
    val note: String = "",
    val excerpt: String = "",
    val createdAtMs: Long = 0L,
) {
    val parsedColor: HighlightColor
        get() = HighlightColor.fromRaw(colorName)
}

data class StudyInsights(
    val currentStreakDays: Int = 0,
    val lastStudyDateIso: String = "",
    val totalDocsRead: Int = 0,
    val focusSessionsCompleted: Int = 0,
    val totalFocusMinutes: Int = 0,
)

/**
 * Strictly app-private, per-student-UID study companion store
 * (DataStore + internal filesDir/secure_offline_vault/<uid>/).
 *
 * Security & isolation guarantees:
 * - Every reading progress list, personal note, study streak, and offline vault entry
 *   is strictly partitioned by `userId` (`v2_<uid>` keys), so reading state can NEVER
 *   leak between users or from Staff/Super Admin into a Student account on the same device.
 * - Legacy unscoped v1 keys are intentionally never read so prior Staff/shared reads
 *   cannot bleed into any Student session.
 * - Never writes to Downloads or external storage, and never exposes shareable URIs.
 */
class StudyCompanionStore(private val context: Context) {

    private val readerThemeKey = stringPreferencesKey("reader_theme_mode_v1")

    private fun safeUserScope(userId: String): String =
        userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(96)

    private fun offlineVaultKey(userId: String) =
        stringPreferencesKey("offline_vault_entries_v2_${safeUserScope(userId)}")

    private fun readingProgressKey(userId: String) =
        stringPreferencesKey("reading_progress_v2_${safeUserScope(userId)}")

    private fun documentNotesKey(userId: String) =
        stringPreferencesKey("document_notes_v2_${safeUserScope(userId)}")

    private fun documentHighlightsKey(userId: String) =
        stringPreferencesKey("document_highlights_v2_${safeUserScope(userId)}")

    private fun studyInsightsKey(userId: String) =
        stringPreferencesKey("study_insights_v2_${safeUserScope(userId)}")

    private fun vaultDirForUser(userId: String): File {
        val scope = safeUserScope(userId).ifBlank { "unassigned" }
        return File(File(context.filesDir, "secure_offline_vault"), scope).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun vaultFileFor(userId: String, materialId: String): File {
        val safeId = materialId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "doc" }
        return File(vaultDirForUser(userId), "$safeId.vault")
    }

    val readerThemeFlow: Flow<ReaderThemeMode> = context.studyCompanionDataStore.data.map { prefs ->
        ReaderThemeMode.fromRaw(prefs[readerThemeKey])
    }

    fun offlineEntriesFlow(userId: String): Flow<List<OfflineVaultEntry>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val key = offlineVaultKey(userId)
        return context.studyCompanionDataStore.data.map { prefs ->
            parseOfflineEntries(prefs[key])
                .filter { entry ->
                    val f = vaultFileFor(userId, entry.materialId)
                    f.exists() && f.length() > 0L
                }
                .sortedByDescending { it.savedAtMs }
        }
    }

    fun readingProgressListFlow(userId: String): Flow<List<ReadingProgressEntry>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val key = readingProgressKey(userId)
        return context.studyCompanionDataStore.data.map { prefs ->
            parseReadingProgress(prefs[key]).sortedByDescending { it.updatedAtMs }
        }
    }

    fun documentNotesFlow(userId: String): Flow<List<DocumentNoteEntry>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val key = documentNotesKey(userId)
        return context.studyCompanionDataStore.data.map { prefs ->
            parseDocumentNotes(prefs[key]).sortedByDescending { it.updatedAtMs }
        }
    }

    fun documentHighlightsFlow(userId: String, materialId: String): Flow<List<DocumentHighlightEntry>> {
        if (userId.isBlank() || materialId.isBlank()) return flowOf(emptyList())
        val key = documentHighlightsKey(userId)
        return context.studyCompanionDataStore.data.map { prefs ->
            parseDocumentHighlights(prefs[key])
                .filter { it.materialId == materialId }
                .sortedWith(compareBy<DocumentHighlightEntry> { it.pageIndex }.thenBy { it.topFraction }.thenBy { it.createdAtMs })
        }
    }

    fun studyInsightsFlow(userId: String): Flow<StudyInsights> {
        if (userId.isBlank()) return flowOf(StudyInsights())
        val key = studyInsightsKey(userId)
        return context.studyCompanionDataStore.data.map { prefs ->
            parseInsights(prefs[key])
        }
    }

    suspend fun setReaderTheme(mode: ReaderThemeMode) {
        context.studyCompanionDataStore.edit { prefs ->
            prefs[readerThemeKey] = mode.name
        }
    }

    /**
     * Copies an already-streamed document into app-private, per-user storage
     * (`filesDir/secure_offline_vault/<uid>/`). Invisible to Downloads/other apps.
     */
    suspend fun saveToOfflineLocker(
        userId: String,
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
            require(userId.isNotBlank()) { "Student session required." }
            require(sourceFile.exists() && sourceFile.length() > 0L) {
                "Document is not loaded yet."
            }
            val userVaultDir = vaultDirForUser(userId)
            val dest = vaultFileFor(userId, materialId)
            val tmp = File(userVaultDir, "${dest.name}.tmp")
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
            val key = offlineVaultKey(userId)
            context.studyCompanionDataStore.edit { prefs ->
                val current = parseOfflineEntries(prefs[key])
                    .filterNot { it.materialId == materialId }
                    .toMutableList()
                current.add(0, entry)
                prefs[key] = serializeOfflineEntries(current.take(60))
            }
            entry
        }
    }

    fun getOfflineFile(userId: String, materialId: String): File? {
        if (userId.isBlank() || materialId.isBlank()) return null
        val f = vaultFileFor(userId, materialId)
        return if (f.exists() && f.length() > 0L) f else null
    }

    suspend fun removeFromOfflineLocker(userId: String, materialId: String) = withContext(Dispatchers.IO) {
        if (userId.isBlank() || materialId.isBlank()) return@withContext
        runCatching { vaultFileFor(userId, materialId).delete() }
        val key = offlineVaultKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val updated = parseOfflineEntries(prefs[key])
                .filterNot { it.materialId == materialId }
            prefs[key] = serializeOfflineEntries(updated)
        }
    }

    suspend fun saveReadingProgress(
        userId: String,
        materialId: String,
        title: String,
        fileName: String,
        mimeType: String,
        currentPage: Int,
        totalPages: Int,
        updatedAtMs: Long = System.currentTimeMillis(),
    ) {
        if (userId.isBlank() || materialId.isBlank()) return
        val safeTotal = totalPages.coerceAtLeast(1)
        val safePage = currentPage.coerceIn(0, safeTotal - 1)
        val key = readingProgressKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val current = parseReadingProgress(prefs[key])
                .filterNot { it.materialId == materialId }
                .toMutableList()
            current.add(
                0,
                ReadingProgressEntry(
                    materialId = materialId,
                    title = title.ifBlank { "Document" },
                    fileName = fileName,
                    mimeType = mimeType,
                    currentPage = safePage,
                    totalPages = safeTotal,
                    updatedAtMs = updatedAtMs,
                )
            )
            prefs[key] = serializeReadingProgress(current.take(25))
        }
    }

    /**
     * Merges synced Firestore reading progress entries into the student's local cache,
     * keeping whichever copy has the newer timestamp per materialId.
     */
    suspend fun mergeSyncedReadingProgress(
        userId: String,
        syncedEntries: List<ReadingProgressEntry>,
    ) {
        if (userId.isBlank() || syncedEntries.isEmpty()) return
        val key = readingProgressKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val merged = LinkedHashMap<String, ReadingProgressEntry>()
            parseReadingProgress(prefs[key]).forEach { local ->
                merged[local.materialId] = local
            }
            syncedEntries.forEach { remote ->
                val existing = merged[remote.materialId]
                if (existing == null || remote.updatedAtMs >= existing.updatedAtMs) {
                    merged[remote.materialId] = remote
                }
            }
            val ordered = merged.values.sortedByDescending { it.updatedAtMs }.take(25)
            prefs[key] = serializeReadingProgress(ordered)
        }
    }

    suspend fun saveDocumentNote(
        userId: String,
        materialId: String,
        materialTitle: String,
        pageLabel: String,
        noteText: String,
    ) {
        if (userId.isBlank() || materialId.isBlank()) return
        val clean = noteText.trim()
        val key = documentNotesKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val current = parseDocumentNotes(prefs[key])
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
            prefs[key] = serializeDocumentNotes(current.take(100))
        }
    }

    suspend fun deleteDocumentNote(userId: String, materialId: String) {
        if (userId.isBlank() || materialId.isBlank()) return
        val key = documentNotesKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val updated = parseDocumentNotes(prefs[key])
                .filterNot { it.materialId == materialId }
            prefs[key] = serializeDocumentNotes(updated)
        }
    }

    suspend fun addDocumentHighlight(
        userId: String,
        entry: DocumentHighlightEntry,
    ) {
        if (userId.isBlank() || entry.materialId.isBlank()) return
        val sanitized = entry.copy(
            id = entry.id.ifBlank { "hl_${System.currentTimeMillis()}_${(100..999).random()}" },
            pageIndex = entry.pageIndex.coerceAtLeast(0),
            leftFraction = entry.leftFraction.coerceIn(0f, 1f),
            topFraction = entry.topFraction.coerceIn(0f, 1f),
            rightFraction = entry.rightFraction.coerceIn(0f, 1f),
            bottomFraction = entry.bottomFraction.coerceIn(0f, 1f),
            colorName = HighlightColor.fromRaw(entry.colorName).name,
            note = entry.note.trim().take(1000),
            excerpt = entry.excerpt.trim().take(500),
            createdAtMs = if (entry.createdAtMs > 0L) entry.createdAtMs else System.currentTimeMillis(),
        )
        val key = documentHighlightsKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val current = parseDocumentHighlights(prefs[key])
                .filterNot { it.id == sanitized.id }
                .toMutableList()
            current.add(0, sanitized)
            prefs[key] = serializeDocumentHighlights(current.take(400))
        }
    }

    suspend fun updateDocumentHighlightNote(
        userId: String,
        highlightId: String,
        note: String,
        colorName: String? = null,
    ) {
        if (userId.isBlank() || highlightId.isBlank()) return
        val key = documentHighlightsKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val updated = parseDocumentHighlights(prefs[key]).map { item ->
                if (item.id == highlightId) {
                    item.copy(
                        note = note.trim().take(1000),
                        colorName = colorName?.let { HighlightColor.fromRaw(it).name } ?: item.colorName,
                    )
                } else {
                    item
                }
            }
            prefs[key] = serializeDocumentHighlights(updated)
        }
    }

    suspend fun deleteDocumentHighlight(userId: String, highlightId: String) {
        if (userId.isBlank() || highlightId.isBlank()) return
        val key = documentHighlightsKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val updated = parseDocumentHighlights(prefs[key]).filterNot { it.id == highlightId }
            prefs[key] = serializeDocumentHighlights(updated)
        }
    }

    suspend fun clearMaterialHighlights(userId: String, materialId: String) {
        if (userId.isBlank() || materialId.isBlank()) return
        val key = documentHighlightsKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val updated = parseDocumentHighlights(prefs[key]).filterNot { it.materialId == materialId }
            prefs[key] = serializeDocumentHighlights(updated)
        }
    }

    suspend fun recordDocumentOpened(userId: String) {
        if (userId.isBlank()) return
        val today = todayIso()
        val yesterday = yesterdayIso()
        val key = studyInsightsKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val cur = parseInsights(prefs[key])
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
            prefs[key] = serializeInsights(updated)
        }
    }

    suspend fun recordFocusSession(userId: String, minutes: Int) {
        if (userId.isBlank()) return
        val safeMinutes = minutes.coerceIn(1, 180)
        val today = todayIso()
        val yesterday = yesterdayIso()
        val key = studyInsightsKey(userId)
        context.studyCompanionDataStore.edit { prefs ->
            val cur = parseInsights(prefs[key])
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
            prefs[key] = serializeInsights(updated)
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

    private fun parseDocumentHighlights(raw: String?): List<DocumentHighlightEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id")
                val materialId = obj.optString("materialId")
                if (id.isBlank() || materialId.isBlank()) return@mapNotNull null
                DocumentHighlightEntry(
                    id = id,
                    materialId = materialId,
                    pageIndex = obj.optInt("pageIndex", 0).coerceAtLeast(0),
                    leftFraction = obj.optDouble("leftFraction", 0.08).toFloat().coerceIn(0f, 1f),
                    topFraction = obj.optDouble("topFraction", 0.1).toFloat().coerceIn(0f, 1f),
                    rightFraction = obj.optDouble("rightFraction", 0.92).toFloat().coerceIn(0f, 1f),
                    bottomFraction = obj.optDouble("bottomFraction", 0.16).toFloat().coerceIn(0f, 1f),
                    colorName = HighlightColor.fromRaw(obj.optString("colorName")).name,
                    note = obj.optString("note"),
                    excerpt = obj.optString("excerpt"),
                    createdAtMs = obj.optLong("createdAtMs", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeDocumentHighlights(list: List<DocumentHighlightEntry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("materialId", e.materialId)
                    put("pageIndex", e.pageIndex)
                    put("leftFraction", e.leftFraction.toDouble())
                    put("topFraction", e.topFraction.toDouble())
                    put("rightFraction", e.rightFraction.toDouble())
                    put("bottomFraction", e.bottomFraction.toDouble())
                    put("colorName", e.colorName)
                    put("note", e.note)
                    put("excerpt", e.excerpt)
                    put("createdAtMs", e.createdAtMs)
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
