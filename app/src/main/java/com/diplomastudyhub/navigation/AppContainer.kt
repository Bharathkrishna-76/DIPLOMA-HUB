package com.diplomastudyhub.navigation

import android.content.Context
import com.diplomastudyhub.data.local.DiplomaCacheDatabase
import com.diplomastudyhub.data.local.PreferencesDataStore
import com.diplomastudyhub.data.local.StudyCompanionStore
import com.diplomastudyhub.data.remote.BackendNetworkClient
import com.diplomastudyhub.data.repository.AcademicCatalogRepository
import com.diplomastudyhub.data.repository.BookmarkRepository
import com.diplomastudyhub.data.repository.MaterialRepository
import com.diplomastudyhub.data.repository.StaffAdminRepository
import com.diplomastudyhub.data.repository.UserRepository
import com.diplomastudyhub.updater.GitHubReleaseUpdater
import com.example.BuildConfig
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Clean constructor-injection container resolving the provisioned named Firestore database ID
 * (`firestore_database_id`), Room local cache database, DataStore preferences,
 * authenticated Retrofit backend client, and GitHub Releases in-app updater at the DI boundary.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    var dynamicBackendBaseUrl: String = BuildConfig.BACKEND_BASE_URL

    val firestoreDatabaseId: String = resolveFirestoreDatabaseId(appContext)
    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(firestoreDatabaseId)

    @Suppress("DiscouragedApi")
    private fun resolveFirestoreDatabaseId(context: Context): String {
        val resId = context.resources.getIdentifier(
            "firestore_database_id",
            "string",
            context.packageName,
        )
        if (resId == 0) return "(default)"
        return runCatching { context.getString(resId) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "(default)"
    }
    val roomDatabase: DiplomaCacheDatabase = DiplomaCacheDatabase.getInstance(appContext)
    val preferencesDataStore: PreferencesDataStore = PreferencesDataStore(appContext)
    val studyCompanionStore: StudyCompanionStore = StudyCompanionStore(appContext)

    val backendClient: BackendNetworkClient = BackendNetworkClient(
        context = appContext,
        baseUrlProvider = { dynamicBackendBaseUrl },
    )

    val releaseUpdater: GitHubReleaseUpdater = GitHubReleaseUpdater(appContext)

    val userRepository: UserRepository = UserRepository(firestore)
    val catalogRepository: AcademicCatalogRepository = AcademicCatalogRepository(firestore)
    val materialRepository: MaterialRepository = MaterialRepository(
        db = firestore,
        cachedMaterialDao = roomDatabase.cachedMaterialDao(),
    )
    val bookmarkRepository: BookmarkRepository = BookmarkRepository(
        db = firestore,
        cachedBookmarkDao = roomDatabase.cachedBookmarkDao(),
    )
    val staffAdminRepository: StaffAdminRepository = StaffAdminRepository(firestore)
}
