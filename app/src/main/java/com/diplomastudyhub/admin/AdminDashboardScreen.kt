package com.diplomastudyhub.admin

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diplomastudyhub.core.model.DocumentFormat
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.theme.AccentPalette
import com.diplomastudyhub.core.theme.AmberScale
import com.diplomastudyhub.core.theme.CyanScale
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.theme.RoseScale
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.core.theme.VioletScale
import com.diplomastudyhub.core.ui.CategoryPill
import com.diplomastudyhub.core.ui.ColorfulPillTabs
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.core.ui.GradientHeroCard
import com.diplomastudyhub.core.ui.ResponsiveCardGrid
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ScopePill
import com.diplomastudyhub.core.ui.StatusBadge
import com.diplomastudyhub.core.util.FormatUtils
import com.diplomastudyhub.staff.StaffUploadForm
import com.diplomastudyhub.staff.StaffViewModel
import com.example.R
import kotlinx.coroutines.launch

enum class AdminSection(val label: String) {
    OVERVIEW("Dashboard"),
    ANALYTICS("Analytics"),
    PENDING_APPROVALS("Pending"),
    DIRECT_PUBLISH("Direct Publish"),
    ALL_MATERIALS("Materials"),
    PUBLISHED_MATERIALS("Published"),
    REJECTED_MATERIALS("Rejected"),
    STUDENTS("Students"),
    STAFF("Staff"),
    CREATE_STAFF("Add Staff"),
    STAFF_PERMISSIONS("Permissions"),
    CATEGORIES("Categories"),
    COLLEGES("Institutions"),
    BRANCHES("Branches"),
    SEMESTERS("Semesters"),
    SUBJECTS("Subjects"),
    NOTIFICATIONS("Alerts"),
    AUDIT_LOGS("Audit"),
    SETTINGS("Settings"),
}

