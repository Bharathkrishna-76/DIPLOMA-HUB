package com.diplomastudyhub.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class StateEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val type: String = StateType.STATE.name,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: StateType get() = StateType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class BoardEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val shortCode: String = "",
    val stateId: String = "",
    val websiteUrl: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CollegeEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val stateId: String = "",
    val boardId: String = "",
    val city: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BranchEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val shortCode: String = "",
    val description: String = "",
    val totalSemesters: Int = 6,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SemesterEntity(
    @DocumentId val id: String = "",
    val number: Int = 1,
    val label: String = "Semester 1",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SubjectEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val branchId: String = "",
    val semester: Int = 1,
    val boardId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CategoryEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val description: String = "",
    val createdBy: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyMaterial(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = MaterialCategory.NOTES.name,
    val stateId: String = "",
    val boardId: String = "",
    val collegeId: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val semester: Int = 1,
    val subjectId: String = "",
    val subjectName: String = "",
    val subjectCode: String = "",
    val visibilityScope: String = VisibilityScope.BOARD.name,
    val driveFileId: String = "",
    val driveOwnerEmail: String = "",
    val driveFolderPath: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "application/pdf",
    val uploadedBy: String = "",
    val publisherName: String = "",
    @ServerTimestamp val uploadedAt: Timestamp? = null,
    val status: String = MaterialStatus.PENDING.name,
    val rejectionReason: String = "",
    val approvedBy: String = "",
    val approvedAt: Timestamp? = null,
    val viewCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedCategory: MaterialCategory get() = MaterialCategory.fromRaw(category)
    val categoryDisplayLabel: String
        get() = MaterialCategory.entries.firstOrNull { it.name == category }?.shortLabel
            ?: category.replace('_', ' ').trim().ifBlank { MaterialCategory.NOTES.shortLabel }
    val parsedStatus: MaterialStatus get() = MaterialStatus.fromRaw(status)
    val parsedVisibility: VisibilityScope get() = VisibilityScope.fromRaw(visibilityScope)
    val documentFormat: DocumentFormat get() = DocumentFormat.detectOrDefault(fileName, mimeType)
}

@Keep
@IgnoreExtraProperties
data class BookmarkEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val materialId: String = "",
    val materialTitle: String = "",
    val subjectName: String = "",
    val branchName: String = "",
    val semester: Int = 1,
    val category: String = MaterialCategory.NOTES.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val parsedCategory: MaterialCategory get() = MaterialCategory.fromRaw(category)
    val categoryDisplayLabel: String
        get() = MaterialCategory.entries.firstOrNull { it.name == category }?.shortLabel
            ?: category.replace('_', ' ').trim().ifBlank { MaterialCategory.NOTES.shortLabel }
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = NotificationType.ANNOUNCEMENT.name,
    val targetRole: String = "ALL",
    val targetBranchId: String = "",
    val targetSemester: Int = 0,
    val materialId: String = "",
    val createdBy: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val parsedType: NotificationType get() = NotificationType.fromRaw(type)
}
