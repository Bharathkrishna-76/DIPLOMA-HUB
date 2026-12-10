package com.diplomastudyhub.admin

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.util.FormatUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DistributionCount(
    val key: String,
    val label: String,
    val count: Int,
)

data class AdminAnalyticsSnapshot(
    val totalStudents: Int = 0,
    val activeStudents: Int = 0,
    val disabledStudents: Int = 0,
    val onboardedStudents: Int = 0,
    val activeTodayStudents: Int = 0,
    val activeLast7DaysStudents: Int = 0,
    val totalActiveMinutes: Long = 0L,
    val totalReadingMinutes: Long = 0L,
    val totalDocumentsRead: Long = 0L,
    val avgReadingMinutesPerStudent: Double = 0.0,
    val totalMaterialViews: Long = 0L,
    val totalMaterials: Int = 0,
    val publishedMaterials: Int = 0,
    val pendingMaterials: Int = 0,
    val rejectedMaterials: Int = 0,
    val totalStaff: Int = 0,
    val anyBranchStaffCount: Int = 0,
    val branchRestrictedStaffCount: Int = 0,
    val studentsByBranch: List<DistributionCount> = emptyList(),
    val studentsBySemester: List<DistributionCount> = emptyList(),
    val materialsByFormat: List<DistributionCount> = emptyList(),
    val topReadMaterials: List<StudyMaterial> = emptyList(),
    val students: List<UserProfile> = emptyList(),
)

/**
 * Pure RFC-4180 CSV report builder and zero-permission Android Downloads / SAF exporter
 * strictly for Super Admin analytics & student detail reports.
 * Study material documents are never exported by this utility.
 */
object AdminReportExporter {
    private const val UTF8_BOM = "\uFEFF"

