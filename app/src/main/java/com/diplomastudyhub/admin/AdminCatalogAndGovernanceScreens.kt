package com.diplomastudyhub.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.authentication.CatalogDropdownSelector
import com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate
import com.diplomastudyhub.core.model.AppConfig
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.AuditLogEntry
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CategoryEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StaffAssignment
import com.diplomastudyhub.core.model.StaffInvite
import com.diplomastudyhub.core.model.StaffInviteStatus
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.theme.AccentPalette
import com.diplomastudyhub.core.theme.AmberScale
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.core.ui.PaletteSwatchChip
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ScopePill
import com.diplomastudyhub.core.util.FormatUtils
import com.diplomastudyhub.data.remote.AdminDriveStatusResponse

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminUsersTab(
    title: String,
    users: List<UserProfile>,
    branches: List<BranchEntity>,
    onToggleActive: (UserProfile) -> Unit,
    onPromoteToStaff: ((UserProfile) -> Unit)?,
    onDemoteToStudent: ((UserProfile) -> Unit)? = null,
    pendingStaffInvites: List<StaffInvite> = emptyList(),
    onRevokeInvite: ((String) -> Unit)? = null,
    showStudentTelemetry: Boolean = false,
    onDownloadStudentsCsv: (() -> Unit)? = null,
    staffAssignments: List<StaffAssignment> = emptyList(),
) {
    val totalCount = users.size + pendingStaffInvites.size
    val assignmentMap = remember(staffAssignments) { staffAssignments.associateBy { it.staffUid } }
    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$title ($totalCount)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (onDownloadStudentsCsv != null) {
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onDownloadStudentsCsv,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_users_export_csv_button"),
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export CSV")
                        }
                    }
                }
            }
            if (users.isEmpty() && pendingStaffInvites.isEmpty()) {
                item { EmptyStateCard(title = "No Accounts", subtitle = "Registered accounts appear here.") }
            } else {
                items(users, key = { it.uid }) { user ->
                    val staffAssign = assignmentMap[user.uid]
                    GlassSurfaceCard(contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    val details = buildList {
                                        if (user.mobileNumber.isNotBlank()) add("Mob: ${user.mobileNumber}")
                                        if (user.collegeName.isNotBlank()) add(user.collegeName)
                                        val course = user.courseName.ifBlank {
                                            branches.firstOrNull { it.id == user.branchId }?.shortCode.orEmpty()
                                        }
                                        if (course.isNotBlank()) add(course)
                                        if (user.semester > 0) add("Sem ${user.semester}")
                                    }.joinToString(" • ")
                                    if (details.isNotBlank()) {
                                        Text(
                                            text = details,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (showStudentTelemetry) {
                                        val engagementLine = buildString {
                                            append("Enrolled: ${FormatUtils.formatDate(user.createdAt)}")
                                            append(" • Active: ${AdminReportExporter.formatDurationMinutes(user.totalActiveMinutes)}")
                                            append(" • Reading: ${AdminReportExporter.formatDurationMinutes(user.totalReadingMinutes)}")
                                            append(" • Docs: ${user.documentsReadCount}")
                                        }
                                        Text(
                                            text = engagementLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (user.lastReadTitle.isNotBlank()) {
                                            Text(
                                                text = "Last Read: ${user.lastReadTitle}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                    } else if (staffAssign != null) {
                                        val branchSummary = if (staffAssign.canUploadAnyBranch) {
                                            "Upload Rule: Any Branch Enabled (Admin Override)"
                                        } else {
                                            val codes = staffAssign.branchIds.mapNotNull { id ->
                                                branches.firstOrNull { it.id == id }?.shortCode
                                            }.joinToString(", ")
                                            if (codes.isNotBlank()) "Upload Rule: Assigned Only ($codes)"
                                            else "Upload Rule: No Branch Assigned"
                                        }
                                        Text(
                                            text = branchSummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (staffAssign.canUploadAnyBranch) EmeraldScale.S600 else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                ScopePill(if (user.active) "ACTIVE" else "DISABLED")
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onToggleActive(user) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(if (user.active) "Disable" else "Reactivate")
                                }
                                if (onPromoteToStaff != null) {
                                    GradientButton(
                                        text = "Promote to Staff",
                                        onClick = { onPromoteToStaff(user) },
                                    )
                                }
                                if (onDemoteToStudent != null) {
                                    OutlinedButton(
                                        onClick = { onDemoteToStudent(user) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Revoke Staff", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                if (pendingStaffInvites.isNotEmpty()) {
                    item {
                        Text(
                            text = "Approved Invites — Waiting First Sign-In (${pendingStaffInvites.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(pendingStaffInvites, key = { "invite_${it.email}" }) { invite ->
                        val branchCodes = invite.branchIds.mapNotNull { id ->
                            branches.firstOrNull { it.id == id }?.shortCode
                        }.joinToString(", ")
                        GlassSurfaceCard(contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(invite.displayName.ifBlank { invite.email }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(invite.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = if (invite.canUploadAnyBranch) {
                                                "Upload Rule: Any Branch Enabled"
                                            } else if (branchCodes.isNotBlank()) {
                                                "Upload Rule: Assigned Only ($branchCodes)"
                                            } else {
                                                "Upload Rule: Assign a branch in Permissions"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    ScopePill(if (invite.canUploadAnyBranch) "ANY BRANCH" else "INVITED")
                                }
                                if (onRevokeInvite != null) {
                                    OutlinedButton(
                                        onClick = { onRevokeInvite(invite.email) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Revoke Invite", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCreateStaffTab(
    branches: List<BranchEntity>,
    staffInvites: List<StaffInvite>,
    verificationState: StaffGmailVerificationState,
    isBusy: Boolean,
    onEmailChanged: () -> Unit,
    onVerifyGmail: (String) -> Unit,
    onGrantStaffAccess: (String, String, List<String>, Boolean) -> Unit,
    onRevokeInvite: (String) -> Unit,
) {
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedBranches by remember { mutableStateOf<Set<String>>(emptySet()) }
    var allowUploadAnyBranch by remember { mutableStateOf(false) }

    val canGrantAccess = verificationState is StaffGmailVerificationState.VerifiedExistingStudent ||
        verificationState is StaffGmailVerificationState.VerifiedNewGmail
    val isVerifying = verificationState is StaffGmailVerificationState.Verifying

    ResponsiveScreenContainer(maxContentWidth = 720.dp) { metrics ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 10.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Grant Staff Access", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            GlassSurfaceCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Staff Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_staff_name_input"),
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            onEmailChanged()
                        },
                        label = { Text("Gmail Address (@gmail.com)") },
                        placeholder = { Text("faculty.name@gmail.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_staff_email_input"),
                    )
                    OutlinedButton(
                        onClick = { onVerifyGmail(email) },
                        enabled = !isBusy && !isVerifying && email.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_verify_gmail_button"),
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Verifying Gmail...")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.MarkEmailRead,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Verify Gmail")
                        }
                    }

                    StaffVerificationStatusBanner(verificationState = verificationState)

                    HorizontalDivider()

                    // Per-Staff Branch Upload Rule Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Allow Upload to Any Branch",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (allowUploadAnyBranch) {
                                    "Enabled: This Staff member can upload documents to ANY active branch."
                                } else {
                                    "Default Rule: Staff can ONLY upload to the registered branch(es) selected below."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = allowUploadAnyBranch,
                            onCheckedChange = { allowUploadAnyBranch = it },
                            modifier = Modifier.testTag("admin_create_staff_any_branch_switch"),
                        )
                    }

                    Text(
                        text = if (allowUploadAnyBranch) {
                            "Registered Branches (Optional when Any Branch is ON)"
                        } else {
                            "Registered / Assigned Branches *"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        branches.forEach { branch ->
                            val checked = branch.id in selectedBranches
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    selectedBranches = if (checked) selectedBranches - branch.id else selectedBranches + branch.id
                                },
                                label = { Text(branch.shortCode) },
                            )
                        }
                    }
                }
            }
            GradientButton(
                text = "Grant Staff Access",
                icon = Icons.Filled.VerifiedUser,
                enabled = !isBusy && canGrantAccess && (allowUploadAnyBranch || selectedBranches.isNotEmpty()),
                isLoading = isBusy,
                loadingText = "Granting...",
                onClick = {
                    onGrantStaffAccess(
                        displayName,
                        email,
                        selectedBranches.toList(),
                        allowUploadAnyBranch,
                    )
                    displayName = ""
                    email = ""
                    selectedBranches = emptySet()
                    allowUploadAnyBranch = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_grant_staff_button"),
            )

            if (staffInvites.isNotEmpty()) {
                Text(
                    text = "Verified Gmail Invites (${staffInvites.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                staffInvites.forEach { invite ->
                    GlassSurfaceCard(contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = invite.displayName.ifBlank { invite.email },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = invite.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                ScopePill(invite.parsedStatus.name)
                            }
                            if (invite.parsedStatus == StaffInviteStatus.APPROVED) {
                                OutlinedButton(
                                    onClick = { onRevokeInvite(invite.email) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Revoke", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffVerificationStatusBanner(
    verificationState: StaffGmailVerificationState,
) {
    when (verificationState) {
        StaffGmailVerificationState.Idle,
        StaffGmailVerificationState.Verifying -> Unit

        is StaffGmailVerificationState.VerifiedExistingStudent -> {
            Surface(
                color = EmeraldScale.S500.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_gmail_verified_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldScale.S600,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Verified registered Gmail (${verificationState.user.displayName}). Ready to upgrade to Staff immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        is StaffGmailVerificationState.VerifiedNewGmail -> {
            Surface(
                color = IndigoScale.S500.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_gmail_verified_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = IndigoScale.S600,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Verified Gmail (${verificationState.normalizedEmail}). Pre-approval unlocks Staff access on their verified Google Sign-In.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        is StaffGmailVerificationState.AlreadyAuthorized -> {
            Surface(
                color = AmberScale.S500.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = AmberScale.S700,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "${verificationState.normalizedEmail} already has ${verificationState.roleLabel} access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        is StaffGmailVerificationState.Invalid -> {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_gmail_invalid_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = verificationState.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminStaffPermissionsTab(
    staffUsers: List<UserProfile>,
    assignments: List<StaffAssignment>,
    branches: List<BranchEntity>,
    onSavePermissions: (UserProfile, List<String>, List<String>, List<String>, List<String>, Boolean, Boolean, Boolean, Boolean) -> Unit,
    pendingStaffInvites: List<StaffInvite> = emptyList(),
    onUpdateInviteBranches: ((String, List<String>, Boolean) -> Unit)? = null,
) {
    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Staff Branch Upload Permissions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Rule: By default, Staff can only upload to their registered/assigned branch(es). Enable the toggle for selected Staff to allow uploading to any branch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (staffUsers.isEmpty() && pendingStaffInvites.isEmpty()) {
                item { EmptyStateCard("No Staff", "Create or promote a staff account first.") }
            } else {
                items(staffUsers, key = { it.uid }) { staff ->
                    val current = assignments.firstOrNull { it.staffUid == staff.uid }
                    var chosenBranches by remember(staff.uid, current) {
                        mutableStateOf(current?.branchIds?.toSet() ?: emptySet())
                    }
                    var canUploadAnyBranch by remember(staff.uid, current) {
                        mutableStateOf(current?.canUploadAnyBranch ?: false)
                    }
                    var active by remember(staff.uid, current) { mutableStateOf(current?.active ?: true) }

                    GlassSurfaceCard(contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "${staff.displayName} (${staff.email})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                ScopePill(if (canUploadAnyBranch) "ANY BRANCH" else "ASSIGNED ONLY")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Allow Upload to Any Branch",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = if (canUploadAnyBranch) {
                                            "Enabled — can upload across all active branches"
                                        } else {
                                            "Disabled — strictly restricted to selected branch(es)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = canUploadAnyBranch,
                                    onCheckedChange = { canUploadAnyBranch = it },
                                    modifier = Modifier.testTag("admin_perm_any_branch_switch_${staff.uid}"),
                                )
                            }

                            Text(
                                text = if (canUploadAnyBranch) "Registered Branches (Optional)" else "Registered / Assigned Branches *",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                branches.forEach { branch ->
                                    val selected = branch.id in chosenBranches
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            chosenBranches = if (selected) chosenBranches - branch.id else chosenBranches + branch.id
                                        },
                                        label = { Text(branch.shortCode) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Upload Access Active",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Switch(checked = active, onCheckedChange = { active = it })
                            }
                            GradientButton(
                                text = "Save Permissions",
                                onClick = {
                                    onSavePermissions(
                                        staff,
                                        chosenBranches.toList(),
                                        current?.stateIds.orEmpty(),
                                        current?.boardIds.orEmpty(),
                                        current?.collegeIds.orEmpty(),
                                        canUploadAnyBranch,
                                        true,
                                        true,
                                        active,
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                if (pendingStaffInvites.isNotEmpty()) {
                    item {
                        Text(
                            text = "Pre-Approved Staff Invites (${pendingStaffInvites.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(pendingStaffInvites, key = { "perm_invite_${it.email}" }) { invite ->
                        var chosenBranches by remember(invite.email, invite.branchIds) {
                            mutableStateOf(invite.branchIds.toSet())
                        }
                        var inviteAnyBranch by remember(invite.email, invite.canUploadAnyBranch) {
                            mutableStateOf(invite.canUploadAnyBranch)
                        }
                        GlassSurfaceCard(contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${invite.displayName.ifBlank { invite.email }} (${invite.email})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    ScopePill(if (inviteAnyBranch) "ANY BRANCH" else "INVITED")
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Allow Upload to Any Branch",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = inviteAnyBranch,
                                        onCheckedChange = { inviteAnyBranch = it },
                                    )
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    branches.forEach { branch ->
                                        val selected = branch.id in chosenBranches
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                chosenBranches = if (selected) chosenBranches - branch.id else chosenBranches + branch.id
                                            },
                                            label = { Text(branch.shortCode) },
                                        )
                                    }
                                }
                                if (onUpdateInviteBranches != null) {
                                    GradientButton(
                                        text = "Save Invite Permissions",
                                        onClick = { onUpdateInviteBranches(invite.email, chosenBranches.toList(), inviteAnyBranch) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCategoriesTab(
    categories: List<CategoryEntity>,
    onAddCategory: (String, String) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassSurfaceCard(contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Add Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Categories organize uploaded PDFs for Admin, Staff, and Students.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; errorMsg = null },
                            label = { Text("Category Name *") },
                            placeholder = { Text("e.g., Formula Sheets, Micro Projects") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_category_name_input"),
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Description (Optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        errorMsg?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        GradientButton(
                            text = "Add Category",
                            onClick = {
                                if (name.trim().length < 2) {
                                    errorMsg = "Enter a category name (at least 2 characters)."
                                } else {
                                    onAddCategory(name, description)
                                    name = ""
                                    description = ""
                                    errorMsg = null
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_category_button"),
                        )
                    }
                }
            }
            item {
                GlassSurfaceCard(contentPadding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Built-in Categories", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MaterialCategory.entries.forEach { cat ->
                                ScopePill(cat.displayLabel)
                            }
                        }
                    }
                }
            }
            if (categories.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Custom Categories Yet",
                        subtitle = "Create categories above or directly from the Upload form.",
                    )
                }
            } else {
                items(categories, key = { it.id }) { cat ->
                    CatalogSimpleRow(
                        title = cat.name,
                        subtitle = cat.description.ifBlank { "Code: ${cat.code}" },
                        onDelete = { onDeleteCategory(cat) },
                    )
                }
            }
        }
    }
}

@Composable
fun AdminCollegesTab(
    states: List<StateEntity>,
    boards: List<BoardEntity>,
    colleges: List<CollegeEntity>,
    onAddCollege: (String, String, String, String, String) -> Unit,
    onDeleteCollege: (CollegeEntity) -> Unit = {},
    onDeleteAllColleges: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassSurfaceCard(contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Add Institution (Optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "No default colleges are pre-loaded. Add institutions only if needed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; errorMsg = null },
                            label = { Text("Institution Name *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_college_name_input"),
                        )
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it },
                            label = { Text("Code (Optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("City (Optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        errorMsg?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        GradientButton(
                            text = "Add Institution",
                            onClick = {
                                if (name.trim().length < 2) {
                                    errorMsg = "Enter an institution name (at least 2 characters)."
                                } else {
                                    onAddCollege(name, code, "", "", city)
                                    name = ""
                                    code = ""
                                    city = ""
                                    errorMsg = null
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_college_button"),
                        )
                    }
                }
            }
            if (colleges.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Institutions Added",
                        subtitle = "Institutions are optional. Add one above only if required.",
                    )
                }
            } else {
                if (onDeleteAllColleges != null) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Custom Institutions (${colleges.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            TextButton(
                                onClick = onDeleteAllColleges,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Clear All", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                items(colleges, key = { it.id }) { c ->
                    val meta = listOf(c.code, c.city).filter { it.isNotBlank() }.joinToString(" • ")
                    CatalogSimpleRow(
                        title = c.name,
                        subtitle = meta.ifBlank { "Custom Institution" },
                        onDelete = { onDeleteCollege(c) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminBranchesTab(
    branches: List<BranchEntity>,
    onAddBranch: (String, String, String, Int) -> Unit,
    onDeleteBranch: ((BranchEntity) -> Unit)? = null,
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var sems by remember { mutableIntStateOf(6) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassSurfaceCard(contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Add Branch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = name, onValueChange = { name = it; errorMsg = null }, label = { Text("Name *") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it; errorMsg = null }, label = { Text("Code (e.g., AI-ML) *") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Total Semesters ($sems selected)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..8).forEach { count ->
                                FilterChip(
                                    selected = sems == count,
                                    onClick = { sems = count },
                                    label = { Text(if (count == 1) "1 Sem" else "$count Sems") },
                                    modifier = Modifier.testTag("admin_branch_sem_$count"),
                                )
                            }
                        }
                        errorMsg?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        GradientButton(
                            text = "Add Branch",
                            onClick = {
                                if (name.trim().length < 2 || code.trim().length < 2) {
                                    errorMsg = "Enter both branch name and code (at least 2 characters)."
                                } else {
                                    onAddBranch(name, code, desc, sems)
                                    name = ""
                                    code = ""
                                    desc = ""
                                    errorMsg = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            items(branches, key = { it.id }) { br ->
                CatalogSimpleRow(
                    title = "${br.shortCode} — ${br.name}",
                    subtitle = "${br.totalSemesters} Semesters",
                    onDelete = onDeleteBranch?.let { fn -> { fn(br) } },
                )
            }
        }
    }
}

@Composable
fun AdminSemestersTab(
    semesters: List<SemesterEntity>,
    onAddSemester: (Int, String) -> Unit,
    onDeleteSemester: ((SemesterEntity) -> Unit)? = null,
) {
    var numberText by remember { mutableStateOf("7") }
    var label by remember { mutableStateOf("Semester 7") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassSurfaceCard(contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Add Semester", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = numberText,
                            onValueChange = { raw ->
                                val digits = raw.filter(Char::isDigit).take(1)
                                numberText = digits
                                digits.toIntOrNull()?.let { n ->
                                    if (n in 1..8) label = "Semester $n"
                                }
                                errorMsg = null
                            },
                            label = { Text("Number (1-8)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(value = label, onValueChange = { label = it; errorMsg = null }, label = { Text("Label") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        errorMsg?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        GradientButton(
                            text = "Save",
                            onClick = {
                                val parsed = numberText.toIntOrNull()
                                if (parsed == null || parsed !in 1..8) {
                                    errorMsg = "Enter a semester number from 1 to 8."
                                } else {
                                    onAddSemester(parsed, label.ifBlank { "Semester $parsed" })
                                    errorMsg = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            items(semesters, key = { it.id }) { s ->
                CatalogSimpleRow(
                    title = s.label,
                    subtitle = "Order #${s.number}",
                    onDelete = onDeleteSemester?.let { fn -> { fn(s) } },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSubjectsTab(
    branches: List<BranchEntity>,
    boards: List<BoardEntity>,
    subjects: List<SubjectEntity>,
    onAddSubject: (String, String, String, Int, String) -> Unit,
    semesters: List<SemesterEntity> = emptyList(),
    onDeleteSubject: ((SubjectEntity) -> Unit)? = null,
) {
    val semesterNumbers = remember(semesters) {
        semesters.map { it.number }.filter { it in 1..8 }.distinct().sorted().ifEmpty { (1..6).toList() }
    }
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var branchId by remember { mutableStateOf(branches.firstOrNull()?.id.orEmpty()) }
    var sem by remember { mutableIntStateOf(semesterNumbers.firstOrNull { it == 3 } ?: semesterNumbers.first()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(branches) {
        if (branchId.isBlank() && branches.isNotEmpty()) {
            branchId = branches.first().id
        }
    }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassSurfaceCard(contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Add Subject", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = name, onValueChange = { name = it; errorMsg = null }, label = { Text("Name *") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it; errorMsg = null }, label = { Text("Code (e.g., CS304) *") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        CatalogDropdownSelector("Branch", branches.firstOrNull { it.id == branchId }?.name ?: "Select Branch", branches.map { it.id to "${it.shortCode} — ${it.name}" }, { branchId = it; errorMsg = null }, "admin_sub_branch")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            semesterNumbers.forEach { s ->
                                FilterChip(
                                    selected = sem == s,
                                    onClick = { sem = s },
                                    label = { Text("S$s") },
                                    modifier = Modifier.testTag("admin_sub_sem_$s"),
                                )
                            }
                        }
                        errorMsg?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        GradientButton(
                            text = "Add Subject",
                            onClick = {
                                when {
                                    name.trim().length < 2 -> errorMsg = "Enter a subject name (at least 2 characters)."
                                    code.trim().length < 2 -> errorMsg = "Enter a subject code (at least 2 characters)."
                                    branchId.isBlank() -> errorMsg = "Select a branch first."
                                    else -> {
                                        onAddSubject(name, code, branchId, sem, "")
                                        name = ""
                                        code = ""
                                        errorMsg = null
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_subject_button"),
                        )
                    }
                }
            }
            items(subjects, key = { it.id }) { sub ->
                val branchLabel = branches.firstOrNull { it.id == sub.branchId }?.shortCode ?: sub.branchId
                CatalogSimpleRow(
                    title = "${sub.code} — ${sub.name}",
                    subtitle = "Branch: $branchLabel • Sem ${sub.semester}",
                    onDelete = onDeleteSubject?.let { fn -> { fn(sub) } },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminNotificationsTab(
    branches: List<BranchEntity>,
    notifications: List<AppNotification>,
    onBroadcast: (String, String, String, String, Int) -> Unit,
    onDeleteNotification: ((AppNotification) -> Unit)? = null,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var targetRole by remember { mutableStateOf("STUDENT") }
    var targetBranchId by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassSurfaceCard(contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Send Announcement", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = title, onValueChange = { title = it; errorMsg = null }, label = { Text("Title *") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = body, onValueChange = { body = it; errorMsg = null }, label = { Text("Message *") }, minLines = 2, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("ALL", "STUDENT", "STAFF").forEach { role ->
                                FilterChip(selected = targetRole == role, onClick = { targetRole = role }, label = { Text(role) })
                            }
                        }
                        CatalogDropdownSelector("Branch", branches.firstOrNull { it.id == targetBranchId }?.name ?: "All Branches", listOf("" to "All Branches") + branches.map { it.id to it.name }, { targetBranchId = it }, "admin_notif_branch")
                        errorMsg?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        GradientButton(
                            text = "Send",
                            onClick = {
                                when {
                                    title.trim().length < 2 -> errorMsg = "Enter a title (at least 2 characters)."
                                    body.trim().length < 2 -> errorMsg = "Enter a message (at least 2 characters)."
                                    else -> {
                                        onBroadcast(title, body, targetRole, targetBranchId, 0)
                                        title = ""
                                        body = ""
                                        errorMsg = null
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            items(notifications, key = { it.id }) { n ->
                CatalogSimpleRow(
                    title = n.title,
                    subtitle = "${n.body}\n${n.targetRole} • ${FormatUtils.formatDate(n.createdAt)}",
                    onDelete = onDeleteNotification?.let { fn -> { fn(n) } },
                )
            }
        }
    }
}

@Composable
fun AdminAuditLogsTab(logs: List<AuditLogEntry>) {
    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Text("Audit Logs (${logs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            if (logs.isEmpty()) {
                item { EmptyStateCard("No Audit Logs", "Admin and upload actions appear here.") }
            } else {
                items(logs, key = { it.id }) { log ->
                    CatalogSimpleRow(
                        title = "${log.action} • ${log.targetType}",
                        subtitle = "${log.summary}\n${log.actorEmail} • ${FormatUtils.formatDateTime(log.createdAt)}",
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSettingsTab(
    config: AppConfig,
    driveStatus: AdminDriveStatusResponse?,
    isBusy: Boolean,
    onConnectAdminDrive: (String, String) -> Unit,
    onVerifyAdminDrive: (String) -> Unit,
    onTestBackend: (String) -> Unit = {},
    onRunAutoSetup: () -> Unit = {},
    onSwitchToBuiltInCloud: () -> Unit = {},
    onSave: (Boolean, Int, Int, String, Boolean, String, String) -> Unit,
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.AURORA,
    onThemeChange: (ThemePreference) -> Unit = {},
    onAccentPaletteChange: (AccentPalette) -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    var maintenance by remember(config) { mutableStateOf(config.maintenanceMode) }
    var announcements by remember(config) { mutableStateOf(config.announcementsEnabled) }
    var maxUploadMb by remember(config) { mutableStateOf(config.maxUploadSizeMb.toString()) }
    var minVersion by remember(config) { mutableStateOf(config.minAppVersionCode.toString()) }
    var backendUrl by remember(config) { mutableStateOf(config.backendBaseUrl) }
    val lockedDriveEmail = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL
    val rootFolderName = config.driveRootFolderName.ifBlank {
        com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER
    }
    var githubRepo by remember(config) { mutableStateOf(config.githubRepo) }
    var showPersonalDriveGuide by remember { mutableStateOf(false) }
    var scriptCopied by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val isAppsScriptLinked = remember(backendUrl) {
        PersonalDriveScriptTemplate.isAppsScriptUrl(backendUrl)
    }
    val isBuiltInCloudActive = remember(backendUrl) {
        val clean = backendUrl.trim().lowercase()
        clean.isBlank() || clean.contains("example.com") || clean.contains("your-cloud-run")
    }
    val storageStatusLabel = when {
        isAppsScriptLinked -> "PERSONAL DRIVE"
        isBuiltInCloudActive -> "CLOUD READY"
        driveStatus?.connected ?: config.driveConnected -> "LINKED"
        else -> "CUSTOM URL"
    }

    ResponsiveScreenContainer(maxContentWidth = 720.dp) { metrics ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 10.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Cloud Document Storage", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            GlassSurfaceCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isBuiltInCloudActive) "Built-in Cloud Storage" else lockedDriveEmail,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Folder Structure: $rootFolderName",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        ScopePill(storageStatusLabel)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isAppsScriptLinked) {
                                "Personal Google Drive ($lockedDriveEmail) is active. Every Staff & Admin upload saves structure-wise under $rootFolderName/ — 100% free, no developer console required."
                            } else {
                                "Zero Setup Required: Staff uploads (PDF, Word, PPTX, Notebook) and in-app reading work immediately using Built-in Cloud Storage. Optionally link $lockedDriveEmail's personal Google Drive below for free."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    if (driveStatus != null && driveStatus.quotaLimitBytes > 0L) {
                        Text(
                            text = "Usage: ${FormatUtils.formatFileSize(driveStatus.quotaUsedBytes)} / ${FormatUtils.formatFileSize(driveStatus.quotaLimitBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (driveStatus?.message?.isNotBlank() == true) {
                        Text(
                            text = driveStatus.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedTextField(
                        value = lockedDriveEmail,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Super Admin Storage Account") },
                        supportingText = { Text("Locked to $lockedDriveEmail • Root folder: $rootFolderName") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = backendUrl,
                        onValueChange = { backendUrl = it },
                        label = { Text("Optional Free Personal Drive URL") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        supportingText = { Text("Leave blank to use Built-in Cloud Storage immediately (recommended).") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_backend_url_input"),
                    )

                    if (backendUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                backendUrl = ""
                                onSwitchToBuiltInCloud()
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_switch_builtin_cloud_button"),
                        ) {
                            Text("Switch to Built-in Cloud (Zero Setup)", textAlign = TextAlign.Center)
                        }
                    }

                    OutlinedButton(
                        onClick = onRunAutoSetup,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_settings_auto_setup_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Run Full Auto-Setup (Cloud + Catalog)", textAlign = TextAlign.Center)
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "DiplomaStudyHubDriveScript",
                                        PersonalDriveScriptTemplate.APPS_SCRIPT_CODE,
                                    )
                                )
                                scriptCopied = true
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_copy_drive_script_button"),
                    ) {
                        Icon(
                            imageVector = if (scriptCopied) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (scriptCopied) "Script Copied! Paste in script.google.com" else "Copy Free Drive Script (Optional)",
                            textAlign = TextAlign.Center,
                        )
                    }

                    TextButton(
                        onClick = { showPersonalDriveGuide = !showPersonalDriveGuide },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_https_guide_toggle"),
                    ) {
                        Text(
                            if (showPersonalDriveGuide) "Hide Free Personal Drive Steps"
                            else "Optional: Link Personal Drive (Free — 3 Steps)",
                        )
                    }
                    if (showPersonalDriveGuide) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Link Personal Google Drive ($lockedDriveEmail) — 100% Free:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "1. Tap 'Copy Free Drive Script' above, then tap 'Open Apps Script' and sign in with $lockedDriveEmail.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "2. Create a new project, paste the script, and tap Deploy → New deployment → Web app (Execute as: Me, Who has access: Anyone).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "3. Paste the Web app URL (https://script.google.com/macros/s/.../exec) above, tap Save, then tap Verify Storage. All uploads save structure-wise inside '$rootFolderName/'.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackButtons = maxWidth < 360.dp || LocalDensity.current.fontScale >= 1.25f
                        if (stackButtons) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GradientButton(
                                    text = if (isAppsScriptLinked) "Open Apps Script" else "Link Personal Drive",
                                    enabled = !isBusy,
                                    onClick = { onConnectAdminDrive(lockedDriveEmail, backendUrl) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_link_drive_button"),
                                )
                                OutlinedButton(
                                    onClick = { onVerifyAdminDrive(backendUrl) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_verify_drive_button"),
                                ) {
                                    Text("Verify Storage", textAlign = TextAlign.Center)
                                }
                                OutlinedButton(
                                    onClick = { onTestBackend(backendUrl) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_test_backend_button"),
                                ) {
                                    Text("Test Connection", textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    GradientButton(
                                        text = if (isAppsScriptLinked) "Open Apps Script" else "Link Personal Drive",
                                        enabled = !isBusy,
                                        onClick = { onConnectAdminDrive(lockedDriveEmail, backendUrl) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_link_drive_button"),
                                    )
                                    OutlinedButton(
                                        onClick = { onVerifyAdminDrive(backendUrl) },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_verify_drive_button"),
                                    ) {
                                        Text("Verify Storage", textAlign = TextAlign.Center)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onTestBackend(backendUrl) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_test_backend_button"),
                                ) {
                                    Text("Test Storage Connection", textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }

            Text("Configuration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            GlassSurfaceCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Maintenance Mode", modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Announcements", modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = announcements, onCheckedChange = { announcements = it })
                    }
                    OutlinedTextField(
                        value = githubRepo,
                        onValueChange = { githubRepo = it },
                        label = { Text("GitHub Repo (owner/repo)") },
                        placeholder = { Text("owner/repo") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_github_repo_input"),
                    )
                    OutlinedTextField(
                        value = maxUploadMb,
                        onValueChange = { maxUploadMb = it.filter(Char::isDigit) },
                        label = { Text("Max Document Size (MB)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = minVersion,
                        onValueChange = { minVersion = it.filter(Char::isDigit) },
                        label = { Text("Min App Version Code") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            GradientButton(
                text = "Save",
                enabled = !isBusy,
                isLoading = isBusy,
                onClick = {
                    onSave(
                        maintenance,
                        minVersion.toIntOrNull() ?: 1,
                        maxUploadMb.toIntOrNull() ?: 25,
                        backendUrl,
                        announcements,
                        lockedDriveEmail,
                        githubRepo,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_save_config_button"),
            )

            Text("Appearance & Account", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            GlassSurfaceCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text("Theme Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = themePreference == pref,
                                onClick = { onThemeChange(pref) },
                                label = { Text(pref.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                    HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                        Text("Color Palette", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AccentPalette.entries.forEach { palette ->
                            PaletteSwatchChip(
                                palette = palette,
                                selected = accentPalette == palette,
                                onClick = { onAccentPaletteChange(palette) },
                            )
                        }
                    }
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = onSignOut,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_settings_sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogSimpleRow(
    title: String,
    subtitle: String,
    onDelete: (() -> Unit)? = null,
) {
    GlassSurfaceCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Remove $title",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
