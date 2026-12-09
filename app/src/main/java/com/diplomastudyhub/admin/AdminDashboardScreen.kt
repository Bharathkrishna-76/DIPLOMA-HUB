package com.diplomastudyhub.admin

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.ui.CategoryPill
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.ResponsiveCardGrid
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ScopePill
import com.diplomastudyhub.core.ui.StatusBadge
import com.diplomastudyhub.core.util.FormatUtils
import com.example.R

enum class AdminSection(val label: String) {
    OVERVIEW("Overview"),
    PENDING_APPROVALS("Pending"),
    ALL_MATERIALS("Materials"),
    PUBLISHED_MATERIALS("Published"),
    REJECTED_MATERIALS("Rejected"),
    STUDENTS("Students"),
    STAFF("Staff"),
    CREATE_STAFF("Add Staff"),
    STAFF_PERMISSIONS("Permissions"),
    STATES("States"),
    BOARDS("Boards"),
    COLLEGES("Colleges"),
    BRANCHES("Branches"),
    SEMESTERS("Semesters"),
    SUBJECTS("Subjects"),
    NOTIFICATIONS("Alerts"),
    AUDIT_LOGS("Audit"),
    SETTINGS("Settings"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    adminUser: UserProfile,
    viewModel: AdminViewModel,
    onOpenMaterialPdf: (StudyMaterial) -> Unit,
    onOpenDirectUpload: () -> Unit,
    onBackToStudentHub: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
) {
    BackHandler(onBack = onBackToStudentHub)

    var activeSection by rememberSaveable { mutableStateOf(AdminSection.OVERVIEW) }
    var rejectingMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val stats by viewModel.overviewStats.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val states by viewModel.states.collectAsStateWithLifecycle()
    val boards by viewModel.boards.collectAsStateWithLifecycle()
    val colleges by viewModel.colleges.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val semesters by viewModel.semesters.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val materials by viewModel.materials.collectAsStateWithLifecycle()
    val staffAssignments by viewModel.staffAssignments.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val driveStatus by viewModel.driveStatus.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Admin Console",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = adminUser.email,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToStudentHub) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = onCheckForUpdates,
                        modifier = Modifier.testTag("admin_check_updates_button"),
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = "Check updates")
                    }
                    IconButton(
                        onClick = onOpenDirectUpload,
                        modifier = Modifier.testTag("admin_direct_upload_button"),
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = "Upload PDF")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(AdminSection.entries) { section ->
                    val badgeCount = if (section == AdminSection.PENDING_APPROVALS && stats.pendingUploads > 0) {
                        " (${stats.pendingUploads})"
                    } else ""
                    FilterChip(
                        selected = activeSection == section,
                        onClick = { activeSection = section },
                        label = {
                            Text(
                                text = "${section.label}$badgeCount",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.testTag("admin_tab_${section.name.lowercase()}"),
                    )
                }
            }

            when (activeSection) {
                AdminSection.OVERVIEW -> {
                    val overviewStatCards = listOf(
                        Triple("Students", stats.totalStudents.toString(), "Active: ${stats.activeStudents}"),
                        Triple("Staff", stats.totalStaff.toString(), "Active: ${stats.activeStaff}"),
                        Triple("Published", stats.publishedMaterials.toString(), "Total: ${stats.totalMaterials}"),
                        Triple("Pending", stats.pendingUploads.toString(), "Awaiting review"),
                    )
                    ResponsiveScreenContainer(maxContentWidth = 920.dp) { metrics ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = metrics.horizontalPadding,
                                end = metrics.horizontalPadding,
                                top = 12.dp,
                                bottom = 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                ResponsiveCardGrid(
                                    items = overviewStatCards,
                                    columns = metrics.kpiColumns,
                                ) { (label, value, sublabel), cardModifier ->
                                    AdminStatCard(label, value, sublabel, cardModifier)
                                }
                            }

                            item {
                                val targetAdminEmail = appConfig.adminDriveEmail.ifBlank { adminUser.email }
                                val connected = driveStatus?.connected ?: appConfig.driveConnected
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Google Drive",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            ScopePill(if (connected) "LINKED" else "NOT LINKED")
                                        }
                                        Text(
                                            text = targetAdminEmail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        OutlinedButton(
                                            onClick = { activeSection = AdminSection.SETTINGS },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text(if (connected) "Manage Drive" else "Connect Drive")
                                        }
                                    }
                                }
                            }

                            if (states.isEmpty() || branches.isEmpty()) {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "Setup India Catalog",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                            Text(
                                                text = "Seed states, boards, branches, and subjects.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                            Button(
                                                onClick = viewModel::bootstrapIndiaCatalog,
                                                enabled = !isBusy,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_bootstrap_catalog_button"),
                                            ) {
                                                if (isBusy) {
                                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Setup Catalog")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Text("Recent Uploads", style = MaterialTheme.typography.titleMedium)
                            }
                            if (stats.recentMaterials.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        title = "No Uploads Yet",
                                        subtitle = "Uploaded documents appear here.",
                                        actionLabel = "Upload",
                                        onAction = onOpenDirectUpload,
                                    )
                                }
                            } else {
                                items(stats.recentMaterials, key = { it.id }) { mat ->
                                    AdminMaterialCard(
                                        material = mat,
                                        onRead = { onOpenMaterialPdf(mat) },
                                        onApprove = if (mat.parsedStatus != MaterialStatus.PUBLISHED) ({ viewModel.approveMaterial(mat) }) else null,
                                        onReject = if (mat.parsedStatus == MaterialStatus.PENDING) ({ rejectingMaterial = mat }) else null,
                                        onArchive = if (mat.parsedStatus == MaterialStatus.PUBLISHED) ({ viewModel.archiveMaterial(mat) }) else null,
                                        onDelete = { viewModel.deleteMaterial(mat) },
                                    )
                                }
                            }
                        }
                    }
                }

                AdminSection.PENDING_APPROVALS -> AdminMaterialsTab(
                    title = "Pending Approvals",
                    materials = materials.filter { it.parsedStatus == MaterialStatus.PENDING },
                    onRead = onOpenMaterialPdf,
                    onApprove = { viewModel.approveMaterial(it) },
                    onReject = { rejectingMaterial = it },
                    onArchive = null,
                    onDelete = { viewModel.deleteMaterial(it) },
                )

                AdminSection.ALL_MATERIALS -> AdminMaterialsTab(
                    title = "Materials (${materials.size})",
                    materials = materials,
                    onRead = onOpenMaterialPdf,
                    onApprove = { viewModel.approveMaterial(it) },
                    onReject = { rejectingMaterial = it },
                    onArchive = { viewModel.archiveMaterial(it) },
                    onDelete = { viewModel.deleteMaterial(it) },
                )

                AdminSection.PUBLISHED_MATERIALS -> AdminMaterialsTab(
                    title = "Published",
                    materials = materials.filter { it.parsedStatus == MaterialStatus.PUBLISHED },
                    onRead = onOpenMaterialPdf,
                    onApprove = null,
                    onReject = null,
                    onArchive = { viewModel.archiveMaterial(it) },
                    onDelete = { viewModel.deleteMaterial(it) },
                )

                AdminSection.REJECTED_MATERIALS -> AdminMaterialsTab(
                    title = "Rejected",
                    materials = materials.filter { it.parsedStatus == MaterialStatus.REJECTED },
                    onRead = onOpenMaterialPdf,
                    onApprove = { viewModel.approveMaterial(it) },
                    onReject = null,
                    onArchive = null,
                    onDelete = { viewModel.deleteMaterial(it) },
                )

                AdminSection.STUDENTS -> AdminUsersTab(
                    title = "Students",
                    users = users.filter { it.parsedRole == UserRole.STUDENT },
                    branches = branches,
                    onToggleActive = viewModel::toggleUserActive,
                    onPromoteToStaff = { user -> viewModel.promoteToStaff(user, branches.take(2).map { it.id }) },
                )

                AdminSection.STAFF -> AdminUsersTab(
                    title = "Staff",
                    users = users.filter { it.parsedRole == UserRole.STAFF },
                    branches = branches,
                    onToggleActive = viewModel::toggleUserActive,
                    onPromoteToStaff = null,
                )

                AdminSection.CREATE_STAFF -> AdminCreateStaffTab(
                    states = states,
                    boards = boards,
                    colleges = colleges,
                    branches = branches,
                    isBusy = isBusy,
                    onCreateStaff = viewModel::createStaffAccountViaBackend,
                )

                AdminSection.STAFF_PERMISSIONS -> AdminStaffPermissionsTab(
                    staffUsers = users.filter { it.parsedRole == UserRole.STAFF },
                    assignments = staffAssignments,
                    branches = branches,
                    onSavePermissions = viewModel::saveStaffScope,
                )

                AdminSection.STATES -> AdminStatesTab(states = states, onAddState = viewModel::addState)
                AdminSection.BOARDS -> AdminBoardsTab(states = states, boards = boards, onAddBoard = viewModel::addBoard)
                AdminSection.COLLEGES -> AdminCollegesTab(states = states, boards = boards, colleges = colleges, onAddCollege = viewModel::addCollege)
                AdminSection.BRANCHES -> AdminBranchesTab(branches = branches, onAddBranch = viewModel::addBranch)
                AdminSection.SEMESTERS -> AdminSemestersTab(semesters = semesters, onAddSemester = viewModel::addSemester)
                AdminSection.SUBJECTS -> AdminSubjectsTab(branches = branches, boards = boards, subjects = subjects, onAddSubject = viewModel::addSubject)
                AdminSection.NOTIFICATIONS -> AdminNotificationsTab(branches = branches, notifications = notifications, onBroadcast = viewModel::broadcastNotification)
                AdminSection.AUDIT_LOGS -> AdminAuditLogsTab(logs = auditLogs)
                AdminSection.SETTINGS -> AdminSettingsTab(
                    config = appConfig,
                    driveStatus = driveStatus,
                    isBusy = isBusy,
                    onConnectAdminDrive = { targetEmail ->
                        viewModel.requestAdminDriveConnectUrl(targetEmail) { authUrl ->
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl))
                            context.startActivity(intent)
                        }
                    },
                    onVerifyAdminDrive = viewModel::verifyAdminDriveConnection,
                    onSave = viewModel::saveAppSettings,
                )
            }
        }
    }

    rejectingMaterial?.let { mat ->
        var reason by remember(mat.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectingMaterial = null },
            title = { Text("Reject Submission") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Reason for rejecting '${mat.title}':")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rejectMaterial(mat, reason)
                        rejectingMaterial = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Reject") }
            },
            dismissButton = {
                TextButton(
                    onClick = { rejectingMaterial = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AdminStatCard(
    label: String,
    value: String,
    sublabel: String,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(sublabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminMaterialsTab(
    title: String,
    materials: List<StudyMaterial>,
    onRead: (StudyMaterial) -> Unit,
    onApprove: ((StudyMaterial) -> Unit)?,
    onReject: ((StudyMaterial) -> Unit)?,
    onArchive: ((StudyMaterial) -> Unit)?,
    onDelete: (StudyMaterial) -> Unit,
) {
    ResponsiveScreenContainer(maxContentWidth = 920.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text(title, style = MaterialTheme.typography.titleMedium) }
            if (materials.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Queue Empty",
                        subtitle = "No documents in this section.",
                    )
                }
            } else {
                items(materials, key = { it.id }) { mat ->
                    AdminMaterialCard(
                        material = mat,
                        onRead = { onRead(mat) },
                        onApprove = if (onApprove != null && mat.parsedStatus != MaterialStatus.PUBLISHED) ({ onApprove(mat) }) else null,
                        onReject = if (onReject != null && mat.parsedStatus == MaterialStatus.PENDING) ({ onReject(mat) }) else null,
                        onArchive = if (onArchive != null && mat.parsedStatus == MaterialStatus.PUBLISHED) ({ onArchive(mat) }) else null,
                        onDelete = { onDelete(mat) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminMaterialCard(
    material: StudyMaterial,
    onRead: () -> Unit,
    onApprove: (() -> Unit)?,
    onReject: (() -> Unit)?,
    onArchive: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(material.parsedStatus)
                CategoryPill(material.parsedCategory.shortLabel)
                ScopePill("SEM ${material.semester}")
            }
            Text(material.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                text = "${material.subjectName} • ${material.branchName} • ${FormatUtils.formatDate(material.uploadedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRead, modifier = Modifier.heightIn(min = 48.dp)) { Text("Review") }
                if (onApprove != null) {
                    Button(onClick = onApprove, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Approve")
                    }
                }
                if (onReject != null) {
                    OutlinedButton(onClick = onReject, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject")
                    }
                }
                if (onArchive != null) {
                    OutlinedButton(onClick = onArchive, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Archive")
                    }
                }
                TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
