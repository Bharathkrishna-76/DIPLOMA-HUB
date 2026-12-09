package com.diplomastudyhub.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.diplomastudyhub.core.model.BookmarkEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.google.firebase.Timestamp
import java.util.Date

@Entity(tableName = "cached_materials")
data class CachedMaterialEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String,
    val stateId: String,
    val boardId: String,
    val collegeId: String,
    val branchId: String,
    val branchName: String,
    val semester: Int,
    val subjectId: String,
    val subjectName: String,
    val subjectCode: String,
    val visibilityScope: String,
    val driveFileId: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val mimeType: String,
    val uploadedBy: String,
    val publisherName: String,
    val uploadedAtMillis: Long,
    val status: String,
    val viewCount: Long,
) {
    fun toDomain(): StudyMaterial = StudyMaterial(
        id = id,
        title = title,
        description = description,
        category = category,
        stateId = stateId,
        boardId = boardId,
        collegeId = collegeId,
        branchId = branchId,
        branchName = branchName,
        semester = semester,
        subjectId = subjectId,
        subjectName = subjectName,
        subjectCode = subjectCode,
        visibilityScope = visibilityScope,
        driveFileId = driveFileId,
        fileName = fileName,
        fileSizeBytes = fileSizeBytes,
        mimeType = mimeType,
        uploadedBy = uploadedBy,
        publisherName = publisherName,
        uploadedAt = if (uploadedAtMillis > 0L) Timestamp(Date(uploadedAtMillis)) else null,
        status = status,
        viewCount = viewCount,
    )

    companion object {
        fun fromDomain(m: StudyMaterial): CachedMaterialEntity = CachedMaterialEntity(
            id = m.id,
            title = m.title,
            description = m.description,
            category = m.category,
            stateId = m.stateId,
            boardId = m.boardId,
            collegeId = m.collegeId,
            branchId = m.branchId,
            branchName = m.branchName,
            semester = m.semester,
            subjectId = m.subjectId,
            subjectName = m.subjectName,
            subjectCode = m.subjectCode,
            visibilityScope = m.visibilityScope,
            driveFileId = m.driveFileId,
            fileName = m.fileName,
            fileSizeBytes = m.fileSizeBytes,
            mimeType = m.mimeType,
            uploadedBy = m.uploadedBy,
            publisherName = m.publisherName,
            uploadedAtMillis = m.uploadedAt?.toDate()?.time ?: 0L,
            status = m.status,
            viewCount = m.viewCount,
        )
    }
}

@Entity(tableName = "cached_bookmarks")
data class CachedBookmarkEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val materialId: String,
    val materialTitle: String,
    val subjectName: String,
    val branchName: String,
    val semester: Int,
    val category: String,
    val createdAtMillis: Long,
) {
    fun toDomain(): BookmarkEntity = BookmarkEntity(
        id = id,
        userId = userId,
        materialId = materialId,
        materialTitle = materialTitle,
        subjectName = subjectName,
        branchName = branchName,
        semester = semester,
        category = category,
        createdAt = if (createdAtMillis > 0L) Timestamp(Date(createdAtMillis)) else null,
    )

    companion object {
        fun fromDomain(b: BookmarkEntity): CachedBookmarkEntity = CachedBookmarkEntity(
            id = b.id,
            userId = b.userId,
            materialId = b.materialId,
            materialTitle = b.materialTitle,
            subjectName = b.subjectName,
            branchName = b.branchName,
            semester = b.semester,
            category = b.category,
            createdAtMillis = b.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        )
    }
}
