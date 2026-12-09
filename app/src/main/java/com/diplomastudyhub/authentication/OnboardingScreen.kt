package com.diplomastudyhub.authentication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.util.IndiaAcademicCatalogSeed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    userProfile: UserProfile,
    states: List<StateEntity>,
    boards: List<BoardEntity>,
    colleges: List<CollegeEntity>,
    branches: List<BranchEntity>,
    isSaving: Boolean,
    errorMessage: String?,
    onSavePreferences: (
        displayName: String,
        stateId: String,
        boardId: String,
        collegeId: String,
        branchId: String,
        semester: Int,
    ) -> Unit,
    onSkip: () -> Unit,
) {
    // Fallback to authoritative India catalog names if Admin has not yet seeded Firestore collections
    val stateOptions = remember(states) {
        if (states.isNotEmpty()) states.map { it.id to it.name }
        else IndiaAcademicCatalogSeed.allStatesAndUTs.map { it.id to it.name }
    }
    val branchOptions = remember(branches) {
        if (branches.isNotEmpty()) branches.map { it.id to "${it.shortCode} — ${it.name}" }
        else IndiaAcademicCatalogSeed.initialBranches.map { it.id to "${it.shortCode} — ${it.name}" }
    }

    var displayName by remember(userProfile.displayName) { mutableStateOf(userProfile.displayName) }
    var selectedStateId by remember(userProfile.stateId) { mutableStateOf(userProfile.stateId) }
    var selectedBoardId by remember(userProfile.boardId) { mutableStateOf(userProfile.boardId) }
    var selectedCollegeId by remember(userProfile.collegeId) { mutableStateOf(userProfile.collegeId) }
    var selectedBranchId by remember(userProfile.branchId) { mutableStateOf(userProfile.branchId) }
    var selectedSemester by remember(userProfile.semester) { mutableIntStateOf(userProfile.semester.coerceIn(1, 6)) }

    val boardOptions = remember(boards, selectedStateId) {
        val source = if (boards.isNotEmpty()) {
            boards.filter { selectedStateId.isBlank() || it.stateId == selectedStateId }
                .map { it.id to "${it.shortCode} — ${it.name}" }
        } else {
            IndiaAcademicCatalogSeed.initialBoards
                .filter { selectedStateId.isBlank() || it.stateId == selectedStateId }
                .map { it.id to "${it.shortCode} — ${it.name}" }
        }
        source
    }

    val collegeOptions = remember(colleges, selectedBoardId, selectedStateId) {
        if (colleges.isNotEmpty()) {
            colleges.filter {
                (selectedBoardId.isBlank() || it.boardId == selectedBoardId) &&
                    (selectedStateId.isBlank() || it.stateId == selectedStateId)
            }.map { it.id to it.name }
        } else {
            IndiaAcademicCatalogSeed.initialColleges.filter {
                (selectedBoardId.isBlank() || it.boardId == selectedBoardId) &&
                    (selectedStateId.isBlank() || it.stateId == selectedStateId)
            }.map { it.id to it.name }
        }
    }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Text(
                    text = "Personalize Your Diploma Hub",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Select your State/UT, Diploma Education Board, Polytechnic College, Branch, and Semester. You can update these anytime from Profile.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Student Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_name_input"),
                )

                CatalogDropdownSelector(
                    label = "State / Union Territory (India)",
                    selectedLabel = stateOptions.firstOrNull { it.first == selectedStateId }?.second
                        ?: "Select State or UT",
                    options = stateOptions,
                    onSelect = { id ->
                        selectedStateId = id
                        selectedBoardId = ""
                        selectedCollegeId = ""
                    },
                    testTag = "onboarding_state_dropdown",
                )

                CatalogDropdownSelector(
                    label = "Diploma Education Board",
                    selectedLabel = boardOptions.firstOrNull { it.first == selectedBoardId }?.second
                        ?: if (boardOptions.isEmpty()) "All India / General Board" else "Select Education Board",
                    options = boardOptions,
                    onSelect = { id ->
                        selectedBoardId = id
                        selectedCollegeId = ""
                    },
                    testTag = "onboarding_board_dropdown",
                )

                CatalogDropdownSelector(
                    label = "Polytechnic / Diploma College (Optional)",
                    selectedLabel = collegeOptions.firstOrNull { it.first == selectedCollegeId }?.second
                        ?: "Select College (Optional)",
                    options = collegeOptions,
                    onSelect = { selectedCollegeId = it },
                    testTag = "onboarding_college_dropdown",
                )

                CatalogDropdownSelector(
                    label = "Engineering Branch",
                    selectedLabel = branchOptions.firstOrNull { it.first == selectedBranchId }?.second
                        ?: "Select Your Branch",
                    options = branchOptions,
                    onSelect = { selectedBranchId = it },
                    testTag = "onboarding_branch_dropdown",
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Current Semester",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (1..6).forEach { sem ->
                            FilterChip(
                                selected = selectedSemester == sem,
                                onClick = { selectedSemester = sem },
                                label = { Text("Sem $sem") },
                                leadingIcon = if (selectedSemester == sem) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                modifier = Modifier.testTag("onboarding_sem_$sem"),
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = {
                        onSavePreferences(
                            displayName,
                            selectedStateId,
                            selectedBoardId,
                            selectedCollegeId,
                            selectedBranchId,
                            selectedSemester,
                        )
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("onboarding_save_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text("Save & Enter Study Hub", textAlign = TextAlign.Center)
                    }
                }

                TextButton(
                    onClick = onSkip,
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_skip_button"),
                ) {
                    Text(
                        text = "Skip for now — browse All India materials",
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun CatalogDropdownSelector(
    label: String,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { if (options.isNotEmpty()) expanded = true },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag(testTag),
            ) {
                Text(
                    text = selectedLabel,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Open $label options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .heightIn(max = 320.dp),
            ) {
                options.forEach { (id, display) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = display,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        onClick = {
                            onSelect(id)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
