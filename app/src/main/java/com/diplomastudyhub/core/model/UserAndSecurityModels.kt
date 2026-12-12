package com.diplomastudyhub.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val displayLabel: String) {
    STUDENT("Student"),
    STAFF("Staff"),
    SUPER_ADMIN("Super Admin");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class MaterialCategory(val displayLabel: String, val shortLabel: String) {
    NOTES("Study Notes", "Notes"),
    PREVIOUS_PAPER("Previous Question Papers", "PYQ"),
    IMPORTANT_QUESTIONS("Important Questions", "IMP Qs"),
    MODEL_PAPER("Model Question Papers", "Model Paper"),
    LAB_MANUAL("Lab Manuals", "Lab Manual"),
    ASSIGNMENT("Assignments", "Assignment"),
    OTHER("Other Resources", "Other");

    companion object {
        fun fromRaw(raw: String?): MaterialCategory =
            entries.firstOrNull { it.name == raw } ?: NOTES
    }
}

enum class MaterialStatus(val displayLabel: String) {
    PENDING("Pending Review"),
    PUBLISHED("Published"),
    REJECTED("Rejected"),
    ARCHIVED("Archived");

    companion object {
        fun fromRaw(raw: String?): MaterialStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class VisibilityScope(val displayLabel: String) {
    NATIONAL("All India (National)"),
    STATE("State / UT Specific"),
    BOARD("Education Board Specific"),
    COLLEGE("College Specific");

    companion object {
        fun fromRaw(raw: String?): VisibilityScope =
            entries.firstOrNull { it.name == raw } ?: BOARD
    }
}

enum class StateType(val displayLabel: String) {
    STATE("State"),
    UNION_TERRITORY("Union Territory");

    companion object {
        fun fromRaw(raw: String?): StateType =
            entries.firstOrNull { it.name == raw } ?: STATE
    }
}

enum class NotificationType(val displayLabel: String) {
    NEW_MATERIAL("New Material"),
    ANNOUNCEMENT("Announcement"),
    APPROVAL_UPDATE("Approval Update");

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: ANNOUNCEMENT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = UserRole.STUDENT.name,
    val active: Boolean = true,
    val stateId: String = "",
    val boardId: String = "",
    val collegeId: String = "",
    val collegeName: String = "",
    val branchId: String = "",
    val allowedBranchIds: List<String> = emptyList(),
    val canAccessAllBranches: Boolean = true,
    val courseName: String = "",
    val mobileNumber: String = "",
    val semester: Int = 1,
    val onboardingCompleted: Boolean = false,
    val fcmToken: String? = null,
    val totalActiveMinutes: Long = 0L,
    val totalReadingMinutes: Long = 0L,
    val documentsReadCount: Long = 0L,
    val lastReadTitle: String = "",
    val lastActiveAt: Timestamp? = null,
    val lastReadAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class StaffAssignment(
    @DocumentId val id: String = "",
    val staffUid: String = "",
    val staffName: String = "",
    val staffEmail: String = "",
    val stateIds: List<String> = emptyList(),
    val boardIds: List<String> = emptyList(),
    val collegeIds: List<String> = emptyList(),
    val branchIds: List<String> = emptyList(),
    val canUploadAnyBranch: Boolean = false,
    val canPublishDirectly: Boolean = false,
    val canEditOwnPending: Boolean = true,
    val canReplaceOwn: Boolean = true,
    val active: Boolean = true,
    val assignedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class StaffInviteStatus(val displayLabel: String) {
    APPROVED("Verified & Pending Sign-In"),
    CLAIMED("Active Staff"),
    REVOKED("Revoked");

    companion object {
        fun fromRaw(raw: String?): StaffInviteStatus =
            entries.firstOrNull { it.name == raw } ?: APPROVED
    }
}

@Keep
@IgnoreExtraProperties
data class StaffInvite(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val branchIds: List<String> = emptyList(),
    val canUploadAnyBranch: Boolean = false,
    val canPublishDirectly: Boolean = false,
    val gmailVerified: Boolean = true,
    val status: String = StaffInviteStatus.APPROVED.name,
    val invitedBy: String = "",
    val claimedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: StaffInviteStatus get() = StaffInviteStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class StudentInvite(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val branchIds: List<String> = emptyList(),
    val canAccessAllBranches: Boolean = false,
    val gmailVerified: Boolean = true,
    val status: String = StaffInviteStatus.APPROVED.name,
    val invitedBy: String = "",
    val invitedByRole: String = UserRole.SUPER_ADMIN.name,
    val invitedByEmail: String = "",
    val claimedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: StaffInviteStatus get() = StaffInviteStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRole: String = UserRole.SUPER_ADMIN.name,
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "global",
    val maintenanceMode: Boolean = false,
    val shareInviteEnabled: Boolean = true,
    val webDownloadEnabled: Boolean = true,
    val allowNewUserSignup: Boolean = true,
    val minAppVersionCode: Int = 1,
    val maxUploadSizeMb: Int = 25,
    val backendBaseUrl: String = "",
    val announcementsEnabled: Boolean = true,
    val adminDriveEmail: String = DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
    val driveConnected: Boolean = true,
    val driveRootFolderName: String = DocumentFormat.APP_DRIVE_ROOT_FOLDER,
    val githubRepo: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