    fun escapeCsv(raw: String?): String {
        val value = raw.orEmpty()
        val trimmed = value.trimStart()
        val safe = if (trimmed.startsWith("=") || trimmed.startsWith("@")) {
            "'$value"
        } else {
            value
        }
        val needsQuotes = safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r')
        return if (needsQuotes) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    fun formatDurationMinutes(totalMinutes: Long): String {
        val safe = totalMinutes.coerceAtLeast(0L)
        if (safe == 0L) return "0m"
        val hours = safe / 60L
        val mins = safe % 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m"
            hours > 0L -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun buildTimestampedFileName(prefix: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return "${safePrefix}_${stamp}.csv"
    }

    fun buildStudentsCsv(
        students: List<UserProfile>,
        branches: List<BranchEntity>,
        colleges: List<CollegeEntity>,
    ): String {
        val branchMap = branches.associateBy { it.id }
        val collegeMap = colleges.associateBy { it.id }
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine(
            listOf(
                "UID",
                "Full Name",
                "Email",
                "Mobile",
                "Institution",
                "Branch",
                "Course",
                "Semester",
                "Status",
                "Profile Completed",
                "Enrolled Date",
                "Last Active",
                "Active Time (min)",
                "Reading Time (min)",
                "Documents Read",
                "Last Read Material",
            ).joinToString(",") { escapeCsv(it) }
        )
        students.forEach { student ->
            val branchLabel = branchMap[student.branchId]?.let { "${it.shortCode} - ${it.name}" }
                ?: student.branchId.ifBlank { "Unassigned" }
            val collegeLabel = student.collegeName.ifBlank {
                collegeMap[student.collegeId]?.name.orEmpty()
            }.ifBlank { "Not Specified" }
            val lastActiveLabel = student.lastActiveAt?.let { FormatUtils.formatDateTime(it) }
                ?: student.updatedAt?.let { FormatUtils.formatDateTime(it) }
                ?: "Never"
            sb.appendLine(
                listOf(
                    student.uid,
                    student.displayName,
                    student.email,
                    student.mobileNumber,
                    collegeLabel,
                    branchLabel,
                    student.courseName.ifBlank { branchMap[student.branchId]?.shortCode.orEmpty() },
                    "Sem ${student.semester}",
                    if (student.active) "Active" else "Disabled",
                    if (student.onboardingCompleted) "Yes" else "No",
                    FormatUtils.formatDate(student.createdAt),
                    lastActiveLabel,
                    student.totalActiveMinutes.toString(),
                    student.totalReadingMinutes.toString(),
                    student.documentsReadCount.toString(),
                    student.lastReadTitle,
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    fun buildAnalyticsSummaryCsv(snapshot: AdminAnalyticsSnapshot): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine("Section,Metric,Value")
        fun row(section: String, metric: String, value: Any) {
            sb.appendLine("${escapeCsv(section)},${escapeCsv(metric)},${escapeCsv(value.toString())}")
        }
        row("Enrollment", "Total Enrolled Students", snapshot.totalStudents)
        row("Enrollment", "Active Accounts", snapshot.activeStudents)
        row("Enrollment", "Disabled Accounts", snapshot.disabledStudents)
        row("Enrollment", "Completed Profiles", snapshot.onboardedStudents)
        row("Engagement", "Active Today (24h)", snapshot.activeTodayStudents)
        row("Engagement", "Active Last 7 Days", snapshot.activeLast7DaysStudents)
        row("Engagement", "Total Active Minutes", snapshot.totalActiveMinutes)
        row("Engagement", "Total Reading Minutes", snapshot.totalReadingMinutes)
        row("Engagement", "Total Documents Read", snapshot.totalDocumentsRead)
        row("Engagement", "Avg Reading Minutes per Student", String.format(Locale.US, "%.1f", snapshot.avgReadingMinutesPerStudent))
        row("Materials", "Total Documents", snapshot.totalMaterials)
        row("Materials", "Published", snapshot.publishedMaterials)
        row("Materials", "Pending Review", snapshot.pendingMaterials)
        row("Materials", "Rejected", snapshot.rejectedMaterials)
        row("Materials", "Total Stream Views", snapshot.totalMaterialViews)
        row("Staff Governance", "Total Staff", snapshot.totalStaff)
        row("Staff Governance", "Any-Branch Upload Enabled", snapshot.anyBranchStaffCount)
        row("Staff Governance", "Assigned-Branch Restricted", snapshot.branchRestrictedStaffCount)

        snapshot.studentsByBranch.forEach { item ->
            row("Students by Branch", item.label, item.count)
        }
        snapshot.studentsBySemester.forEach { item ->
            row("Students by Semester", item.label, item.count)
        }
        snapshot.materialsByFormat.forEach { item ->
            row("Materials by Format", item.label, item.count)
        }
        snapshot.topReadMaterials.forEach { mat ->
            row("Top Read Materials", "${mat.title} (${mat.branchName} Sem ${mat.semester})", "${mat.viewCount} views")
        }
        return sb.toString()
    }

    fun buildMaterialsCsv(materials: List<StudyMaterial>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine(
            listOf(
                "Material ID",
                "Title",
                "Category",
                "Format",
                "Branch",
                "Semester",
                "Subject",
                "Publisher",
                "Status",
                "Views",
                "File Size",
                "Drive Folder Path",
                "Uploaded Date",
            ).joinToString(",") { escapeCsv(it) }
        )
        materials.forEach { mat ->
            sb.appendLine(
                listOf(
                    mat.id,
                    mat.title,
                    mat.categoryDisplayLabel,
                    mat.documentFormat.badge,
                    mat.branchName,
                    "Sem ${mat.semester}",
                    mat.subjectName,
                    mat.publisherName,
                    mat.parsedStatus.displayLabel,
                    mat.viewCount.toString(),
                    FormatUtils.formatFileSize(mat.fileSizeBytes),
                    mat.driveFolderPath,
                    FormatUtils.formatDate(mat.uploadedAt),
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    /**
     * Saves a CSV report directly into the user's Downloads/DiplomaStudyHub folder
     * using MediaStore on Android 10+ (zero runtime storage permissions).
     */
    fun saveCsvToDownloads(
        context: Context,
        fileName: String,
        csvContent: String,
    ): Result<String> = runCatching {
        val safeName = if (fileName.endsWith(".csv", ignoreCase = true)) fileName else "$fileName.csv"
        val bytes = csvContent.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/DiplomaStudyHub")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create report file in Downloads.")
            resolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Unable to write CSV bytes to Downloads.")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/DiplomaStudyHub/$safeName"
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                "DiplomaStudyHub",
            ).apply { mkdirs() }
            val outFile = File(dir, safeName)
            outFile.writeBytes(bytes)
            outFile.absolutePath
        }
    }

    fun writeCsvToUri(
        context: Context,
        uri: Uri,
        csvContent: String,
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csvContent.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Unable to write to the selected file location.")
    }
}