private data class AdminKpiItem(
    val label: String,
    val value: String,
    val sublabel: String,
    val gradient: List<Color>,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    adminUser: UserProfile,
    viewModel: AdminViewModel,
    onOpenMaterialPdf: (StudyMaterial) -> Unit,
    onOpenDirectUpload: () -> Unit = {},
    onBackToStudentHub: (() -> Unit)? = null,
    onCheckForUpdates: () -> Unit = {},
    staffViewModel: StaffViewModel? = null,
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.AURORA,
    onThemeChange: (ThemePreference) -> Unit = {},
    onAccentPaletteChange: (AccentPalette) -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    val gradients = LocalDesignGradients.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeSection by rememberSaveable { mutableStateOf(AdminSection.OVERVIEW) }
    var rejectingMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    val snackbarHostState = remember { SnackbarHostState() }

    val handleBack: () -> Unit = {
        if (activeSection != AdminSection.OVERVIEW) {
            activeSection = AdminSection.OVERVIEW
        } else if (onBackToStudentHub != null) {
            onBackToStudentHub()
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackPressMs <= 2000L) {
                (context as? Activity)?.finish()
            } else {
                lastBackPressMs = now
                scope.launch { snackbarHostState.showSnackbar("Press back again to exit") }
            }
        }
    }
    BackHandler(onBack = handleBack)

    val stats by viewModel.overviewStats.collectAsStateWithLifecycle()
    val analyticsSnapshot by viewModel.analyticsSnapshot.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val states by viewModel.states.collectAsStateWithLifecycle()
    val boards by viewModel.boards.collectAsStateWithLifecycle()
    val colleges by viewModel.colleges.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val semesters by viewModel.semesters.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val materials by viewModel.materials.collectAsStateWithLifecycle()
    val staffAssignments by viewModel.staffAssignments.collectAsStateWithLifecycle()
    val staffInvites by viewModel.staffInvites.collectAsStateWithLifecycle()
    val gmailVerificationState by viewModel.gmailVerificationState.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val driveStatus by viewModel.driveStatus.collectAsStateWithLifecycle()
    val autoSetupState by viewModel.autoSetupState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val isMessageError by viewModel.isMessageError.collectAsStateWithLifecycle()
    val approvedStaffInvites = remember(staffInvites) {
        staffInvites.filter { it.parsedStatus == com.diplomastudyhub.core.model.StaffInviteStatus.APPROVED }
    }
    val categoryOptions = remember(categories) {
        val map = linkedMapOf<String, String>()
        MaterialCategory.entries.forEach { map[it.name] = it.displayLabel }
        categories.forEach { cat ->
            val key = cat.code.ifBlank { cat.name }.uppercase()
            if (key !in map) map[key] = cat.name
        }
        map.entries.map { it.key to it.value }
    }

    var pendingSaveAsCsvContent by remember { mutableStateOf<String?>(null) }
    val saveCsvAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingSaveAsCsvContent
        pendingSaveAsCsvContent = null
        if (uri != null && content != null) {
            AdminReportExporter.writeCsvToUri(context, uri, content)
                .onSuccess { viewModel.notifyReportStatus("CSV report saved successfully.") }
                .onFailure { err -> viewModel.notifyReportStatus(err.message ?: "Unable to save CSV report.", isError = true) }
        }
    }

    val downloadStudentsCsv: () -> Unit = {
        val csv = AdminReportExporter.buildStudentsCsv(analyticsSnapshot.students, branches, colleges)
        val fileName = AdminReportExporter.buildTimestampedFileName("students_report")
        AdminReportExporter.saveCsvToDownloads(context, fileName, csv)
            .onSuccess { savedPath -> viewModel.notifyReportStatus("Saved $savedPath") }
            .onFailure { err -> viewModel.notifyReportStatus(err.message ?: "Export failed.", isError = true) }
    }
    val downloadSummaryCsv: () -> Unit = {
        val csv = AdminReportExporter.buildAnalyticsSummaryCsv(analyticsSnapshot)
        val fileName = AdminReportExporter.buildTimestampedFileName("analytics_summary")
        AdminReportExporter.saveCsvToDownloads(context, fileName, csv)
            .onSuccess { savedPath -> viewModel.notifyReportStatus("Saved $savedPath") }
            .onFailure { err -> viewModel.notifyReportStatus(err.message ?: "Export failed.", isError = true) }
    }
    val downloadMaterialsCsv: () -> Unit = {
        val csv = AdminReportExporter.buildMaterialsCsv(materials)
        val fileName = AdminReportExporter.buildTimestampedFileName("materials_report")
        AdminReportExporter.saveCsvToDownloads(context, fileName, csv)
            .onSuccess { savedPath -> viewModel.notifyReportStatus("Saved $savedPath") }
            .onFailure { err -> viewModel.notifyReportStatus(err.message ?: "Export failed.", isError = true) }
    }
    val saveStudentsCsvAs: () -> Unit = {
        pendingSaveAsCsvContent = AdminReportExporter.buildStudentsCsv(analyticsSnapshot.students, branches, colleges)
        saveCsvAsLauncher.launch(AdminReportExporter.buildTimestampedFileName("students_report"))
    }

    LaunchedEffect(message) {
        if (message != null) {
            kotlinx.coroutines.delay(4_500L)
            viewModel.consumeMessage()
        }
    }

    val adminTabItems = remember(stats.pendingUploads) {
        AdminSection.entries.map { section ->
            val badgeCount = if (section == AdminSection.PENDING_APPROVALS && stats.pendingUploads > 0) {
                " (${stats.pendingUploads})"
            } else ""
            "${section.label}$badgeCount" to "admin_tab_${section.name.lowercase()}"
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Super Admin",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            androidx.compose.material3.Surface(
                                color = VioletScale.S500.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = "GOVERNANCE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VioletScale.S600,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = "${adminUser.email} • Review, Approve & Direct Publish",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    if (activeSection != AdminSection.OVERVIEW || onBackToStudentHub != null) {
                        IconButton(onClick = handleBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                        }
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
                        onClick = {
                            if (staffViewModel != null) activeSection = AdminSection.DIRECT_PUBLISH
                            else onOpenDirectUpload()
                        },
                        modifier = Modifier.testTag("admin_direct_upload_button"),
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = "Direct Publish Document")
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("admin_topbar_sign_out"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = stringResource(R.string.sign_out))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(gradients.surfaceGlow)
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            ColorfulPillTabs(
                items = adminTabItems,
                selectedIndex = AdminSection.entries.indexOf(activeSection),
                onSelect = { idx -> activeSection = AdminSection.entries[idx] },
            )

            message?.let { statusText ->
                androidx.compose.material3.Surface(
                    color = if (isMessageError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        EmeraldScale.S500.copy(alpha = 0.16f)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("admin_status_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isMessageError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = viewModel::consumeMessage,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss message",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            when (activeSection) {
                AdminSection.OVERVIEW -> {
                    val staffSublabel = if (stats.pendingStaffInvites > 0) {
                        "Active: ${stats.activeStaff} • Invited: ${stats.pendingStaffInvites}"
                    } else {
                        "Active: ${stats.activeStaff}"
                    }
                    val overviewStatCards = listOf(
                        AdminKpiItem("Students", stats.totalStudents.toString(), "Active: ${stats.activeStudents}", listOf(IndigoScale.S600, CyanScale.S500)),
                        AdminKpiItem("Staff", stats.totalStaff.toString(), staffSublabel, listOf(VioletScale.S600, RoseScale.S500)),
                        AdminKpiItem("Published", stats.publishedMaterials.toString(), "Total: ${stats.totalMaterials}", listOf(EmeraldScale.S600, CyanScale.S500)),
                        AdminKpiItem("Pending", stats.pendingUploads.toString(), "Awaiting review", listOf(AmberScale.S600, RoseScale.S500)),
                    )
                    ResponsiveScreenContainer(maxContentWidth = 920.dp) { metrics ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = metrics.horizontalPadding,
                                end = metrics.horizontalPadding,
                                top = 10.dp,
                                bottom = 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                ResponsiveCardGrid(
                                    items = overviewStatCards,
                                    columns = metrics.kpiColumns,
                                ) { item, cardModifier ->
                                    AdminStatCard(item, cardModifier)
                                }
                            }

                            item {
                                GlassSurfaceCard(contentPadding = 16.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Analytics & Student Reports",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            ScopePill("${analyticsSnapshot.activeTodayStudents} ACTIVE TODAY")
                                        }
                                        Text(
                                            text = "Reading: ${AdminReportExporter.formatDurationMinutes(analyticsSnapshot.totalReadingMinutes)} • Active Time: ${AdminReportExporter.formatDurationMinutes(analyticsSnapshot.totalActiveMinutes)} • Docs Read: ${analyticsSnapshot.totalDocumentsRead}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            GradientButton(
                                                text = "Open Analytics",
                                                icon = Icons.Filled.Analytics,
                                                onClick = { activeSection = AdminSection.ANALYTICS },
                                                modifier = Modifier.testTag("admin_dashboard_open_analytics"),
                                            )
                                            OutlinedButton(
                                                onClick = downloadStudentsCsv,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Students CSV")
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                GlassSurfaceCard(contentPadding = 16.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Security,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(
                                                    text = "Staff Branch Upload Rule",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            ScopePill("BRANCH LOCK")
                                        }
                                        Text(
                                            text = "Default: Staff upload only to registered branch(es). Restricted: ${analyticsSnapshot.branchRestrictedStaffCount} • Any-Branch Enabled: ${analyticsSnapshot.anyBranchStaffCount}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            OutlinedButton(
                                                onClick = { activeSection = AdminSection.STAFF_PERMISSIONS },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_manage_branch_rule_button"),
                                            ) {
                                                Text("Manage Staff Branch Toggles")
                                            }
                                            OutlinedButton(
                                                onClick = { activeSection = AdminSection.CREATE_STAFF },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                Text("Add Staff")
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                val targetAdminEmail = appConfig.adminDriveEmail.ifBlank { adminUser.email }
                                val isAppsScriptLinked = com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.isAppsScriptUrl(
                                    appConfig.backendBaseUrl
                                )
                                val statusPill = when {
                                    autoSetupState.isRunning -> "AUTO-SETUP..."
                                    autoSetupState.errorMessage != null -> "RETRY SETUP"
                                    isAppsScriptLinked -> "PERSONAL DRIVE"
                                    else -> "AUTO-SETUP READY"
                                }
                                GlassSurfaceCard(
                                    contentPadding = 16.dp,
                                    modifier = Modifier.testTag("admin_auto_setup_card"),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Auto-Setup & Cloud Storage",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            ScopePill(statusPill)
                                        }
                                        Text(
                                            text = if (autoSetupState.isRunning) {
                                                autoSetupState.summary
                                            } else if (isAppsScriptLinked) {
                                                "Personal Google Drive ($targetAdminEmail) active • ${branches.size} Branches • ${semesters.size} Semesters • ${subjects.size} Subjects • ${categories.size} Categories"
                                            } else {
                                                "Built-in Cloud Storage active (zero console setup) • ${branches.size} Branches • ${semesters.size} Semesters • ${subjects.size} Subjects • ${categories.size} Categories"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            OutlinedButton(
                                                onClick = viewModel::runAutoSetupNow,
                                                enabled = !isBusy && !autoSetupState.isRunning,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_auto_setup_button"),
                                            ) {
                                                Text(if (autoSetupState.isRunning) "Setting up..." else "Run Auto-Setup")
                                            }
                                            OutlinedButton(
                                                onClick = { activeSection = AdminSection.SETTINGS },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                Text("Storage Settings")
                                            }
                                        }
                                    }
                                }
                            }

                            if (branches.isEmpty() && !autoSetupState.isRunning) {
                                item {
                                    GradientHeroCard(shape = RoundedCornerShape(20.dp)) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = "Finish Starter Catalog Setup",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                            )
                                            Text(
                                                text = "Automatically populate branches, semesters, subjects, and categories.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.88f),
                                            )
                                            GradientButton(
                                                text = "Run Auto-Setup",
                                                icon = Icons.Filled.AutoFixHigh,
                                                isLoading = isBusy,
                                                loadingText = "Setting up...",
                                                enabled = !isBusy,
                                                onClick = viewModel::runAutoSetupNow,
                                                brush = Brush.horizontalGradient(listOf(Color(0xFF1E1B4B), Color(0xFF312E81))),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_bootstrap_catalog_button"),
                                            )
                                        }
                                    }
                                }
                            }

                            item {
                                Text("Recent Uploads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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

                AdminSection.ANALYTICS -> AdminAnalyticsScreen(
                    snapshot = analyticsSnapshot,
                    branches = branches,
                    colleges = colleges,
                    onDownloadStudentsCsv = downloadStudentsCsv,
                    onDownloadSummaryCsv = downloadSummaryCsv,
                    onDownloadMaterialsCsv = downloadMaterialsCsv,
                    onSaveStudentsCsvAs = saveStudentsCsvAs,
                )

                AdminSection.PENDING_APPROVALS -> AdminMaterialsTab(
                    title = "Pending Staff Reviews",
                    materials = materials.filter { it.parsedStatus == MaterialStatus.PENDING },
                    onRead = onOpenMaterialPdf,
                    onApprove = { viewModel.approveMaterial(it) },
                    onReject = { rejectingMaterial = it },
                    onArchive = null,
                    onDelete = { viewModel.deleteMaterial(it) },
                )

                AdminSection.DIRECT_PUBLISH -> {
                    if (staffViewModel != null) {
                        val isUploading by staffViewModel.isUploading.collectAsStateWithLifecycle()
                        val uploadStatus by staffViewModel.statusMessage.collectAsStateWithLifecycle()
                        LaunchedEffect(uploadStatus) {
                            uploadStatus?.let { msg ->
                                snackbarHostState.showSnackbar(msg)
                                staffViewModel.consumeMessage()
                            }
                        }
                        StaffUploadForm(
                            user = adminUser,
                            adminDriveEmail = DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                            colleges = colleges,
                            allowedBranches = branches,
                            semesters = semesters,
                            subjects = subjects,
                            categoryOptions = categoryOptions,
                            isUploading = isUploading,
                            maxUploadSizeMb = appConfig.maxUploadSizeMb,
                            viewModel = staffViewModel,
                            onUploadSubmitted = { activeSection = AdminSection.PUBLISHED_MATERIALS },
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                            GradientButton(
                                text = "Open Upload Form",
                                icon = Icons.Filled.UploadFile,
                                onClick = onOpenDirectUpload,
                            )
                        }
                    }
                }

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
                    onPromoteToStaff = { user ->
                        val initialBranches = if (user.branchId.isNotBlank()) listOf(user.branchId)
                        else branches.take(1).map { it.id }
                        viewModel.promoteToStaff(user, initialBranches)
                    },
                    showStudentTelemetry = true,
                    onDownloadStudentsCsv = downloadStudentsCsv,
                )

                AdminSection.STAFF -> AdminUsersTab(
                    title = "Staff",
                    users = users.filter { it.parsedRole == UserRole.STAFF },
                    branches = branches,
                    onToggleActive = viewModel::toggleUserActive,
                    onPromoteToStaff = null,
                    onDemoteToStudent = viewModel::demoteStaffToStudent,
                    pendingStaffInvites = approvedStaffInvites,
                    onRevokeInvite = viewModel::revokeStaffInvite,
                    staffAssignments = staffAssignments,
                )

                AdminSection.CREATE_STAFF -> AdminCreateStaffTab(
                    branches = branches,
                    staffInvites = staffInvites,
                    verificationState = gmailVerificationState,
                    isBusy = isBusy,
                    onEmailChanged = viewModel::resetGmailVerification,
                    onVerifyGmail = viewModel::verifyStaffCandidateGmail,
                    onGrantStaffAccess = viewModel::grantVerifiedStaffAccess,
                    onRevokeInvite = viewModel::revokeStaffInvite,
                )

                AdminSection.STAFF_PERMISSIONS -> AdminStaffPermissionsTab(
                    staffUsers = users.filter { it.parsedRole == UserRole.STAFF },
                    assignments = staffAssignments,
                    branches = branches,
                    onSavePermissions = viewModel::saveStaffScope,
                    pendingStaffInvites = approvedStaffInvites,
                    onUpdateInviteBranches = viewModel::updateStaffInviteBranches,
                )

                AdminSection.CATEGORIES -> AdminCategoriesTab(
                    categories = categories,
                    onAddCategory = viewModel::addCategory,
                    onDeleteCategory = viewModel::deleteCategory,
                )
                AdminSection.COLLEGES -> AdminCollegesTab(
                    states = states,
                    boards = boards,
                    colleges = colleges,
                    onAddCollege = viewModel::addCollege,
                    onDeleteCollege = viewModel::deleteCollege,
                    onDeleteAllColleges = viewModel::deleteAllColleges,
                )
                AdminSection.BRANCHES -> AdminBranchesTab(
                    branches = branches,
                    onAddBranch = viewModel::addBranch,
                    onDeleteBranch = viewModel::deleteBranch,
                )
                AdminSection.SEMESTERS -> AdminSemestersTab(
                    semesters = semesters,
                    onAddSemester = viewModel::addSemester,
                    onDeleteSemester = viewModel::deleteSemester,
                )
                AdminSection.SUBJECTS -> AdminSubjectsTab(
                    branches = branches,
                    boards = boards,
                    subjects = subjects,
                    semesters = semesters,
                    onAddSubject = viewModel::addSubject,
                    onDeleteSubject = viewModel::deleteSubject,
                )
                AdminSection.NOTIFICATIONS -> AdminNotificationsTab(
                    branches = branches,
                    notifications = notifications,
                    onBroadcast = viewModel::broadcastNotification,
                    onDeleteNotification = viewModel::deleteNotification,
                )
                AdminSection.AUDIT_LOGS -> AdminAuditLogsTab(logs = auditLogs)
                AdminSection.SETTINGS -> AdminSettingsTab(
                    config = appConfig,
                    driveStatus = driveStatus,
                    isBusy = isBusy,
                    onConnectAdminDrive = { targetEmail, currentBackendUrl ->
                        viewModel.requestAdminDriveConnectUrl(targetEmail, currentBackendUrl) { authUrl ->
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                        }
                    },
                    onVerifyAdminDrive = { currentBackendUrl ->
                        viewModel.verifyAdminDriveConnection(currentBackendUrl)
                    },
                    onTestBackend = { currentBackendUrl ->
                        viewModel.testBackendConnection(currentBackendUrl)
                    },
                    onRunAutoSetup = viewModel::runAutoSetupNow,
                    onSwitchToBuiltInCloud = viewModel::switchToBuiltInCloudAuto,
                    onSave = viewModel::saveAppSettings,
                    themePreference = themePreference,
                    accentPalette = accentPalette,
                    onThemeChange = onThemeChange,
                    onAccentPaletteChange = onAccentPaletteChange,
                    onSignOut = onSignOut,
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
    item: AdminKpiItem,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = item.gradient.first().copy(alpha = 0.35f),
                spotColor = item.gradient.last().copy(alpha = 0.35f),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(item.gradient))
            .padding(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            Text(
                text = item.sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
            )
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
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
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
    GlassSurfaceCard(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(material.parsedStatus)
                CategoryPill(material.categoryDisplayLabel)
                ScopePill(material.documentFormat.badge)
                ScopePill("SEM ${material.semester}")
            }
            Text(
                text = material.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${material.subjectName} • ${material.branchName} • ${FormatUtils.formatDate(material.uploadedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRead,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Review") }
                if (onApprove != null) {
                    GradientButton(
                        text = "Approve",
                        icon = Icons.Filled.Check,
                        onClick = onApprove,
                    )
                }
                if (onReject != null) {
                    OutlinedButton(
                        onClick = onReject,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject")
                    }
                }
                if (onArchive != null) {
                    OutlinedButton(
                        onClick = onArchive,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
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
