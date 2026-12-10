package com.diplomastudyhub.authentication

import android.app.Activity
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.ui.BrandLogoMark
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.core.ui.GradientHeroCard
import com.diplomastudyhub.core.util.IndiaAcademicCatalogSeed
import kotlinx.coroutines.launch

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
    onSaveDetailedProfile: (
        (
            displayName: String,
            mobileNumber: String,
            collegeId: String,
            collegeName: String,
            branchId: String,
            courseName: String,
            semester: Int,
        ) -> Unit
    )? = null,
    semesters: List<SemesterEntity> = emptyList(),
) {
    val gradients = LocalDesignGradients.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    BackHandler {
        val now = System.currentTimeMillis()
        if (now - lastBackPressMs <= 2000L) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressMs = now
            scope.launch {
                snackbarHostState.showSnackbar("Complete your profile or tap Skip. Press back again to exit.")
            }
        }
    }

    val branchOptions = remember(branches) {
        if (branches.isNotEmpty()) branches.map { it.id to "${it.shortCode} — ${it.name}" }
        else IndiaAcademicCatalogSeed.initialBranches.map { it.id to "${it.shortCode} — ${it.name}" }
    }
    val institutionOptions = remember(colleges) {
        listOf("" to "None / Enter manually") + colleges.map { it.id to it.name }
    }

    var displayName by remember(userProfile.displayName) { mutableStateOf(userProfile.displayName) }
    var mobileNumber by remember(userProfile.mobileNumber) { mutableStateOf(userProfile.mobileNumber) }
    var selectedCollegeId by remember(userProfile.collegeId) { mutableStateOf(userProfile.collegeId) }
    var collegeName by remember(userProfile.collegeName) { mutableStateOf(userProfile.collegeName) }
    var selectedBranchId by remember(userProfile.branchId) { mutableStateOf(userProfile.branchId) }
    var courseName by remember(userProfile.courseName) { mutableStateOf(userProfile.courseName) }
    val semesterNumbers = remember(semesters) {
        semesters.map { it.number }.filter { it in 1..8 }.distinct().sorted().ifEmpty { (1..6).toList() }
    }
    var selectedSemester by remember(userProfile.semester, semesterNumbers) {
        mutableIntStateOf(userProfile.semester.takeIf { it in semesterNumbers } ?: semesterNumbers.first())
    }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradients.surfaceGlow)
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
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
                                text = "Create Student Profile",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = "Add your name, mobile, course, and semester.",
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
                            onValueChange = {
                                displayName = it
                                localValidationError = null
                            },
                            label = { Text("Full Name *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input"),
                        )

                        // Verified Gmail (read-only from Google Sign-In)
                        OutlinedTextField(
                            value = userProfile.email,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Gmail (Verified)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Email,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = "Verified Gmail",
                                    tint = EmeraldScale.S500,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_email_field"),
                        )

                        OutlinedTextField(
                            value = mobileNumber,
                            onValueChange = { raw ->
                                mobileNumber = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
                                localValidationError = null
                            },
                            label = { Text("Mobile Number") },
                            placeholder = { Text("e.g., 9876543210") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_mobile_input"),
                        )

                        if (colleges.isNotEmpty()) {
                            CatalogDropdownSelector(
                                label = "College / Institute (Optional)",
                                selectedLabel = institutionOptions.firstOrNull { it.first == selectedCollegeId }?.second
                                    ?: "None / Enter manually",
                                options = institutionOptions,
                                onSelect = { pickedId ->
                                    selectedCollegeId = pickedId
                                    val pickedName = colleges.firstOrNull { it.id == pickedId }?.name.orEmpty()
                                    if (pickedName.isNotBlank()) {
                                        collegeName = pickedName
                                    }
                                },
                                testTag = "onboarding_college_dropdown",
                            )
                        }

                        OutlinedTextField(
                            value = collegeName,
                            onValueChange = { collegeName = it.take(180) },
                            label = { Text("College / Institute Name (Optional)") },
                            placeholder = { Text("Enter your college name") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.School,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_college_input"),
                        )

                        CatalogDropdownSelector(
                            label = "Course / Branch",
                            selectedLabel = branchOptions.firstOrNull { it.first == selectedBranchId }?.second
                                ?: "Select Course / Branch",
                            options = branchOptions,
                            onSelect = { pickedId ->
                                selectedBranchId = pickedId
                                val matchedName = branches.firstOrNull { it.id == pickedId }?.name
                                    ?: IndiaAcademicCatalogSeed.initialBranches.firstOrNull { it.id == pickedId }?.name
                                    ?: ""
                                if (matchedName.isNotBlank()) {
                                    courseName = matchedName
                                }
                            },
                            testTag = "onboarding_branch_dropdown",
                        )

                        OutlinedTextField(
                            value = courseName,
                            onValueChange = { courseName = it.take(120) },
                            label = { Text("Course / Specialization (Optional)") },
                            placeholder = { Text("e.g., Diploma in CSE") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_course_input"),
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
                                semesterNumbers.forEach { sem ->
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

                val displayError = localValidationError ?: errorMessage
                if (displayError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = displayError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                GradientButton(
                    text = "Save & Continue",
                    onClick = {
                        val trimmedName = displayName.trim()
                        val digitsOnly = mobileNumber.filter(Char::isDigit)
                        if (trimmedName.length < 2) {
                            localValidationError = "Please enter your full name."
                            return@GradientButton
                        }
                        if (digitsOnly.isNotEmpty() && digitsOnly.length !in 10..15) {
                            localValidationError = "Enter a valid 10–15 digit mobile number or leave it blank."
                            return@GradientButton
                        }
                        localValidationError = null
                        if (onSaveDetailedProfile != null) {
                            onSaveDetailedProfile(
                                trimmedName,
                                mobileNumber.trim(),
                                selectedCollegeId,
                                collegeName.trim(),
                                selectedBranchId,
                                courseName.trim(),
                                selectedSemester,
                            )
                        } else {
                            onSavePreferences(
                                trimmedName,
                                "",
                                "",
                                selectedCollegeId,
                                selectedBranchId,
                                selectedSemester,
                            )
                        }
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
    emptyPlaceholder: String = "No options available yet",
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
                onClick = { expanded = true },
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
                if (options.isEmpty()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = emptyPlaceholder,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        enabled = false,
                        onClick = { expanded = false },
                    )
                } else {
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
}
