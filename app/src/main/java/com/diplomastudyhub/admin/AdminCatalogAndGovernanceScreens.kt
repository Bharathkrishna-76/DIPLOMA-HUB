package com.diplomastudyhub.admin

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.authentication.CatalogDropdownSelector
import com.diplomastudyhub.core.model.AppConfig
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.AuditLogEntry
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StaffAssignment
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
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
            item { Text("$title (${users.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            if (users.isEmpty()) {
                item { EmptyStateCard(title = "No Accounts", subtitle = "Registered accounts appear here.") }
            } else {
                items(users, key = { it.uid }) { user ->
                    GlassSurfaceCard(contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    states: List<StateEntity>,
    boards: List<BoardEntity>,
    colleges: List<CollegeEntity>,
    branches: List<BranchEntity>,
    isBusy: Boolean,
    onCreateStaff: (String, String, List<String>, List<String>, List<String>, List<String>) -> Unit,
) {
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedBranches by remember { mutableStateOf<Set<String>>(emptySet()) }

    ResponsiveScreenContainer(maxContentWidth = 720.dp) { metrics ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 10.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Add Staff", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            GlassSurfaceCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Branches", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                text = "Create Staff",
                enabled = !isBusy,
                isLoading = isBusy,
                onClick = {
                    onCreateStaff(
                        displayName,
                        email,
                        emptyList(),
                        emptyList(),
                        emptyList(),
                        selectedBranches.toList(),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminStaffPermissionsTab(
    staffUsers: List<UserProfile>,
    assignments: List<StaffAssignment>,
    branches: List<BranchEntity>,
    onSavePermissions: (UserProfile, List<String>, List<String>, List<String>, List<String>, Boolean, Boolean, Boolean) -> Unit,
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
            item { Text("Staff Permissions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            if (staffUsers.isEmpty()) {
                item { EmptyStateCard("No Staff", "Create or promote a staff account first.") }
            } else {
                items(staffUsers, key = { it.uid }) { staff ->
                    val current = assignments.firstOrNull { it.staffUid == staff.uid }
                    var chosenBranches by remember(staff.uid, current) {
                        mutableStateOf(current?.branchIds?.toSet() ?: emptySet())
                    }
                    var active by remember(staff.uid, current) { mutableStateOf(current?.active ?: true) }

                    GlassSurfaceCard(contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${staff.displayName} (${staff.email})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                                    text = "Upload Access",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Switch(checked = active, onCheckedChange = { active = it })
                            }
                            GradientButton(
                                text = "Save",
                                onClick = {
                                    onSavePermissions(
                                        staff,
                                        chosenBranches.toList(),
                                        current?.stateIds.orEmpty(),
                                        current?.boardIds.orEmpty(),
                                        current?.collegeIds.orEmpty(),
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
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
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
                        Text("Add Institution", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        GradientButton(
                            text = "Add Institution",
                            onClick = { onAddCollege(name, code, "", "", city); name = ""; code = ""; city = "" },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            items(colleges, key = { it.id }) { c ->
                CatalogSimpleRow(title = c.name, subtitle = "${c.code} • ${c.city}")
            }
        }
    }
}

@Composable
fun AdminBranchesTab(branches: List<BranchEntity>, onAddBranch: (String, String, String, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var sems by remember { mutableIntStateOf(6) }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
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
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code (e.g., AI-ML)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        GradientButton(
                            text = "Add Branch",
                            onClick = { onAddBranch(name, code, desc, sems); name = ""; code = ""; desc = "" },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            items(branches, key = { it.id }) { br ->
                CatalogSimpleRow(title = "${br.shortCode} — ${br.name}", subtitle = "${br.totalSemesters} Semesters")
            }
        }
    }
}

@Composable
fun AdminSemestersTab(semesters: List<SemesterEntity>, onAddSemester: (Int, String) -> Unit) {
    var numberText by remember { mutableStateOf("7") }
    var label by remember { mutableStateOf("Semester 7") }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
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
                        OutlinedTextField(value = numberText, onValueChange = { numberText = it.filter(Char::isDigit) }, label = { Text("Number (1-8)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        GradientButton(
                            text = "Save",
                            onClick = { onAddSemester(numberText.toIntOrNull() ?: 1, label) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            items(semesters, key = { it.id }) { s ->
                CatalogSimpleRow(title = s.label, subtitle = "Order #${s.number}")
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
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var branchId by remember { mutableStateOf(branches.firstOrNull()?.id.orEmpty()) }
    var sem by remember { mutableIntStateOf(3) }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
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
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code (e.g., CS304)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        CatalogDropdownSelector("Branch", branches.firstOrNull { it.id == branchId }?.name ?: "Select Branch", branches.map { it.id to "${it.shortCode} — ${it.name}" }, { branchId = it }, "admin_sub_branch")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            (1..6).forEach { s ->
                                FilterChip(
                                    selected = sem == s,
                                    onClick = { sem = s },
                                    label = { Text("S$s") },
                                    modifier = Modifier.testTag("admin_sub_sem_$s"),
                                )
                            }
                        }
                        GradientButton(
                            text = "Add Subject",
                            onClick = { onAddSubject(name, code, branchId, sem, ""); name = ""; code = "" },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_subject_button"),
                        )
                    }
                }
            }
            items(subjects, key = { it.id }) { sub ->
                CatalogSimpleRow(title = "${sub.code} — ${sub.name}", subtitle = "Branch: ${sub.branchId} • Sem ${sub.semester}")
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
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var targetRole by remember { mutableStateOf("STUDENT") }
    var targetBranchId by remember { mutableStateOf("") }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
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
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message") }, minLines = 2, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("ALL", "STUDENT", "STAFF").forEach { role ->
                                FilterChip(selected = targetRole == role, onClick = { targetRole = role }, label = { Text(role) })
                            }
                        }
                        CatalogDropdownSelector("Branch", branches.firstOrNull { it.id == targetBranchId }?.name ?: "All Branches", listOf("" to "All Branches") + branches.map { it.id to it.name }, { targetBranchId = it }, "admin_notif_branch")
                        GradientButton(
                            text = "Send",
                            onClick = { onBroadcast(title, body, targetRole, targetBranchId, 0); title = ""; body = "" },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            items(notifications, key = { it.id }) { n ->
                CatalogSimpleRow(title = n.title, subtitle = "${n.body}\n${n.targetRole} • ${FormatUtils.formatDate(n.createdAt)}")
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

@Composable
fun AdminSettingsTab(
    config: AppConfig,
    driveStatus: AdminDriveStatusResponse?,
    isBusy: Boolean,
    onConnectAdminDrive: (String) -> Unit,
    onVerifyAdminDrive: () -> Unit,
    onSave: (Boolean, Int, Int, String, Boolean, String, String) -> Unit,
) {
    var maintenance by remember(config) { mutableStateOf(config.maintenanceMode) }
    var announcements by remember(config) { mutableStateOf(config.announcementsEnabled) }
    var maxUploadMb by remember(config) { mutableStateOf(config.maxUploadSizeMb.toString()) }
    var minVersion by remember(config) { mutableStateOf(config.minAppVersionCode.toString()) }
    var backendUrl by remember(config) { mutableStateOf(config.backendBaseUrl) }
    var adminDriveEmail by remember(config) {
        mutableStateOf(config.adminDriveEmail.ifBlank { "echo.cloud76@gmail.com" })
    }
    var githubRepo by remember(config) { mutableStateOf(config.githubRepo) }

    val isDriveConnected = driveStatus?.connected ?: config.driveConnected
    val linkedEmailLabel = driveStatus?.linkedEmail?.ifBlank { null } ?: adminDriveEmail

    ResponsiveScreenContainer(maxContentWidth = 720.dp) { metrics ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 10.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Google Drive", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            GlassSurfaceCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = linkedEmailLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        ScopePill(if (isDriveConnected) "LINKED" else "NOT LINKED")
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
                        value = adminDriveEmail,
                        onValueChange = { adminDriveEmail = it },
                        label = { Text("Admin Drive Gmail") },
                        placeholder = { Text("echo.cloud76@gmail.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackButtons = maxWidth < 340.dp || LocalDensity.current.fontScale >= 1.25f
                        if (stackButtons) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GradientButton(
                                    text = if (isDriveConnected) "Re-link" else "Link Drive",
                                    enabled = !isBusy,
                                    onClick = { onConnectAdminDrive(adminDriveEmail) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_link_drive_button"),
                                )
                                OutlinedButton(
                                    onClick = onVerifyAdminDrive,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_verify_drive_button"),
                                ) {
                                    Text("Verify", textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GradientButton(
                                    text = if (isDriveConnected) "Re-link" else "Link Drive",
                                    enabled = !isBusy,
                                    onClick = { onConnectAdminDrive(adminDriveEmail) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_link_drive_button"),
                                )
                                OutlinedButton(
                                    onClick = onVerifyAdminDrive,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_verify_drive_button"),
                                ) {
                                    Text("Verify", textAlign = TextAlign.Center)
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
                        value = backendUrl,
                        onValueChange = { backendUrl = it },
                        label = { Text("Backend URL (HTTPS)") },
                        placeholder = { Text("https://diploma-study-hub-api-xxxx.run.app") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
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
                        label = { Text("Max PDF Size (MB)") },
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
                        adminDriveEmail,
                        githubRepo,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_save_config_button"),
            )
        }
    }
}

@Composable
private fun CatalogSimpleRow(title: String, subtitle: String) {
    GlassSurfaceCard(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
