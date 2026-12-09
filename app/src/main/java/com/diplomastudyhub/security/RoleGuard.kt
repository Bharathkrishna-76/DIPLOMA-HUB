package com.diplomastudyhub.security

import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.StaffAssignment
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.model.VisibilityScope

/**
 * Defense-in-depth client-side RBAC & upload validation helpers.
 * Server-side Firestore Security Rules and Cloud Run backend authorization
 * independently enforce all access controls and remain the authoritative gate.
 */
object RoleGuard {
    const val BOOTSTRAPPED_ADMIN_EMAIL = "echo.cloud76@gmail.com"

    fun canAccessStaffDashboard(user: UserProfile?): Boolean =
        user != null && user.active && (user.parsedRole == UserRole.STAFF || user.parsedRole == UserRole.SUPER_ADMIN)

    fun canAccessAdminDashboard(user: UserProfile?): Boolean =
        user != null && user.active && user.parsedRole == UserRole.SUPER_ADMIN

    fun canReadMaterial(user: UserProfile?, material: StudyMaterial): Boolean {
        if (user == null || !user.active) return false
        return when (user.parsedRole) {
            UserRole.SUPER_ADMIN -> true
            UserRole.STAFF -> material.parsedStatus == MaterialStatus.PUBLISHED || material.uploadedBy == user.uid
            UserRole.STUDENT -> {
                if (material.parsedStatus != MaterialStatus.PUBLISHED) return false
                when (material.parsedVisibility) {
                    VisibilityScope.NATIONAL -> true
                    VisibilityScope.STATE -> material.stateId.isBlank() || user.stateId.isBlank() || material.stateId == user.stateId
                    VisibilityScope.BOARD -> material.boardId.isBlank() || user.boardId.isBlank() || material.boardId == user.boardId
                    VisibilityScope.COLLEGE -> material.collegeId.isBlank() || user.collegeId.isBlank() || material.collegeId == user.collegeId
                }
            }
        }
    }

    fun canStaffUploadToBranch(assignment: StaffAssignment?, branchId: String): Boolean {
        if (assignment == null || !assignment.active) return false
        return assignment.branchIds.isEmpty() || branchId in assignment.branchIds
    }

    fun canStaffEditSubmission(user: UserProfile?, material: StudyMaterial): Boolean {
        if (user == null || !user.active) return false
        if (user.parsedRole == UserRole.SUPER_ADMIN) return true
        if (user.parsedRole != UserRole.STAFF) return false
        return material.uploadedBy == user.uid &&
            (material.parsedStatus == MaterialStatus.PENDING || material.parsedStatus == MaterialStatus.REJECTED)
    }
}

data class UploadValidationResult(
    val valid: Boolean,
    val errorMessage: String? = null,
)

object FileUploadValidator {
    private val PDF_MAGIC = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D) // %PDF-

    fun validateMetadataAndFile(
        title: String,
        description: String,
        branchId: String,
        subjectId: String,
        semester: Int,
        visibilityScope: VisibilityScope,
        stateId: String,
        boardId: String,
        collegeId: String,
        fileName: String,
        mimeType: String?,
        fileSizeBytes: Long,
        headerBytes: ByteArray?,
        maxSizeMb: Int = 25,
    ): UploadValidationResult {
        val trimmedTitle = title.trim()
        if (trimmedTitle.length < 3 || trimmedTitle.length > 200) {
            return UploadValidationResult(false, "Title must be between 3 and 200 characters.")
        }
        if (description.trim().length > 2000) {
            return UploadValidationResult(false, "Description must not exceed 2,000 characters.")
        }
        if (branchId.isBlank()) {
            return UploadValidationResult(false, "Select an engineering branch.")
        }
        if (subjectId.isBlank()) {
            return UploadValidationResult(false, "Select a subject.")
        }
        if (semester !in 1..8) {
            return UploadValidationResult(false, "Semester must be between 1 and 8.")
        }
        when (visibilityScope) {
            VisibilityScope.STATE -> if (stateId.isBlank()) return UploadValidationResult(false, "Select a State/UT for state-level visibility.")
            VisibilityScope.BOARD -> if (stateId.isBlank() || boardId.isBlank()) return UploadValidationResult(false, "Select State and Education Board.")
            VisibilityScope.COLLEGE -> if (stateId.isBlank() || boardId.isBlank() || collegeId.isBlank()) return UploadValidationResult(false, "Select State, Board, and College.")
            VisibilityScope.NATIONAL -> Unit
        }
        if (fileName.isBlank() || !fileName.lowercase().endsWith(".pdf")) {
            return UploadValidationResult(false, "Only PDF (.pdf) documents are allowed.")
        }
        if (mimeType != null && mimeType != "application/pdf") {
            return UploadValidationResult(false, "Invalid file MIME type. Expected application/pdf.")
        }
        val maxBytes = maxSizeMb.toLong() * 1024L * 1024L
        if (fileSizeBytes <= 0L) {
            return UploadValidationResult(false, "Selected PDF file appears to be empty.")
        }
        if (fileSizeBytes > maxBytes) {
            return UploadValidationResult(false, "PDF exceeds maximum allowed size of ${maxSizeMb} MB.")
        }
        if (headerBytes != null) {
            val isPdfHeader = headerBytes.size >= PDF_MAGIC.size &&
                PDF_MAGIC.indices.all { i -> headerBytes[i] == PDF_MAGIC[i] }
            if (!isPdfHeader) {
                return UploadValidationResult(false, "File content is not a valid PDF document.")
            }
        }
        return UploadValidationResult(true)
    }
}
