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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.diplomastudyhub.core.model.StateType
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.ui.EmptyStateCard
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
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text("$title (${users.size})", style = MaterialTheme.typography.titleMedium) }
            if (users.isEmpty()) {
                item { EmptyStateCard(title = "No Accounts Found", subtitle = "Registered accounts will appear here.") }
            } else {
                items(users, key = { it.uid }) { user ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(if (user.active) "Disable" else "Reactivate")
                                }
                                if (onPromoteToStaff != null) {
                                    Button(
                                        onClick = { onPromoteToStaff(user) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Promote to Staff")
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
    var selectedStateId by remember { mutableStateOf("") }
    var selectedBoardId by remember { mutableStateOf("") }

    ResponsiveScreenContainer(maxContentWidth = 720.dp) { metrics ->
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
            Text("Provision New Staff Account", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Creates the Staff user via the trusted backend Firebase Admin SDK endpoint and triggers an invitation/password-reset email. Plaintext passwords are never stored.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Staff Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Staff Official Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            CatalogDropdownSelector(
                label = "Assigned State / UT (Optional)",
                selectedLabel = states.firstOrNull { it.id == selectedStateId }?.name ?: "All States",
                options = listOf("" to "All States") + states.map { it.id to it.name },
                onSelect = { selectedStateId = it },
                testTag = "admin_staff_state",
            )
            CatalogDropdownSelector(
                label = "Assigned Board (Optional)",
                selectedLabel = boards.firstOrNull { it.id == selectedBoardId }?.shortCode ?: "All Boards",
                options = listOf("" to "All Boards") + boards.map { it.id to "${it.shortCode} — ${it.name}" },
                onSelect = { selectedBoardId = it },
                testTag = "admin_staff_board",
            )
            Text("Assigned Branches", style = MaterialTheme.typography.titleSmall)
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
            Button(
                onClick = {
                    onCreateStaff(
                        displayName,
                        email,
                        listOfNotNull(selectedStateId.takeIf { it.isNotBlank() }),
                        listOfNotNull(selectedBoardId.takeIf { it.isNotBlank() }),
                        emptyList(),
                        selectedBranches.toList(),
                    )
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
            ) {
                Text("Provision Staff via Admin SDK", textAlign = TextAlign.Center)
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
    onSavePermissions: (UserProfile, List<String>, List<String>, List<String>, List<String>, Boolean, Boolean, Boolean) -> Unit,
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
            item { Text("Staff Scope & Branch Assignments", style = MaterialTheme.typography.titleMedium) }
            if (staffUsers.isEmpty()) {
                item { EmptyStateCard("No Staff Members", "Create a Staff account or promote a user from the Students tab.") }
            } else {
                items(staffUsers, key = { it.uid }) { staff ->
                    val current = assignments.firstOrNull { it.staffUid == staff.uid }
                    var chosenBranches by remember(staff.uid, current) {
                        mutableStateOf(current?.branchIds?.toSet() ?: emptySet())
                    }
                    var active by remember(staff.uid, current) { mutableStateOf(current?.active ?: true) }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${staff.displayName} (${staff.email})", style = MaterialTheme.typography.titleSmall)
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
                                    text = "Upload Permission Active",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Switch(checked = active, onCheckedChange = { active = it })
                            }
                            Button(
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) { Text("Save Scope Permissions", textAlign = TextAlign.Center) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminStatesTab(states: List<StateEntity>, onAddState: (String, String, StateType) -> Unit) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(StateType.STATE) }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add State or Union Territory", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Short Code (e.g., MH)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StateType.entries.forEach { t ->
                                FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.displayLabel) })
                            }
                        }
                        Button(
                            onClick = { onAddState(name, code, type); name = ""; code = "" },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) { Text("Save State / UT", textAlign = TextAlign.Center) }
                    }
                }
            }
            items(states, key = { it.id }) { st ->
                CatalogSimpleRow(title = st.name, subtitle = "${st.code} • ${st.parsedType.displayLabel}")
            }
        }
    }
}

