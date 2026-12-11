package com.diplomastudyhub.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.StaffInviteStatus
import com.diplomastudyhub.core.model.StudentInvite
import com.diplomastudyhub.core.theme.AmberScale
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ScopePill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddVerifiedStudentPanel(
    availableBranches: List<BranchEntity>,
    allBranches: List<BranchEntity>,
    studentInvites: List<StudentInvite>,
    verificationState: StaffGmailVerificationState,
    canGrantAllBranches: Boolean,
    isBusy: Boolean,
    onEmailChanged: () -> Unit,
    onVerifyGmail: (String) -> Unit,
    onGrantStudentAccess: (displayName: String, email: String, branchIds: List<String>, canAccessAllBranches: Boolean) -> Unit,
    onRevokeInvite: (String) -> Unit,
    canRevokeInvite: (StudentInvite) -> Boolean = { true },
    headerTitle: String = "Add Verified Student",
    headerSubtitle: String = "Verify a student's Gmail and assign specific branch(es) or all branches. Approved Gmail accounts can activate even when open sign-ups are paused.",
) {
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedBranches by remember { mutableStateOf<Set<String>>(emptySet()) }
    var allowAllBranches by remember { mutableStateOf(false) }

    val effectiveAllBranches = canGrantAllBranches && allowAllBranches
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(headerTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = headerSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            GlassSurfaceCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Student Name") },
                        placeholder = { Text("e.g., Arjun Kumar") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_student_name_input"),
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            onEmailChanged()
                        },
                        label = { Text("Student Gmail Address (@gmail.com)") },
                        placeholder = { Text("student.name@gmail.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_student_email_input"),
                    )
                    OutlinedButton(
                        onClick = { onVerifyGmail(email) },
                        enabled = !isBusy && !isVerifying && email.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("add_student_verify_gmail_button"),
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

                    StudentVerificationBanner(verificationState = verificationState)

                    HorizontalDivider()

                    if (canGrantAllBranches) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Allow Access to All Branches",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (effectiveAllBranches) {
                                        "Enabled: Student can access study materials across all active branches."
                                    } else {
                                        "Disabled: Student can only access the branch(es) selected below."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Switch(
                                checked = effectiveAllBranches,
                                onCheckedChange = { allowAllBranches = it },
                                modifier = Modifier.testTag("add_student_all_branches_switch"),
                            )
                        }
                    }

                    Text(
                        text = if (effectiveAllBranches) {
                            "Assigned Branches (All Branches Enabled)"
                        } else {
                            "Select Student Branch Access *"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )

                    if (availableBranches.isEmpty()) {
                        EmptyStateCard(
                            title = "No Branches Available",
                            subtitle = "Standard branches created by Super Admin will appear here.",
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availableBranches.forEach { branch ->
                                val checked = branch.id in selectedBranches
                                FilterChip(
                                    selected = checked,
                                    enabled = !effectiveAllBranches,
                                    onClick = {
                                        selectedBranches = if (checked) selectedBranches - branch.id else selectedBranches + branch.id
                                    },
                                    label = { Text("${branch.shortCode} — ${branch.name}") },
                                    modifier = Modifier.testTag("add_student_branch_${branch.id}"),
                                )
                            }
                        }
                    }
                }
            }

            GradientButton(
                text = "Approve & Add Student",
                icon = Icons.Filled.PersonAdd,
                enabled = !isBusy && canGrantAccess && (effectiveAllBranches || selectedBranches.isNotEmpty()),
                isLoading = isBusy,
                loadingText = "Saving...",
                onClick = {
                    onGrantStudentAccess(
                        displayName,
                        email,
                        if (effectiveAllBranches) emptyList() else selectedBranches.toList(),
                        effectiveAllBranches,
                    )
                    displayName = ""
                    email = ""
                    selectedBranches = emptySet()
                    allowAllBranches = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_student_grant_button"),
            )

            if (studentInvites.isNotEmpty()) {
                Text(
                    text = "Approved Student Invites (${studentInvites.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                studentInvites.forEach { invite ->
                    val branchSummary = if (invite.canAccessAllBranches) {
                        "All Branches"
                    } else {
                        invite.branchIds.mapNotNull { id ->
                            allBranches.firstOrNull { it.id == id }?.shortCode
                        }.joinToString(", ").ifBlank { "Assigned Branch(es)" }
                    }
                    GlassSurfaceCard(contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                                    Text(
                                        text = "Branch Access: $branchSummary",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (invite.invitedByEmail.isNotBlank()) {
                                        Text(
                                            text = "Added by ${invite.invitedByRole}: ${invite.invitedByEmail}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                ScopePill(invite.parsedStatus.name)
                            }
                            if (invite.parsedStatus == StaffInviteStatus.APPROVED && canRevokeInvite(invite)) {
                                OutlinedButton(
                                    onClick = { onRevokeInvite(invite.email) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("revoke_student_invite_${invite.email}"),
                                ) {
                                    Text("Revoke Access", color = MaterialTheme.colorScheme.error)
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
private fun StudentVerificationBanner(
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
                    .testTag("add_student_verified_banner"),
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
                        text = "Verified registered Student (${verificationState.user.displayName}). Ready to update branch access.",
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
                    .testTag("add_student_verified_banner"),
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
                        text = "Verified Gmail (${verificationState.normalizedEmail}). Approving unlocks Student access on Google Sign-In.",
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
                    .testTag("add_student_invalid_banner"),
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
