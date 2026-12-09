package com.diplomastudyhub.authentication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.ui.BrandLogoMark
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.core.ui.GradientHeroCard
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
    val gradients = LocalDesignGradients.current
    val branchOptions = remember(branches) {
        if (branches.isNotEmpty()) branches.map { it.id to "${it.shortCode} — ${it.name}" }
        else IndiaAcademicCatalogSeed.initialBranches.map { it.id to "${it.shortCode} — ${it.name}" }
    }
    val institutionOptions = remember(colleges) {
        colleges.map { it.id to it.name }
    }

    var displayName by remember(userProfile.displayName) { mutableStateOf(userProfile.displayName) }
    var selectedCollegeId by remember(userProfile.collegeId) { mutableStateOf(userProfile.collegeId) }
    var selectedBranchId by remember(userProfile.branchId) { mutableStateOf(userProfile.branchId) }
    var selectedSemester by remember(userProfile.semester) { mutableIntStateOf(userProfile.semester.coerceIn(1, 6)) }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradients.surfaceGlow)
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                GradientHeroCard(shape = RoundedCornerShape(22.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BrandLogoMark(size = 54.dp, cornerRadius = 16.dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Setup Profile",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = "Choose your branch and semester.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                    }
                }

                GlassSurfaceCard(contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input"),
                        )

                        if (institutionOptions.isNotEmpty()) {
                            CatalogDropdownSelector(
                                label = "Institution (Optional)",
                                selectedLabel = institutionOptions.firstOrNull { it.first == selectedCollegeId }?.second
                                    ?: "Select Institution",
                                options = institutionOptions,
                                onSelect = { selectedCollegeId = it },
                                testTag = "onboarding_college_dropdown",
                            )
                        }

                        CatalogDropdownSelector(
                            label = "Branch",
                            selectedLabel = branchOptions.firstOrNull { it.first == selectedBranchId }?.second
                                ?: "Select Branch",
                            options = branchOptions,
                            onSelect = { selectedBranchId = it },
                            testTag = "onboarding_branch_dropdown",
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Semester",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                        modifier = Modifier.testTag("onboarding_sem_$sem"),
                                    )
                                }
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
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

                Spacer(Modifier.height(2.dp))

                GradientButton(
                    text = "Continue",
                    onClick = {
                        onSavePreferences(
                            displayName,
                            "",
                            "",
                            selectedCollegeId,
                            selectedBranchId,
                            selectedSemester,
                        )
                    },
                    enabled = !isSaving,
                    isLoading = isSaving,
                    loadingText = "Saving...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_save_button"),
                )

                TextButton(
                    onClick = onSkip,
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_skip_button"),
                ) {
                    Text("Skip", textAlign = TextAlign.Center)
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
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { if (options.isNotEmpty()) expanded = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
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
                    tint = MaterialTheme.colorScheme.primary,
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
