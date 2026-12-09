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
    val fileSizeBytes: Long = 0L,
    val message: String = "",
)

@JsonClass(generateAdapter = true)
data class AdminDriveStatusResponse(
    val connected: Boolean = false,
    val expectedAdminEmail: String = "echo.cloud76@gmail.com",
    val linkedEmail: String = "",
    val linkedDisplayName: String = "",
    val matchesExpectedAdmin: Boolean = false,
    val rootFolderName: String = "DiplomaStudyHub",
    val quotaUsedBytes: Long = 0L,
    val quotaLimitBytes: Long = 0L,
    val message: String = "",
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

    private fun normalizedBaseUrl(): String {
        val raw = baseUrlProvider().trim().ifBlank { BuildConfig.BACKEND_BASE_URL }
        return if (raw.endsWith("/")) raw else "$raw/"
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

    suspend fun fetchAdminDriveStatus(): Result<AdminDriveStatusResponse> = withContext(Dispatchers.IO) {
        try {
            val (bearer, appCheck) = getAuthHeaders()
            val response = createApi().getAdminDriveStatus(bearer, appCheck)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(
                    IllegalStateException("Admin Drive status returned HTTP ${response.code()}. Deploy backend/ Cloud Run service and configure its URL in Admin Settings.")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestAdminDriveConnectUrl(adminDriveEmail: String): Result<AdminDriveConnectResponse> =
        withContext(Dispatchers.IO) {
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
                    Result.failure(
                        IllegalStateException("Drive OAuth connect endpoint returned HTTP ${response.code()}. Deploy backend/ Cloud Run service with your Google OAuth credentials.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun uploadPdfToBackend(
        fileUri: Uri,
        fileName: String,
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
        try {
            val (bearer, appCheck) = getAuthHeaders()
            val bytes = context.contentResolver.openInputStream(fileUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected PDF file."))
            val fileBody = bytes.toRequestBody("application/pdf".toMediaType())
            val filePart = MultipartBody.Part.createFormData("file", fileName, fileBody)
            val textType = "text/plain".toMediaType()
            val response = createApi().uploadMaterialPdf(
                bearerToken = bearer,
                appCheckToken = appCheck,
                file = filePart,
                stateId = stateId.toRequestBody(textType),
                stateName = stateName.ifBlank { "AllIndia" }.toRequestBody(textType),
                boardId = boardId.toRequestBody(textType),
                boardName = boardName.ifBlank { "General" }.toRequestBody(textType),
                collegeId = collegeId.toRequestBody(textType),
                collegeName = collegeName.ifBlank { "General" }.toRequestBody(textType),
                branchId = branchId.toRequestBody(textType),
                branchName = branchName.toRequestBody(textType),
                semester = "Semester_$semester".toRequestBody(textType),
                subjectId = subjectId.toRequestBody(textType),
                subjectName = subjectName.ifBlank { "General" }.toRequestBody(textType),
                category = category.toRequestBody(textType),
                title = title.toRequestBody(textType),
            )
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(
                    IllegalStateException("Backend upload returned HTTP ${response.code()}. Ensure the Cloud Run backend is deployed and linked to Admin Gmail Google Drive.")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backend PDF upload failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Streams PDF content from the trusted backend into app-private cacheDir only
     * (never shared external storage) for in-app PdfRenderer viewing.
     */
    suspend fun streamPdfToPrivateCache(materialId: String): Result<File> = withContext(Dispatchers.IO) {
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
                        404 -> "Document PDF not found on private Drive storage (404)."
                        else -> "Unable to stream document (HTTP ${response.code})."
                    }
                    return@withContext Result.failure(IllegalStateException(reason))
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty PDF response stream."))

                val secureDir = File(context.cacheDir, "secure_pdf_sessions").apply { mkdirs() }
                val targetFile = File(secureDir, "session_${materialId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf")
                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                }
                Result.success(targetFile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "PDF stream failed for $materialId: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun createStaffViaBackend(request: CreateStaffRequest): Result<CreateStaffResponse> =
        withContext(Dispatchers.IO) {
            try {
                val (bearer, appCheck) = getAuthHeaders()
                val response = createApi().createStaffAccount(bearer, appCheck, request)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(
                        IllegalStateException("Staff provisioning endpoint returned HTTP ${response.code()}. Deploy backend/ Cloud Run service to provision Staff accounts via Firebase Admin SDK.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun dispatchNotificationViaBackend(request: NotificationDispatchRequest): Result<ApiStatusResponse> =
        withContext(Dispatchers.IO) {
            try {
                val (bearer, appCheck) = getAuthHeaders()
                val response = createApi().dispatchTopicNotification(bearer, appCheck, request)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(IllegalStateException("FCM dispatch returned HTTP ${response.code()}"))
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
