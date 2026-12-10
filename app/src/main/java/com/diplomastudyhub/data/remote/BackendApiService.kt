package com.diplomastudyhub.data.remote

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.auth
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class DriveUploadResponse(
    val driveFileId: String = "",
    val folderPath: String = "",
    val driveOwnerEmail: String = "",
    val fileName: String = "",
    val mimeType: String = "application/pdf",
    val fileSizeBytes: Long = 0L,
    val message: String = "",
)

@JsonClass(generateAdapter = true)
data class AdminDriveStatusResponse(
    val connected: Boolean = false,
    val expectedAdminEmail: String = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
    val linkedEmail: String = "",
    val linkedDisplayName: String = "",
    val matchesExpectedAdmin: Boolean = false,
    val rootFolderName: String = com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER,
    val quotaUsedBytes: Long = 0L,
    val quotaLimitBytes: Long = 0L,
    val message: String = "",
)

data class StreamedDocument(
    val file: File,
    val format: com.diplomastudyhub.core.model.DocumentFormat,
    val fileName: String,
    val mimeType: String,
)

@JsonClass(generateAdapter = true)
data class AdminDriveConnectRequest(
    val adminDriveEmail: String,
)

@JsonClass(generateAdapter = true)
data class AdminDriveConnectResponse(
    val authUrl: String = "",
    val expectedAdminEmail: String = "",
)

@JsonClass(generateAdapter = true)
data class CreateStaffRequest(
    val displayName: String,
    val email: String,
    val stateIds: List<String>,
    val boardIds: List<String>,
    val collegeIds: List<String>,
    val branchIds: List<String>,
)

@JsonClass(generateAdapter = true)
data class CreateStaffResponse(
    val uid: String = "",
    val email: String = "",
    val inviteResetLinkSent: Boolean = false,
    val message: String = "",
)

@JsonClass(generateAdapter = true)
data class NotificationDispatchRequest(
    val title: String,
    val body: String,
    val targetRole: String,
    val targetBranchId: String,
    val targetSemester: Int,
    val materialId: String = "",
)

@JsonClass(generateAdapter = true)
data class ApiStatusResponse(
    val ok: Boolean = false,
    val message: String = "",
)

interface BackendApiService {
    @GET("api/v1/admin/drive/status")
    suspend fun getAdminDriveStatus(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String,
    ): Response<AdminDriveStatusResponse>

    @POST("api/v1/admin/drive/connect-url")
    suspend fun requestAdminDriveConnectUrl(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String,
        @Body request: AdminDriveConnectRequest,
    ): Response<AdminDriveConnectResponse>

    @Multipart
    @POST("api/v1/materials/upload")
    suspend fun uploadMaterialPdf(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String,
        @Part file: MultipartBody.Part,
        @Part("stateId") stateId: okhttp3.RequestBody,
        @Part("stateName") stateName: okhttp3.RequestBody,
        @Part("boardId") boardId: okhttp3.RequestBody,
        @Part("boardName") boardName: okhttp3.RequestBody,
        @Part("collegeId") collegeId: okhttp3.RequestBody,
        @Part("collegeName") collegeName: okhttp3.RequestBody,
        @Part("branchId") branchId: okhttp3.RequestBody,
        @Part("branchName") branchName: okhttp3.RequestBody,
        @Part("semester") semester: okhttp3.RequestBody,
        @Part("subjectId") subjectId: okhttp3.RequestBody,
        @Part("subjectName") subjectName: okhttp3.RequestBody,
        @Part("category") category: okhttp3.RequestBody,
        @Part("title") title: okhttp3.RequestBody,
    ): Response<DriveUploadResponse>

    @DELETE("api/v1/materials/{materialId}")
    suspend fun deleteDriveMaterial(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String,
        @Path("materialId") materialId: String,
    ): Response<ApiStatusResponse>