@Composable
fun AdminBoardsTab(states: List<StateEntity>, boards: List<BoardEntity>, onAddBoard: (String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var stateId by remember { mutableStateOf(states.firstOrNull()?.id.orEmpty()) }
    var website by remember { mutableStateOf("") }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add Diploma Education Board", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Board Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Short Code (e.g., MSBTE)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        CatalogDropdownSelector(
                            label = "State / UT",
                            selectedLabel = states.firstOrNull { it.id == stateId }?.name ?: "Select State",
                            options = states.map { it.id to it.name },
                            onSelect = { stateId = it },
                            testTag = "admin_board_state",
                        )
                        OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("Official Website (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { onAddBoard(name, code, stateId, website); name = ""; code = ""; website = "" },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) { Text("Add Board", textAlign = TextAlign.Center) }
                    }
                }
            }
            items(boards, key = { it.id }) { b ->
                CatalogSimpleRow(title = "${b.shortCode} — ${b.name}", subtitle = "State ID: ${b.stateId}")
            }
        }
    }
}

@Composable
fun AdminCollegesTab(states: List<StateEntity>, boards: List<BoardEntity>, colleges: List<CollegeEntity>, onAddCollege: (String, String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var stateId by remember { mutableStateOf(states.firstOrNull()?.id.orEmpty()) }
    var boardId by remember { mutableStateOf(boards.firstOrNull()?.id.orEmpty()) }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add Polytechnic / Diploma College", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("College Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Institute Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        CatalogDropdownSelector("State", states.firstOrNull { it.id == stateId }?.name ?: "Select State", states.map { it.id to it.name }, { stateId = it }, "admin_col_state")
                        CatalogDropdownSelector("Board", boards.firstOrNull { it.id == boardId }?.shortCode ?: "Select Board", boards.map { it.id to "${it.shortCode} — ${it.name}" }, { boardId = it }, "admin_col_board")
                        Button(
                            onClick = { onAddCollege(name, code, stateId, boardId, city); name = ""; code = ""; city = "" },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) { Text("Add College", textAlign = TextAlign.Center) }
                    }
                }
            }
            items(colleges, key = { it.id }) { c ->
                CatalogSimpleRow(title = c.name, subtitle = "${c.code} • ${c.city} • Board: ${c.boardId}")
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
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add Engineering Branch", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Branch Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Short Code (e.g., AI-ML)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { onAddBranch(name, code, desc, sems); name = ""; code = ""; desc = "" },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) { Text("Add Branch", textAlign = TextAlign.Center) }
                    }
                }
            }
            items(branches, key = { it.id }) { br ->
                CatalogSimpleRow(title = "${br.shortCode} — ${br.name}", subtitle = "${br.totalSemesters} Semesters • ${br.description}")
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
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Configure Semester (1–8)", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(value = numberText, onValueChange = { numberText = it.filter(Char::isDigit) }, label = { Text("Semester Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { onAddSemester(numberText.toIntOrNull() ?: 1, label) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) { Text("Save Semester", textAlign = TextAlign.Center) }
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
    var boardId by remember { mutableStateOf("") }

    ResponsiveScreenContainer(maxContentWidth = 760.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add Subject & Subject Code", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Subject Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Subject Code (e.g., CS304)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                        CatalogDropdownSelector("Board (Optional)", boards.firstOrNull { it.id == boardId }?.shortCode ?: "All Boards", listOf("" to "All Boards") + boards.map { it.id to it.shortCode }, { boardId = it }, "admin_sub_board")
                        Button(
                            onClick = { onAddSubject(name, code, branchId, sem, boardId); name = ""; code = "" },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_add_subject_button"),
                        ) { Text("Add Subject", textAlign = TextAlign.Center) }
                    }
                }
            }
            items(subjects, key = { it.id }) { sub ->
                CatalogSimpleRow(title = "${sub.code} — ${sub.name}", subtitle = "Branch: ${sub.branchId} • Semester ${sub.semester}")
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
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Send Student / Staff Announcement", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Announcement Details") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("ALL", "STUDENT", "STAFF").forEach { role ->
                                FilterChip(selected = targetRole == role, onClick = { targetRole = role }, label = { Text(role) })
                            }
                        }
                        CatalogDropdownSelector("Target Branch", branches.firstOrNull { it.id == targetBranchId }?.name ?: "All Branches", listOf("" to "All Branches") + branches.map { it.id to it.name }, { targetBranchId = it }, "admin_notif_branch")
                        Button(
                            onClick = { onBroadcast(title, body, targetRole, targetBranchId, 0); title = ""; body = "" },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) { Text("Publish Announcement", textAlign = TextAlign.Center) }
                    }
                }
            }
            items(notifications, key = { it.id }) { n ->
                CatalogSimpleRow(title = n.title, subtitle = "${n.body}\nTarget: ${n.targetRole} • ${FormatUtils.formatDate(n.createdAt)}")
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
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Text("Immutable Security Audit Logs (${logs.size})", style = MaterialTheme.typography.titleMedium) }
            if (logs.isEmpty()) {
                item { EmptyStateCard("No Audit Events Yet", "Sensitive administrative and upload actions are automatically recorded here.") }
            } else {
                items(logs, key = { it.id }) { log ->
                    CatalogSimpleRow(
                        title = "${log.action} • ${log.targetType}",
                        subtitle = "${log.summary}\nActor: ${log.actorEmail} (${log.actorRole}) • ${FormatUtils.formatDateTime(log.createdAt)}",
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
                    top = 12.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Central Admin Google Drive Storage", style = MaterialTheme.typography.titleLarge)

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDriveConnected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    }
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Admin Gmail Drive Link",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        ScopePill(if (isDriveConnected) "LINKED" else "ACTION NEEDED")
                    }
                    Text(
                        text = "Every PDF uploaded by any Staff member or Super Admin is stored privately under this Admin Gmail's Google Drive (${config.driveRootFolderName}/States/...). Personal staff drives are never used.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Target Admin Gmail: $linkedEmailLabel",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (driveStatus != null && driveStatus.quotaLimitBytes > 0L) {
                        Text(
                            text = "Drive Usage: ${FormatUtils.formatFileSize(driveStatus.quotaUsedBytes)} / ${FormatUtils.formatFileSize(driveStatus.quotaLimitBytes)}",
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
                        label = { Text("Central Admin Gmail for Google Drive") },
                        placeholder = { Text("echo.cloud76@gmail.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackButtons = maxWidth < 340.dp || LocalDensity.current.fontScale >= 1.25f
                        if (stackButtons) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onConnectAdminDrive(adminDriveEmail) },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_link_drive_button"),
                                ) {
                                    Text(
                                        text = if (isDriveConnected) "Re-link Admin Drive" else "Link Admin Drive",
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onVerifyAdminDrive,
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_verify_drive_button"),
                                ) {
                                    Text("Verify Link", textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onConnectAdminDrive(adminDriveEmail) },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_link_drive_button"),
                                ) {
                                    Text(
                                        text = if (isDriveConnected) "Re-link Admin Drive" else "Link Admin Drive",
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onVerifyAdminDrive,
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_verify_drive_button"),
                                ) {
                                    Text("Verify Link", textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }

            Text("Application Configuration (appConfig/global)", style = MaterialTheme.typography.titleLarge)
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
                Text("Announcements Enabled", modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Switch(checked = announcements, onCheckedChange = { announcements = it })
            }
            OutlinedTextField(
                value = backendUrl,
                onValueChange = { backendUrl = it },
                label = { Text("Cloud Run Backend Base URL (HTTPS)") },
                placeholder = { Text("https://diploma-study-hub-api-xxxx.run.app") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = githubRepo,
                onValueChange = { githubRepo = it },
                label = { Text("GitHub Releases Repo (owner/repo)") },
                placeholder = { Text("my-org/diploma-study-hub") },
                supportingText = {
                    Text("Powers automatic 2-stage in-app updates: Test builds for Admin & Staff, then Production rollout to all accounts.")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_github_repo_input"),
            )
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_release_tracks_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "2-Stage Release & Rollout Workflows",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "1. Test Release (Admin & Staff Only): Every push to main publishes a pre-release APK (vX.Y.Z-test.N) shown only to Admin & Staff accounts so you can verify all options safely.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "2. Production Rollout (All Accounts): Once verified OK, run '2. Production Rollout (All Accounts)' in GitHub Actions to promote the tested version to every Student account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = maxUploadMb,
                onValueChange = { maxUploadMb = it.filter(Char::isDigit) },
                label = { Text("Max PDF Upload Size (MB, 1-100)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = minVersion,
                onValueChange = { minVersion = it.filter(Char::isDigit) },
                label = { Text("Minimum Required App Version Code") },
                supportingText = {
                    Text("If higher than an installed APK's versionCode, the Home update pop-up becomes mandatory.")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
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
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("admin_save_config_button"),
            ) {
                Text("Save Global Configuration", textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun CatalogSimpleRow(title: String, subtitle: String) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
