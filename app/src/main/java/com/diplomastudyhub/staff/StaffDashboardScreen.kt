package com.diplomastudyhub.staff

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.diplomastudyhub.authentication.CatalogDropdownSelector
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.model.VisibilityScope
import com.diplomastudyhub.core.ui.CategoryPill
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.ErrorRetryCard
import com.diplomastudyhub.core.ui.ResponsiveCardGrid
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ScopePill
import com.diplomastudyhub.core.ui.SkeletonMaterialList
import com.diplomastudyhub.core.ui.StatusBadge
import com.diplomastudyhub.core.util.FormatUtils
import com.diplomastudyhub.core.util.UiState
import com.example.R
import kotlinx.coroutines.launch

enum class StaffSection(val label: String) {
    OVERVIEW("Overview"),
    UPLOAD("Upload Material"),
    MY_UPLOADS("My Uploads"),
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    ACTIVITY("Activity"),
    PROFILE("Staff Profile"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StaffDashboardScreen(
    user: UserProfile,
    viewModel: StaffViewModel,
    adminDriveEmail: String,
    maxUploadSizeMb: Int,
    onOpenMaterialPdf: (StudyMaterial) -> Unit,
    onBackToStudentHub: () -> Unit,
    onSignOut: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
) {
    BackHandler(onBack = onBackToStudentHub)

    var activeSection by rememberSaveable { mutableStateOf(StaffSection.OVERVIEW) }
    var editingMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val uploadsState by viewModel.myUploadsState.collectAsStateWithLifecycle()
    val assignment by viewModel.assignment.collectAsStateWithLifecycle()
    val states by viewModel.states.collectAsStateWithLifecycle()
    val boards by viewModel.boards.collectAsStateWithLifecycle()
    val colleges by viewModel.colleges.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val isUploading by viewModel.isUploading.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    val allUploads = (uploadsState as? UiState.Success)?.data.orEmpty()
    val pendingUploads = remember(allUploads) { allUploads.filter { it.parsedStatus == MaterialStatus.PENDING } }
    val approvedUploads = remember(allUploads) { allUploads.filter { it.parsedStatus == MaterialStatus.PUBLISHED } }
    val rejectedUploads = remember(allUploads) { allUploads.filter { it.parsedStatus == MaterialStatus.REJECTED } }

    // Filter branches strictly to assigned Staff scope (Super Admin sees all branches)
    val allowedBranches = remember(branches, assignment, user.role) {
        if (user.parsedRole == UserRole.SUPER_ADMIN || assignment == null || assignment!!.branchIds.isEmpty()) {
            branches
        } else {
            branches.filter { it.id in assignment!!.branchIds }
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
                            text = "Staff Portal",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = user.displayName,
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
                        modifier = Modifier.testTag("staff_check_updates_button"),
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = "Check for test updates")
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
                items(StaffSection.entries) { sec ->
                    FilterChip(
                        selected = activeSection == sec,
                        onClick = { activeSection = sec },
                        label = { Text(sec.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("staff_tab_${sec.name.lowercase()}"),
                    )
                }
            }

            when (activeSection) {
                StaffSection.OVERVIEW -> {
                    val staffKpis = listOf(
                        Triple("Total Uploads", allUploads.size.toString(), Icons.Filled.PictureAsPdf),
                        Triple("Pending Review", pendingUploads.size.toString(), Icons.Filled.HourglassTop),
                        Triple("Approved", approvedUploads.size.toString(), Icons.Filled.CheckCircle),
                        Triple("Rejected", rejectedUploads.size.toString(), Icons.Filled.ReportProblem),
                    )
                    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = metrics.horizontalPadding,
                                end = metrics.horizontalPadding,
                                top = 12.dp,
                                bottom = 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            item {
                                ResponsiveCardGrid(
                                    items = staffKpis,
                                    columns = metrics.kpiColumns,
                                ) { (label, value, icon), cardModifier ->
                                    StaffKpiCard(label, value, icon, cardModifier)
                                }
                            }

                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "Submit New Educational PDF",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            text = "All Staff & Admin files upload through the backend directly into the Super Admin's Google Drive ($adminDriveEmail) and enter review (PENDING).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        )
                                        Button(
                                            onClick = { activeSection = StaffSection.UPLOAD },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("staff_start_upload_button"),
                                        ) {
                                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Upload PDF Material")
                                        }
                                    }
                                }
                            }

                        item {
                            Text("Recent Submissions", style = MaterialTheme.typography.titleMedium)
                        }

                        when (uploadsState) {
                            is UiState.Loading -> item { SkeletonMaterialList(2) }
                            is UiState.Error -> item { ErrorRetryCard((uploadsState as UiState.Error).message, onRetry = {}) }
                            is UiState.Success -> {
                                if (allUploads.isEmpty()) {
                                    item {
                                        EmptyStateCard(
                                            title = "No Uploads Yet",
                                            subtitle = "Upload study notes, previous question papers, or lab manuals for your assigned branches.",
                                            actionLabel = "Upload Material",
                                            onAction = { activeSection = StaffSection.UPLOAD },
                                        )
                                    }
                                } else {
                                    items(allUploads.take(5), key = { it.id }) { mat ->
                                        StaffMaterialRow(
                                            material = mat,
                                            onRead = { onOpenMaterialPdf(mat) },
                                            onEdit = if (mat.parsedStatus == MaterialStatus.PENDING || mat.parsedStatus == MaterialStatus.REJECTED) {
                                                { editingMaterial = mat }
                                            } else null,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }

                StaffSection.UPLOAD -> {
                    StaffUploadForm(
                        user = user,
                        adminDriveEmail = adminDriveEmail,
                        states = states,
                        boards = boards,
                        colleges = colleges,
                        allowedBranches = allowedBranches,
                        subjects = subjects,
                        isUploading = isUploading,
                        maxUploadSizeMb = maxUploadSizeMb,
                        viewModel = viewModel,
                        onUploadSubmitted = { activeSection = StaffSection.PENDING },
                    )
                }

                StaffSection.MY_UPLOADS -> StaffMaterialsListSection(
                    items = allUploads,
                    emptyTitle = "No Submissions Yet",
                    emptySubtitle = "Documents you submit will appear here with live approval status.",
                    onRead = onOpenMaterialPdf,
                    onEdit = { editingMaterial = it },
                )

                StaffSection.PENDING -> StaffMaterialsListSection(
                    items = pendingUploads,
                    emptyTitle = "No Pending Approvals",
                    emptySubtitle = "All your submitted documents have been reviewed.",
                    onRead = onOpenMaterialPdf,
                    onEdit = { editingMaterial = it },
                )

                StaffSection.APPROVED -> StaffMaterialsListSection(
                    items = approvedUploads,
                    emptyTitle = "No Approved Documents Yet",
                    emptySubtitle = "Once Super Admin approves your submission, it becomes live for students.",
                    onRead = onOpenMaterialPdf,
                    onEdit = null,
                )

                StaffSection.REJECTED -> StaffMaterialsListSection(
                    items = rejectedUploads,
                    emptyTitle = "No Rejected Documents",
                    emptySubtitle = "If a document needs revision, feedback and resubmit controls appear here.",
                    onRead = onOpenMaterialPdf,
                    onEdit = { editingMaterial = it },
                )

                StaffSection.ACTIVITY -> {
                    ResponsiveScreenContainer(maxContentWidth = 840.dp) { metrics ->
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
                            item {
                                Text("Submission Activity History", style = MaterialTheme.typography.titleMedium)
                            }
                            if (allUploads.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        title = "No Activity Yet",
                                        subtitle = "Your submission and moderation timeline will appear here.",
                                    )
                                }
                            } else {
                                items(allUploads, key = { "act_${it.id}" }) { mat ->
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(mat.title, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = "Status: ${mat.parsedStatus.displayLabel} • ${FormatUtils.formatDateTime(mat.updatedAt ?: mat.uploadedAt)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                if (mat.rejectionReason.isNotBlank()) {
                                                    Text(
                                                        text = "Admin Note: ${mat.rejectionReason}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.error,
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

                StaffSection.PROFILE -> {
                    ResponsiveScreenContainer(maxContentWidth = 680.dp) { metrics ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    start = metrics.horizontalPadding,
                                    end = metrics.horizontalPadding,
                                    top = 12.dp,
                                    bottom = 24.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(user.displayName, style = MaterialTheme.typography.titleLarge)
                                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    ScopePill("ROLE: ${user.parsedRole.displayLabel.uppercase()}")
                                    Text(
                                        text = "Assigned Branches: " + (
                                            assignment?.branchIds?.takeIf { it.isNotEmpty() }?.joinToString(", ")
                                                ?: if (user.parsedRole == UserRole.SUPER_ADMIN) "All Branches (Super Admin)" else "All Assigned"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = "Permissions are managed strictly by Super Admin and verified server-side. Staff cannot self-approve uploads or modify permissions.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.sign_out))
                            }
                        }
                    }
                }
            }
        }
    }

    editingMaterial?.let { mat ->
        var editTitle by remember(mat.id) { mutableStateOf(mat.title) }
        var editDesc by remember(mat.id) { mutableStateOf(mat.description) }
        var editCat by remember(mat.id) { mutableStateOf(mat.parsedCategory) }

        AlertDialog(
            onDismissRequest = { editingMaterial = null },
            title = { Text("Edit & Resubmit Material") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Document Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text("Description") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CatalogDropdownSelector(
                        label = "Category",
                        selectedLabel = editCat.displayLabel,
                        options = MaterialCategory.entries.map { it.name to it.displayLabel },
                        onSelect = { editCat = MaterialCategory.fromRaw(it) },
                        testTag = "staff_edit_category",
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resubmitOwnMaterial(user, mat, editTitle, editDesc, editCat)
                        editingMaterial = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Resubmit as PENDING") }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingMaterial = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffUploadForm(
    user: UserProfile,
    adminDriveEmail: String,
    states: List<com.diplomastudyhub.core.model.StateEntity>,
    boards: List<com.diplomastudyhub.core.model.BoardEntity>,
    colleges: List<com.diplomastudyhub.core.model.CollegeEntity>,
    allowedBranches: List<com.diplomastudyhub.core.model.BranchEntity>,
    subjects: List<com.diplomastudyhub.core.model.SubjectEntity>,
    isUploading: Boolean,
    maxUploadSizeMb: Int,
    viewModel: StaffViewModel,
    onUploadSubmitted: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPdf by remember { mutableStateOf<SelectedPdfMeta?>(null) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedStateId by remember { mutableStateOf("") }
    var selectedBoardId by remember { mutableStateOf("") }
    var selectedCollegeId by remember { mutableStateOf("") }
    var visibilityScope by remember { mutableStateOf(VisibilityScope.BOARD) }
    var selectedBranchId by remember(allowedBranches) { mutableStateOf(allowedBranches.firstOrNull()?.id.orEmpty()) }
    var selectedSemester by remember { mutableIntStateOf(3) }
    var selectedSubjectId by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MaterialCategory.NOTES) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                selectedPdf = viewModel.inspectSelectedPdf(context, uri)
            }
        }
    }

    val filteredBoards = remember(boards, selectedStateId) {
        boards.filter { selectedStateId.isBlank() || it.stateId == selectedStateId }
    }
    val filteredColleges = remember(colleges, selectedBoardId) {
        colleges.filter { selectedBoardId.isBlank() || it.boardId == selectedBoardId }
    }
    val filteredSubjects = remember(subjects, selectedBranchId, selectedSemester) {
        subjects.filter { it.branchId == selectedBranchId && it.semester == selectedSemester }
    }

    ResponsiveScreenContainer(maxContentWidth = 680.dp) { metrics ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 12.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Upload Study Material (PDF)", style = MaterialTheme.typography.titleLarge)
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Central Storage: Admin Google Drive ($adminDriveEmail). Only PDF files up to ${maxUploadSizeMb} MB are accepted; personal staff drives are never used.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }

            OutlinedButton(
                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("staff_select_pdf_button"),
            ) {
                Icon(Icons.Filled.AttachFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = selectedPdf?.let { "${it.fileName} (${FormatUtils.formatFileSize(it.sizeBytes)})" }
                        ?: "1. Select PDF Document",
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("2. Document Title *") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("staff_upload_title_input"),
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("3. Description / Syllabus Topics") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )

        CatalogDropdownSelector(
            label = "Visibility Scope",
            selectedLabel = visibilityScope.displayLabel,
            options = VisibilityScope.entries.map { it.name to it.displayLabel },
            onSelect = { visibilityScope = VisibilityScope.fromRaw(it) },
            testTag = "staff_upload_scope",
        )

        if (visibilityScope != VisibilityScope.NATIONAL) {
            CatalogDropdownSelector(
                label = "4. State / Union Territory",
                selectedLabel = states.firstOrNull { it.id == selectedStateId }?.name ?: "Select State/UT",
                options = states.map { it.id to it.name },
                onSelect = { selectedStateId = it; selectedBoardId = ""; selectedCollegeId = "" },
                testTag = "staff_upload_state",
            )
        }

        if (visibilityScope == VisibilityScope.BOARD || visibilityScope == VisibilityScope.COLLEGE) {
            CatalogDropdownSelector(
                label = "5. Diploma Education Board",
                selectedLabel = filteredBoards.firstOrNull { it.id == selectedBoardId }?.name ?: "Select Board",
                options = filteredBoards.map { it.id to "${it.shortCode} — ${it.name}" },
                onSelect = { selectedBoardId = it; selectedCollegeId = "" },
                testTag = "staff_upload_board",
            )
        }

        if (visibilityScope == VisibilityScope.COLLEGE) {
            CatalogDropdownSelector(
                label = "6. College",
                selectedLabel = filteredColleges.firstOrNull { it.id == selectedCollegeId }?.name ?: "Select College",
                options = filteredColleges.map { it.id to it.name },
                onSelect = { selectedCollegeId = it },
                testTag = "staff_upload_college",
            )
        }

        CatalogDropdownSelector(
            label = "7. Assigned Branch *",
            selectedLabel = allowedBranches.firstOrNull { it.id == selectedBranchId }?.name ?: "Select Assigned Branch",
            options = allowedBranches.map { it.id to "${it.shortCode} — ${it.name}" },
            onSelect = { selectedBranchId = it; selectedSubjectId = "" },
            testTag = "staff_upload_branch",
        )

        Text("8. Semester *", style = MaterialTheme.typography.labelMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (1..6).forEach { sem ->
                FilterChip(
                    selected = selectedSemester == sem,
                    onClick = { selectedSemester = sem; selectedSubjectId = "" },
                    label = { Text("Sem $sem") },
                )
            }
        }

        CatalogDropdownSelector(
            label = "9. Subject *",
            selectedLabel = filteredSubjects.firstOrNull { it.id == selectedSubjectId }?.let { "${it.code} — ${it.name}" }
                ?: if (filteredSubjects.isEmpty()) "No subjects for branch/sem (Add in Admin)" else "Select Subject",
            options = filteredSubjects.map { it.id to "${it.code} — ${it.name}" },
            onSelect = { selectedSubjectId = it },
            testTag = "staff_upload_subject",
        )

        CatalogDropdownSelector(
            label = "10. Material Category *",
            selectedLabel = selectedCategory.displayLabel,
            options = MaterialCategory.entries.map { it.name to it.displayLabel },
            onSelect = { selectedCategory = MaterialCategory.fromRaw(it) },
            testTag = "staff_upload_category",
        )

        Button(
            onClick = {
                val stateObj = states.firstOrNull { it.id == selectedStateId }
                val boardObj = filteredBoards.firstOrNull { it.id == selectedBoardId }
                val collegeObj = filteredColleges.firstOrNull { it.id == selectedCollegeId }
                val branchObj = allowedBranches.firstOrNull { it.id == selectedBranchId }
                val subjectObj = filteredSubjects.firstOrNull { it.id == selectedSubjectId }
                viewModel.submitMaterialUpload(
                    user = user,
                    selectedPdf = selectedPdf,
                    title = title,
                    description = description,
                    stateId = selectedStateId,
                    stateName = stateObj?.name.orEmpty(),
                    boardId = selectedBoardId,
                    boardName = boardObj?.shortCode.orEmpty(),
                    collegeId = selectedCollegeId,
                    collegeName = collegeObj?.name.orEmpty(),
                    visibilityScope = visibilityScope,
                    branchId = selectedBranchId,
                    branchName = branchObj?.name.orEmpty(),
                    semester = selectedSemester,
                    subjectId = selectedSubjectId,
                    subjectName = subjectObj?.name.orEmpty(),
                    subjectCode = subjectObj?.code.orEmpty(),
                    category = selectedCategory,
                    adminDriveEmail = adminDriveEmail,
                    maxUploadSizeMb = maxUploadSizeMb,
                    onComplete = {
                        selectedPdf = null
                        title = ""
                        description = ""
                        onUploadSubmitted()
                    },
                )
            },
            enabled = !isUploading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("staff_submit_upload_button"),
        ) {
            if (isUploading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(10.dp))
                Text("Uploading via Secure Backend...")
            } else {
                Icon(Icons.Filled.CloudUpload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (user.parsedRole == UserRole.SUPER_ADMIN) "Upload & Publish PDF" else "Upload & Submit for Approval")
            }
        }
        }
    }
}

@Composable
private fun StaffKpiCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StaffMaterialsListSection(
    items: List<StudyMaterial>,
    emptyTitle: String,
    emptySubtitle: String,
    onRead: (StudyMaterial) -> Unit,
    onEdit: ((StudyMaterial) -> Unit)?,
) {
    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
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
            if (items.isEmpty()) {
                item { EmptyStateCard(title = emptyTitle, subtitle = emptySubtitle) }
            } else {
                items(items, key = { it.id }) { mat ->
                    StaffMaterialRow(
                        material = mat,
                        onRead = { onRead(mat) },
                        onEdit = if (onEdit != null && (mat.parsedStatus == MaterialStatus.PENDING || mat.parsedStatus == MaterialStatus.REJECTED)) {
                            { onEdit(mat) }
                        } else null,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffMaterialRow(
    material: StudyMaterial,
    onRead: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusBadge(material.parsedStatus)
                CategoryPill(material.parsedCategory.shortLabel)
                ScopePill("SEM ${material.semester}")
            }
            Text(material.title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${material.subjectName} • ${material.branchName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (material.rejectionReason.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Rejection feedback: ${material.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRead,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Preview PDF")
                }
                if (onEdit != null) {
                    Button(
                        onClick = onEdit,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit / Resubmit")
                    }
                }
            }
        }
    }
}
