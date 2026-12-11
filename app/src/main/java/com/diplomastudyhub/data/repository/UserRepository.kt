package com.diplomastudyhub.data.repository

import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.security.OperationType
import com.diplomastudyhub.security.RoleGuard
import com.diplomastudyhub.security.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NewUserActivationPausedException(
    val email: String,
    message: String,
) : IllegalStateException(message)

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "users/$uid")
                }
                throw error
            }

    /**
     * Automatically registers or refreshes a Google-authenticated user in Firestore.
     * - Bootstrapped Super Admin email is always granted SUPER_ADMIN.
     * - Verified Gmail accounts in `staffInvites` claim STAFF + branch scope.
     * - Verified Gmail accounts in `studentInvites` claim STUDENT + branch access scope
     *   (even when `allowNewUserSignup` is disabled by Admin).
     * - Other new users can activate ONLY when `appConfig/global.allowNewUserSignup == true`.
     */
    suspend fun ensureUserProfile(firebaseUser: FirebaseUser): Result<UserProfile> {
        val uid = firebaseUser.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()

            val isBootstrappedAdmin =
                firebaseUser.email.equals(RoleGuard.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = false) &&
                    firebaseUser.isEmailVerified

            val verifiedGmail = if (firebaseUser.isEmailVerified) {
                when (val res = com.diplomastudyhub.security.GmailVerifier.validateGmail(firebaseUser.email.orEmpty())) {
                    is com.diplomastudyhub.security.GmailValidationResult.Valid -> res.normalizedEmail
                    else -> null
                }
            } else null

            val approvedStaffInvite = if (!isBootstrappedAdmin && verifiedGmail != null) {
                runCatching {
                    val snap = db.collection("staffInvites").document(verifiedGmail).get().await()
                    if (snap.exists()) {
                        snap.toObject(
                            com.diplomastudyhub.core.model.StaffInvite::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )?.takeIf {
                            it.parsedStatus == com.diplomastudyhub.core.model.StaffInviteStatus.APPROVED &&
                                it.gmailVerified &&
                                it.email.equals(verifiedGmail, ignoreCase = true)
                        }
                    } else null
                }.getOrNull()
            } else null

            val approvedStudentInvite = if (!isBootstrappedAdmin && approvedStaffInvite == null && verifiedGmail != null) {
                runCatching {
                    val snap = db.collection("studentInvites").document(verifiedGmail).get().await()
                    if (snap.exists()) {
                        snap.toObject(
                            com.diplomastudyhub.core.model.StudentInvite::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )?.takeIf {
                            it.parsedStatus == com.diplomastudyhub.core.model.StaffInviteStatus.APPROVED &&
                                it.gmailVerified &&
                                it.email.equals(verifiedGmail, ignoreCase = true)
                        }
                    } else null
                }.getOrNull()
            } else null

            if (existing.exists()) {
                val profile = existing.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(uid = uid, email = firebaseUser.email.orEmpty(), displayName = firebaseUser.displayName.orEmpty())

                // Upgrade existing active Student if Super Admin approved a verified Gmail Staff invite
                if (approvedStaffInvite != null && profile.parsedRole == UserRole.STUDENT && profile.active && verifiedGmail != null) {
                    docRef.update(
                        mapOf(
                            "role" to UserRole.STAFF.name,
                            "onboardingCompleted" to true,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    runCatching {
                        createInitialStaffAssignmentFromInvite(
                            uid = uid,
                            displayName = profile.displayName,
                            verifiedGmail = verifiedGmail,
                            invite = approvedStaffInvite,
                        )
                    }
                    runCatching {
                        db.collection("staffInvites").document(verifiedGmail).update(
                            mapOf(
                                "status" to com.diplomastudyhub.core.model.StaffInviteStatus.CLAIMED.name,
                                "claimedByUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                    val upgraded = docRef.get().await()
                        .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: profile.copy(role = UserRole.STAFF.name, onboardingCompleted = true)
                    return Result.success(upgraded)
                }

                // Apply newly approved Student branch-access invite to existing active Student
                if (approvedStudentInvite != null && profile.parsedRole == UserRole.STUDENT && profile.active && verifiedGmail != null) {
                    val nextPrimaryBranch = when {
                        approvedStudentInvite.canAccessAllBranches -> profile.branchId
                        profile.branchId in approvedStudentInvite.branchIds -> profile.branchId
                        else -> approvedStudentInvite.branchIds.firstOrNull().orEmpty()
                    }
                    runCatching {
                        docRef.update(
                            mapOf(
                                "allowedBranchIds" to approvedStudentInvite.branchIds.take(30),
                                "canAccessAllBranches" to approvedStudentInvite.canAccessAllBranches,
                                "branchId" to nextPrimaryBranch,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                    runCatching {
                        db.collection("studentInvites").document(verifiedGmail).update(
                            mapOf(
                                "status" to com.diplomastudyhub.core.model.StaffInviteStatus.CLAIMED.name,
                                "claimedByUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                    val refreshed = docRef.get().await()
                        .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: profile.copy(
                            allowedBranchIds = approvedStudentInvite.branchIds,
                            canAccessAllBranches = approvedStudentInvite.canAccessAllBranches,
                            branchId = nextPrimaryBranch,
                        )
                    return Result.success(refreshed)
                }
                return Result.success(profile)
            }

            // New user registration gate: check Admin's `allowNewUserSignup` toggle & maintenance mode
            if (!isBootstrappedAdmin) {
                val globalConfigSnap = runCatching {
                    db.collection("appConfig").document("global").get().await()
                }.getOrNull()
                val maintenanceOn = globalConfigSnap?.getBoolean("maintenanceMode") == true
                if (maintenanceOn) {
                    return Result.failure(
                        IllegalStateException("Diploma Study Hub is currently in Maintenance Mode. Please try again shortly.")
                    )
                }
                val allowSignup = globalConfigSnap?.getBoolean("allowNewUserSignup") ?: true
                if (!allowSignup && approvedStaffInvite == null && approvedStudentInvite == null) {
                    return Result.failure(
                        NewUserActivationPausedException(
                            email = firebaseUser.email.orEmpty(),
                            message = "New user activation is currently restricted by the Administrator. Ask your Admin or Staff to verify and add your Gmail address.",
                        )
                    )
                }
            }

            val assignedRole = when {
                isBootstrappedAdmin -> UserRole.SUPER_ADMIN.name
                approvedStaffInvite != null -> UserRole.STAFF.name
                else -> UserRole.STUDENT.name
            }
            val displayName = firebaseUser.displayName?.trim()?.take(100).orEmpty().ifBlank {
                approvedStaffInvite?.displayName?.trim()?.take(100).orEmpty().ifBlank {
                    approvedStudentInvite?.displayName?.trim()?.take(100).orEmpty().ifBlank {
                        firebaseUser.email?.substringBefore("@")?.take(100) ?: "Diploma Student"
                    }
                }
            }
            val email = firebaseUser.email?.trim()?.lowercase()?.take(200).orEmpty().ifBlank { "student@diplomastudyhub.app" }

            val studentAllowedBranches = approvedStudentInvite?.branchIds?.take(30) ?: emptyList()
            val studentCanAccessAllBranches = approvedStudentInvite?.canAccessAllBranches ?: true
            val initialBranchId = if (approvedStudentInvite != null && !studentCanAccessAllBranches) {
                studentAllowedBranches.firstOrNull().orEmpty()
            } else {
                ""
            }

            val payload = mapOf(
                "uid" to uid,
                "displayName" to displayName,
                "email" to email,
                "photoUrl" to firebaseUser.photoUrl?.toString()?.take(500),
                "role" to assignedRole,
                "active" to true,
                "stateId" to "",
                "boardId" to "",
                "collegeId" to "",
                "collegeName" to "",
                "branchId" to initialBranchId,
                "allowedBranchIds" to studentAllowedBranches,
                "canAccessAllBranches" to studentCanAccessAllBranches,
                "courseName" to "",
                "mobileNumber" to "",
                "semester" to 1,
                "onboardingCompleted" to (isBootstrappedAdmin || approvedStaffInvite != null),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            docRef.set(payload).await()

            if (isBootstrappedAdmin) {
                runCatching {
                    db.collection("admins").document(uid).set(
                        mapOf(
                            "uid" to uid,
                            "email" to email,
                            "grantedBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } else if (approvedStaffInvite != null && verifiedGmail != null) {
                runCatching {
                    createInitialStaffAssignmentFromInvite(
                        uid = uid,
                        displayName = displayName,
                        verifiedGmail = verifiedGmail,
                        invite = approvedStaffInvite,
                    )
                }
                runCatching {
                    db.collection("staffInvites").document(verifiedGmail).update(
                        mapOf(
                            "status" to com.diplomastudyhub.core.model.StaffInviteStatus.CLAIMED.name,
                            "claimedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } else if (approvedStudentInvite != null && verifiedGmail != null) {
                runCatching {
                    db.collection("studentInvites").document(verifiedGmail).update(
                        mapOf(
                            "status" to com.diplomastudyhub.core.model.StaffInviteStatus.CLAIMED.name,
                            "claimedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            val created = docRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(
                    uid = uid,
                    displayName = displayName,
                    email = email,
                    role = assignedRole,
                    branchId = initialBranchId,
                    allowedBranchIds = studentAllowedBranches,
                    canAccessAllBranches = studentCanAccessAllBranches,
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: NewUserActivationPausedException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun createInitialStaffAssignmentFromInvite(
        uid: String,
        displayName: String,
        verifiedGmail: String,
        invite: com.diplomastudyhub.core.model.StaffInvite,
    ) {
        val assignmentRef = db.collection("staffAssignments").document(uid)
        if (!assignmentRef.get().await().exists()) {
            assignmentRef.set(
                mapOf(
                    "staffUid" to uid,
                    "staffName" to displayName.trim().take(100).ifBlank { "Staff Member" },
                    "staffEmail" to verifiedGmail,
                    "stateIds" to emptyList<String>(),
                    "boardIds" to emptyList<String>(),
                    "collegeIds" to emptyList<String>(),
                    "branchIds" to invite.branchIds.take(30),
                    "canUploadAnyBranch" to invite.canUploadAnyBranch,
                    "canPublishDirectly" to invite.canPublishDirectly,
                    "canEditOwnPending" to true,
                    "canReplaceOwn" to true,
                    "active" to true,
                    "assignedBy" to invite.invitedBy,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    /**
     * Persists real student app-usage and in-app reading telemetry into `/users/{userId}`
     * for live Super Admin Analytics and Student Activity reports.
     */
    suspend fun recordUserActivity(
        userId: String,
        activeMinutesDelta: Long = 0L,
        readingMinutesDelta: Long = 0L,
        documentsReadDelta: Long = 0L,
        lastReadTitle: String? = null,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val currentUid = requireUserId()
            check(currentUid == userId) { "Refusing cross-user activity update." }
            val updates = linkedMapOf<String, Any>(
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (activeMinutesDelta > 0L) {
                updates["totalActiveMinutes"] = FieldValue.increment(activeMinutesDelta.coerceAtMost(600L))
            }
            if (readingMinutesDelta > 0L) {
                updates["totalReadingMinutes"] = FieldValue.increment(readingMinutesDelta.coerceAtMost(600L))
            }
            if (documentsReadDelta > 0L) {
                updates["documentsReadCount"] = FieldValue.increment(documentsReadDelta.coerceAtMost(50L))
                updates["lastReadAt"] = FieldValue.serverTimestamp()
            }
            val cleanTitle = lastReadTitle?.trim()?.take(200).orEmpty()
            if (cleanTitle.isNotBlank()) {
                updates["lastReadTitle"] = cleanTitle
                updates["lastReadAt"] = FieldValue.serverTimestamp()
            }
            db.collection("users").document(userId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAcademicPreferences(
        userId: String,
        displayName: String,
        stateId: String,
        boardId: String,
        collegeId: String,
        branchId: String,
        semester: Int,
        onboardingCompleted: Boolean = true,
        mobileNumber: String = "",
        collegeName: String = "",
        courseName: String = "",
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val currentUid = requireUserId()
            check(currentUid == userId) { "Refusing cross-user preference update." }
            val safeName = displayName.trim().take(100).ifBlank { "Diploma Student" }
            val safeSem = semester.coerceIn(1, 8)
            val safeMobile = mobileNumber.trim().take(20)
            val safeCollegeName = collegeName.trim().take(180)
            val safeCourseName = courseName.trim().take(120)
            db.collection("users").document(userId).update(
                mapOf(
                    "displayName" to safeName,
                    "stateId" to stateId,
                    "boardId" to boardId,
                    "collegeId" to collegeId,
                    "collegeName" to safeCollegeName,
                    "branchId" to branchId,
                    "courseName" to safeCourseName,
                    "mobileNumber" to safeMobile,
                    "semester" to safeSem,
                    "onboardingCompleted" to onboardingCompleted,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Super Admin only — lists all registered students, staff, and admins. */
    fun observeAllUsers(): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "users")
                }
                throw error
            }

    /** Super Admin only — enables or suspends a student or staff account. */
    suspend fun setUserActiveStatus(targetUid: String, active: Boolean): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Super Admin only — promotes an existing user to STAFF or reverts to STUDENT. */
    suspend fun updateUserRole(targetUid: String, role: UserRole): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            val adminUid = requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "role" to role.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            if (role == UserRole.SUPER_ADMIN) {
                val targetDoc = db.collection("users").document(targetUid).get().await()
                val email = targetDoc.getString("email").orEmpty().ifBlank { "admin@diplomastudyhub.app" }
                db.collection("admins").document(targetUid).set(
                    mapOf(
                        "uid" to targetUid,
                        "email" to email,
                        "grantedBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Super Admin only — updates an existing Student's branch access scope and activates their account. */
    suspend fun updateStudentBranchAccess(
        targetUid: String,
        allowedBranchIds: List<String>,
        canAccessAllBranches: Boolean,
        primaryBranchId: String = "",
    ): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            val cleanBranches = allowedBranchIds.distinct().take(30)
            val resolvedPrimary = when {
                canAccessAllBranches -> primaryBranchId
                primaryBranchId.isNotBlank() && primaryBranchId in cleanBranches -> primaryBranchId
                else -> cleanBranches.firstOrNull().orEmpty()
            }
            val updates = linkedMapOf<String, Any>(
                "allowedBranchIds" to cleanBranches,
                "canAccessAllBranches" to canAccessAllBranches,
                "active" to true,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (resolvedPrimary.isNotBlank() || !canAccessAllBranches) {
                updates["branchId"] = resolvedPrimary
            }
            db.collection("users").document(targetUid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
