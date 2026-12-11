package com.diplomastudyhub.core.util

import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity

/**
 * Shared live-catalog synchronization helper so Admin changes to standard Branch names,
 * Subject names/codes, and Semesters immediately propagate to Staff and Student screens
 * without stale snapshots or hardcoded fallback lists.
 */
object CatalogSyncResolver {

    /**
     * Resolves a list of [StudyMaterial] items against the latest Admin-authored [branches]
     * and [subjects] collections so renamed branches or subjects appear live everywhere.
     */
    fun applyLiveCatalogNames(
        materials: List<StudyMaterial>,
        branches: List<BranchEntity>,
        subjects: List<SubjectEntity>,
    ): List<StudyMaterial> {
        if (materials.isEmpty() || (branches.isEmpty() && subjects.isEmpty())) return materials
        val branchMap = branches.associateBy { it.id }
        val subjectMap = subjects.associateBy { it.id }
        return materials.map { mat ->
            val liveBranch = branchMap[mat.branchId]
            val liveSubject = subjectMap[mat.subjectId]
            val resolvedBranchName = liveBranch?.name?.takeIf { it.isNotBlank() } ?: mat.branchName
            val resolvedSubjectName = liveSubject?.name?.takeIf { it.isNotBlank() } ?: mat.subjectName
            val resolvedSubjectCode = liveSubject?.code?.takeIf { it.isNotBlank() } ?: mat.subjectCode
            if (
                resolvedBranchName == mat.branchName &&
                resolvedSubjectName == mat.subjectName &&
                resolvedSubjectCode == mat.subjectCode
            ) {
                mat
            } else {
                mat.copy(
                    branchName = resolvedBranchName,
                    subjectName = resolvedSubjectName,
                    subjectCode = resolvedSubjectCode,
                )
            }
        }
    }

    /**
     * Computes the sorted valid semester numbers (1..8) for a selected branch merged with
     * any Admin-configured semester entities.
     */
    fun resolveSemestersForBranch(
        branch: BranchEntity?,
        semesters: List<SemesterEntity>,
    ): List<Int> {
        val adminSemNumbers = semesters.map { it.number }.filter { it in 1..8 }.distinct()
        val branchRange = branch?.let { (1..it.totalSemesters.coerceIn(1, 8)).toList() }.orEmpty()
        val combined = (adminSemNumbers + branchRange).distinct().sorted()
        return combined.ifEmpty { (1..6).toList() }
    }

    /**
     * Preserves the currently selected ID if it still exists in [availableIds]; otherwise selects
     * the first available ID (or blank if the list is empty).
     */
    fun resolveSelectedId(currentId: String, availableIds: List<String>): String {
        if (availableIds.isEmpty()) return ""
        return if (currentId.isNotBlank() && currentId in availableIds) currentId else availableIds.first()
    }
}