    @POST("api/v1/admin/staff")
    suspend fun createStaffAccount(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String,
        @Body request: CreateStaffRequest,
    ): Response<CreateStaffResponse>

    @POST("api/v1/admin/notifications/dispatch")
    suspend fun dispatchTopicNotification(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String,
        @Body request: NotificationDispatchRequest,
    ): Response<ApiStatusResponse>
}

class BackendNetworkClient(
    private val context: Context,
    private val baseUrlProvider: () -> String = { BuildConfig.BACKEND_BASE_URL },
) {
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private fun rawConfiguredUrl(): String =
        baseUrlProvider().trim().ifBlank { BuildConfig.BACKEND_BASE_URL.trim() }

    fun isBackendConfigured(): Boolean {
        val raw = rawConfiguredUrl()
        if (raw.isBlank()) return false
        val lower = raw.lowercase()
        val hasScheme = lower.startsWith("https://") || lower.startsWith("http://")
        val isPlaceholder = lower.contains("example.com") || lower.contains("your-cloud-run")
        return hasScheme && !isPlaceholder
    }

    private fun unconfiguredBackendError(): IllegalStateException =
        IllegalStateException(
            "Google Drive backend URL is not configured. Open Admin Console → Settings, enter your deployed Cloud Run HTTPS URL, and tap Save."
        )

    private fun normalizedBaseUrl(): String {
        val raw = rawConfiguredUrl()
        return if (raw.endsWith("/")) raw else "$raw/"
    }

    private fun extractErrorMessage(response: Response<*>, fallback: String): String {
        val raw = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("").trim()
        if (raw.isNotBlank()) {
            val parsed = runCatching {
                val json = org.json.JSONObject(raw)
                val err = json.optString("error", "").trim()
                val detail = json.optString("detail", "").trim()
                when {
                    err.isNotBlank() && detail.isNotBlank() -> "$err: $detail"
                    detail.isNotBlank() -> detail
                    err.isNotBlank() -> err
                    else -> ""
                }
            }.getOrDefault("")
            if (parsed.isNotBlank()) return parsed
        }
        return fallback
    }

    private fun createApi(): BackendApiService {
        return Retrofit.Builder()
            .baseUrl(normalizedBaseUrl())
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(BackendApiService::class.java)
    }

    private suspend fun getAuthHeaders(): Pair<String, String> {
        val user = Firebase.auth.currentUser
            ?: throw IllegalStateException("Authentication required to contact backend.")
        val idToken = user.getIdToken(false).await().token
            ?: throw IllegalStateException("Unable to obtain Firebase ID token.")
        val appCheckToken = try {
            FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
        } catch (e: Exception) {
            Log.d(TAG, "App Check token unavailable in local/debug mode: ${e.message}")
            ""
        }
        return "Bearer $idToken" to appCheckToken
    }

    suspend fun checkBackendHealth(): Result<String> = withContext(Dispatchers.IO) {
        if (!isBackendConfigured()) {
            return@withContext Result.failure(unconfiguredBackendError())
        }
        try {
            val request = Request.Builder()
                .url("${normalizedBaseUrl()}health")
                .get()
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success("Backend reachable at ${normalizedBaseUrl().removeSuffix("/")}")
                } else {
                    Result.failure(
                        IllegalStateException("Backend server responded with HTTP ${response.code}. Verify your Cloud Run service URL.")
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Cannot reach backend server (${e.message ?: "connection failed"}). Check your Cloud Run HTTPS URL and internet connection.")
            )
        }
    }

    suspend fun fetchAdminDriveStatus(): Result<AdminDriveStatusResponse> = withContext(Dispatchers.IO) {
        if (!isBackendConfigured()) {
            return@withContext Result.failure(unconfiguredBackendError())
        }
        try {
            val (bearer, appCheck) = getAuthHeaders()
            val response = createApi().getAdminDriveStatus(bearer, appCheck)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                val detail = extractErrorMessage(
                    response,
                    "Admin Drive status returned HTTP ${response.code()}. Verify your Cloud Run service URL and Google OAuth credentials.",
                )
                Result.failure(IllegalStateException(detail))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Google Drive check failed: ${e.message ?: "Unable to reach backend server."}")
            )
        }
    }

    suspend fun requestAdminDriveConnectUrl(adminDriveEmail: String): Result<AdminDriveConnectResponse> =
        withContext(Dispatchers.IO) {
            if (!isBackendConfigured()) {
                return@withContext Result.failure(unconfiguredBackendError())
            }
            try {
                val (bearer, appCheck) = getAuthHeaders()
                val response = createApi().requestAdminDriveConnectUrl(
                    bearerToken = bearer,
                    appCheckToken = appCheck,
                    request = AdminDriveConnectRequest(adminDriveEmail = adminDriveEmail.trim()),
                )
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    // Validate OAuth URL strictly points to Google's official HTTPS accounts host
                    if (!body.authUrl.startsWith("https://accounts.google.com/")) {
                        return@withContext Result.failure(
                            IllegalStateException("Unexpected OAuth authorization host returned by backend.")
                        )
                    }
                    Result.success(body)
                } else {
                    val detail = extractErrorMessage(
                        response,
                        "Drive OAuth connect endpoint returned HTTP ${response.code()}. Ensure Google OAuth client credentials are configured on your Cloud Run backend.",
                    )
                    Result.failure(IllegalStateException(detail))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException("Unable to start Google Drive sign-in: ${e.message ?: "Cannot reach backend server."}")
                )
            }
        }

    suspend fun uploadPdfToBackend(
        fileUri: Uri,
        fileName: String,
        mimeType: String? = null,
        stateId: String = "",
        stateName: String,
        boardId: String = "",
        boardName: String,
        collegeId: String = "",
        collegeName: String,
        branchId: String = "",
        branchName: String,
        semester: Int,
        subjectId: String = "",
        subjectName: String = "",
        category: String,
        title: String,
    ): Result<DriveUploadResponse> = withContext(Dispatchers.IO) {
        if (!isBackendConfigured()) {
            return@withContext Result.failure(unconfiguredBackendError())
        }
        try {
            val (bearer, appCheck) = getAuthHeaders()
            val bytes = context.contentResolver.openInputStream(fileUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected document."))
            val resolvedFormat = com.diplomastudyhub.core.model.DocumentFormat.detectOrDefault(fileName, mimeType)
            val fileBody = bytes.toRequestBody(resolvedFormat.primaryMimeType.toMediaType())
            val filePart = MultipartBody.Part.createFormData("file", fileName, fileBody)
            val textType = "text/plain".toMediaType()
            val response = createApi().uploadMaterialPdf(
                bearerToken = bearer,
                appCheckToken = appCheck,
                file = filePart,
                stateId = stateId.trim().toRequestBody(textType),
                stateName = stateName.trim().toRequestBody(textType),
                boardId = boardId.trim().toRequestBody(textType),
                boardName = boardName.trim().toRequestBody(textType),
                collegeId = collegeId.trim().toRequestBody(textType),
                collegeName = collegeName.trim().toRequestBody(textType),
                branchId = branchId.trim().toRequestBody(textType),
                branchName = branchName.trim().toRequestBody(textType),
                semester = "Semester_$semester".toRequestBody(textType),
                subjectId = subjectId.trim().toRequestBody(textType),
                subjectName = subjectName.trim().ifBlank { "General" }.toRequestBody(textType),
                category = category.trim().toRequestBody(textType),
                title = title.trim().toRequestBody(textType),
            )
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                val detail = extractErrorMessage(
                    response,
                    "Backend upload returned HTTP ${response.code()}. Ensure central Drive (${com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL}) is linked in Admin Settings.",
                )
                Result.failure(IllegalStateException(detail))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backend document upload failed: ${e.message}")
            Result.failure(
                IllegalStateException("Upload failed: ${e.message ?: "Unable to connect to Google Drive backend."}")
            )
        }
    }

    /**
     * Streams PDF, Word (.docx), PowerPoint (.pptx), or Jupyter Notebook (.ipynb) content
     * from the trusted backend into app-private cacheDir only (never shared external storage)
     * for strictly in-app reading.
     */
    suspend fun streamDocumentToPrivateCache(
        materialId: String,
        fileNameHint: String = "",
        mimeTypeHint: String = "",
    ): Result<StreamedDocument> = withContext(Dispatchers.IO) {
        if (!isBackendConfigured()) {
            return@withContext Result.failure(unconfiguredBackendError())
        }
        try {
            val (bearer, appCheck) = getAuthHeaders()
            val streamUrl = "${normalizedBaseUrl()}api/v1/materials/$materialId/stream"
            val request = Request.Builder()
                .url(streamUrl)
                .header("Authorization", bearer)
                .apply {
                    if (appCheck.isNotBlank()) header("X-Firebase-AppCheck", appCheck)
                }
                .get()
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val reason = when (response.code) {
                        401, 403 -> "Access denied by server authorization (${response.code})."
                        404 -> "Document not found on private Drive storage (404)."
                        else -> "Unable to stream document (HTTP ${response.code})."
                    }
                    return@withContext Result.failure(IllegalStateException(reason))
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty document response stream."))

                val responseMime = response.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                val dispositionFileName = response.header("Content-Disposition")
                    ?.let { Regex("filename=\"?([^\";]+)\"?").find(it)?.groupValues?.getOrNull(1) }
                    .orEmpty()
                val resolvedFileName = dispositionFileName.ifBlank { fileNameHint }
                val resolvedFormat = com.diplomastudyhub.core.model.DocumentFormat.detect(
                    fileName = resolvedFileName,
                    mimeType = responseMime.ifBlank { mimeTypeHint },
                ) ?: com.diplomastudyhub.core.model.DocumentFormat.detectOrDefault(fileNameHint, mimeTypeHint)

                val secureDir = File(context.cacheDir, "secure_doc_sessions").apply { mkdirs() }
                val safeId = materialId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val targetFile = File(secureDir, "session_${safeId}${resolvedFormat.extension}")
                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                }
                Result.success(
                    StreamedDocument(
                        file = targetFile,
                        format = resolvedFormat,
                        fileName = resolvedFileName.ifBlank { "document${resolvedFormat.extension}" },
                        mimeType = resolvedFormat.primaryMimeType,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Document stream failed for $materialId: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun streamPdfToPrivateCache(materialId: String): Result<File> =
        streamDocumentToPrivateCache(materialId).map { it.file }

    suspend fun createStaffViaBackend(request: CreateStaffRequest): Result<CreateStaffResponse> =
        withContext(Dispatchers.IO) {
            if (!isBackendConfigured()) {
                return@withContext Result.failure(unconfiguredBackendError())
            }
            try {
                val (bearer, appCheck) = getAuthHeaders()
                val response = createApi().createStaffAccount(bearer, appCheck, request)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    val detail = extractErrorMessage(
                        response,
                        "Staff provisioning endpoint returned HTTP ${response.code()}.",
                    )
                    Result.failure(IllegalStateException(detail))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun dispatchNotificationViaBackend(request: NotificationDispatchRequest): Result<ApiStatusResponse> =
        withContext(Dispatchers.IO) {
            if (!isBackendConfigured()) {
                return@withContext Result.failure(unconfiguredBackendError())
            }
            try {
                val (bearer, appCheck) = getAuthHeaders()
                val response = createApi().dispatchTopicNotification(bearer, appCheck, request)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    val detail = extractErrorMessage(
                        response,
                        "FCM dispatch returned HTTP ${response.code()}",
                    )
                    Result.failure(IllegalStateException(detail))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    companion object {
        private const val TAG = "BackendNetworkClient"
    }
}
