package com.diplomastudyhub.student

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BookmarkEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CategoryEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.util.CatalogSyncResolver
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.data.repository.AcademicCatalogRepository
import com.diplomastudyhub.data.repository.BookmarkRepository
import com.diplomastudyhub.data.repository.MaterialRepository
import com.diplomastudyhub.data.repository.StaffAdminRepository
import com.diplomastudyhub.data.repository.UserRepository
import com.diplomastudyhub.security.RoleGuard
import com.diplomastudyhub.security.unwrapFirestoreErrorOrThrowCancellation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MaterialFilterState(
    val query: String = "",
    val branchId: String = "",
    val semester: Int? = null,
    val subjectId: String = "",
    val category: MaterialCategory? = null,
    val categoryCode: String? = null,
    val boardId: String = "",
    val collegeId: String = "",
)

@OptIn(ExperimentalCoroutinesApi::class)
class StudentViewModel(
    private val currentUserId: String,
    private val userRepository: UserRepository,
    private val catalogRepository: AcademicCatalogRepository,
    private val materialRepository: MaterialRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val staffAdminRepository: StaffAdminRepository,
) : ViewModel() {

    private val _filterState = MutableStateFlow(MaterialFilterState())
    val filterState: StateFlow<MaterialFilterState> = _filterState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val refreshTrigger = MutableStateFlow(0)

    fun refreshCatalogAndMaterials() {
        refreshTrigger.value = refreshTrigger.value + 1
    }

    val states: StateFlow<List<StateEntity>> = refreshTrigger
        .flatMapLatest {
            catalogRepository.observeActiveStates()
                .catch { e ->
                    val root = e.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "States error: ${root.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val boards: StateFlow<List<BoardEntity>> = refreshTrigger
        .flatMapLatest {
            catalogRepository.observeActiveBoards()
                .catch { e ->
                    val root = e.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Boards error: ${root.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val colleges: StateFlow<List<CollegeEntity>> = refreshTrigger
        .flatMapLatest {
            catalogRepository.observeActiveColleges()
                .catch { e ->
                    val root = e.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Colleges error: ${root.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val branches: StateFlow<List<BranchEntity>> = refreshTrigger
        .flatMapLatest {
            catalogRepository.observeActiveBranches()
                .catch { e ->
                    val root = e.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Branches error: ${root.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val semesters: StateFlow<List<SemesterEntity>> = refreshTrigger
        .flatMapLatest {
            catalogRepository.observeActiveSemesters()
                .catch { e ->
                    val root = e.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Semesters error: ${root.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val subjects: StateFlow<List<SubjectEntity>> = refreshTrigger
        .flatMapLatest {
            catalogRepository.observeActiveSubjects()
                .catch { e ->
                    val root = e.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Subjects error: ${root.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = refreshTrigger
        .flatMapLatest {
            catalogRepository.observeActiveCategories()
                .catch { e ->
                    val root = e.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Categories error: ${root.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val publishedMaterialsState: StateFlow<UiState<List<StudyMaterial>>> = refreshTrigger
        .flatMapLatest {
            materialRepository.observePublishedMaterials()
                .map<List<StudyMaterial>, UiState<List<StudyMaterial>>> { UiState.Success(it) }
                .catch { error ->
                    val rootError = error.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Falling back to Room cache after Firestore error: ${rootError.message}")
                    val cached = runCatching { materialRepository.observeCachedPublishedMaterials().first() }
                        .getOrDefault(emptyList())
                    if (cached.isNotEmpty()) {
                        emit(UiState.Success(cached))
                    } else {
                        emit(UiState.Error(rootError.message ?: "Failed to load study materials."))
                    }
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val bookmarks: StateFlow<List<BookmarkEntity>> = refreshTrigger
        .flatMapLatest {
            bookmarkRepository.observeBookmarks(currentUserId)
                .catch { error ->
                    val root = error.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Bookmarks stream fallback to Room: ${root.message}")
                    val cached = runCatching { bookmarkRepository.observeCachedBookmarks(currentUserId).first() }
                        .getOrDefault(emptyList())
                    emit(cached)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val bookmarkedMaterialIds: StateFlow<Set<String>> = bookmarks
        .map { list -> list.mapTo(mutableSetOf()) { it.materialId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val notifications: StateFlow<List<AppNotification>> = refreshTrigger
        .flatMapLatest {
            staffAdminRepository.observeActiveNotifications()
                .catch { error ->
                    val root = error.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Notifications stream error: ${root.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun filteredMaterials(user: UserProfile): StateFlow<UiState<List<StudyMaterial>>> =
        combine(publishedMaterialsState, _filterState, branches, subjects) { matState, filter, liveBranches, liveSubjects ->
            when (matState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> matState
                is UiState.Success -> {
                    val q = filter.query.trim().lowercase()
                    val synced = CatalogSyncResolver.applyLiveCatalogNames(matState.data, liveBranches, liveSubjects)
                    val filtered = synced
                        .filter { mat -> RoleGuard.canReadMaterial(user, mat) }
                        .filter { mat -> filter.branchId.isBlank() || mat.branchId == filter.branchId }
                        .filter { mat -> filter.semester == null || mat.semester == filter.semester }
                        .filter { mat -> filter.subjectId.isBlank() || mat.subjectId == filter.subjectId }
                        .filter { mat ->
                            val activeCat = filter.categoryCode?.takeIf { it.isNotBlank() } ?: filter.category?.name
                            if (activeCat == null) true
                            else {
                                val normMat = mat.category.trim().replace('_', ' ')
                                val normFilter = activeCat.trim().replace('_', ' ')
                                mat.category.equals(activeCat, ignoreCase = true) ||
                                    normMat.equals(normFilter, ignoreCase = true)
                            }
                        }
                        .filter { mat -> filter.boardId.isBlank() || mat.boardId == filter.boardId }
                        .filter { mat -> filter.collegeId.isBlank() || mat.collegeId == filter.collegeId }
                        .filter { mat ->
                            q.isBlank() ||
                                mat.title.lowercase().contains(q) ||
                                mat.subjectName.lowercase().contains(q) ||
                                mat.subjectCode.lowercase().contains(q) ||
                                mat.branchName.lowercase().contains(q) ||
                                mat.description.lowercase().contains(q)
                        }
                        .sortedByDescending { it.uploadedAt?.seconds ?: 0L }
                    UiState.Success(filtered)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun updateQuery(query: String) {
        _filterState.update { it.copy(query = query) }
    }

    fun selectBranchFilter(branchId: String) {
        _filterState.update { it.copy(branchId = branchId, subjectId = "") }
    }

    fun selectSemesterFilter(semester: Int?) {
        _filterState.update { it.copy(semester = semester, subjectId = "") }
    }

    fun selectSubjectFilter(subjectId: String) {
        _filterState.update { it.copy(subjectId = subjectId) }
    }

    fun selectCategoryFilter(category: MaterialCategory?) {
        _filterState.update { it.copy(category = category, categoryCode = category?.name) }
    }

    fun selectCategoryCode(code: String?) {
        val clean = code?.trim()?.takeIf { it.isNotBlank() }
        val builtIn = clean?.let { raw -> MaterialCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
        _filterState.update { it.copy(category = builtIn, categoryCode = clean) }
    }

    fun selectBoardFilter(boardId: String) {
        _filterState.update { it.copy(boardId = boardId, collegeId = "") }
    }

    fun selectCollegeFilter(collegeId: String) {
        _filterState.update { it.copy(collegeId = collegeId) }
    }

    fun clearFilters() {
        _filterState.value = MaterialFilterState()
    }

    fun toggleBookmark(material: StudyMaterial) {
        val currentlyBookmarked = material.id in bookmarkedMaterialIds.value
        viewModelScope.launch {
            val result = bookmarkRepository.toggleBookmark(material, currentlyBookmarked)
            result.onSuccess { added ->
                _actionMessage.value = if (added) "Saved to Bookmarks" else "Removed from Bookmarks"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Unable to update bookmark."
            }
        }
    }

    fun removeBookmark(bookmarkId: String) {
        viewModelScope.launch {
            bookmarkRepository.removeBookmarkById(bookmarkId)
                .onSuccess { _actionMessage.value = "Bookmark removed" }
                .onFailure { _actionMessage.value = it.message ?: "Unable to remove bookmark." }
        }
    }

    fun updateAcademicPreferences(
        displayName: String,
        stateId: String,
        boardId: String,
        collegeId: String,
        branchId: String,
        semester: Int,
        mobileNumber: String = "",
        collegeName: String = "",
        courseName: String = "",
    ) {
        viewModelScope.launch {
            _isSavingProfile.value = true
            val result = userRepository.updateAcademicPreferences(
                userId = currentUserId,
                displayName = displayName,
                stateId = stateId,
                boardId = boardId,
                collegeId = collegeId,
                branchId = branchId,
                semester = semester,
                onboardingCompleted = true,
                mobileNumber = mobileNumber,
                collegeName = collegeName,
                courseName = courseName,
            )
            _isSavingProfile.value = false
            result.onSuccess {
                _actionMessage.value = "Student profile saved."
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Failed to save profile."
            }
        }
    }

    fun consumeActionMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "StudentVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
