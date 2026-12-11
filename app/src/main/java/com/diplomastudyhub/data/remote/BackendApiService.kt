package com.diplomastudyhub.data.remote

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.diplomastudyhub.core.model.DocumentFormat
import com.diplomastudyhub.data.repository.MaterialRepository
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.auth
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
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
    private val materialRepository: MaterialRepository? = null,
) {
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private fun rawConfiguredUrl(): String {
        val dynamic = baseUrlProvider().trim()
        if (dynamic.isNotBlank()) return dynamic
        return BuildConfig.BACKEND_BASE_URL.trim()
    }

    fun isAppsScriptConfigured(): Boolean =
        PersonalDriveScriptTemplate.isAppsScriptUrl(rawConfiguredUrl())

    fun isBackendConfigured(): Boolean {
        val raw = rawConfiguredUrl()
        if (raw.isBlank()) return false
        val lower = raw.lowercase()
        val hasScheme = lower.startsWith("https://") || lower.startsWith("http://")
        val isPlaceholder = lower.contains("example.com") || lower.contains("your-cloud-run")
        return hasScheme && !isPlaceholder
    }

    fun isCustomBackendConfigured(): Boolean =
        isBackendConfigured() && !isAppsScriptConfigured()

    fun isBuiltInVaultActive(): Boolean =
        !isAppsScriptConfigured() && !isCustomBackendConfigured()

    private fun unconfiguredBackendError(): IllegalStateException =
        IllegalStateException(
            "Optional external server URL is not set. Built-in Cloud Storage is active by default."
        )

    private fun normalizedBaseUrl(): String {
        val raw = rawConfiguredUrl()
        return if (raw.endsWith("/")) raw else "$raw/"
    }

    suspend fun readSelectedDocumentBytes(fileUri: Uri): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(fileUri)?.use { it.readBytes() }
                ?: throw IllegalArgumentException("Unable to read selected document.")
        }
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

    private fun appendQueryParam(baseUrl: String, query: String): String =
        if (baseUrl.contains("?")) "$baseUrl&$query" else "$baseUrl?$query"

    private fun parseAppsScriptStatus(rawJson: String): AdminDriveStatusResponse {
        val json = JSONObject(rawJson)
        if (!json.optBoolean("ok", true) && json.has("error")) {
            throw IllegalStateException(json.optString("error", "Personal Drive script error."))
        }
        val linkedEmail = json.optString("linkedEmail", "").trim().lowercase()
        val expected = DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL
        val matches = json.optBoolean("matchesExpectedAdmin", linkedEmail == expected)
        val connected = json.optBoolean("connected", matches)
        val rootFolder = json.optString("rootFolderName", DocumentFormat.APP_DRIVE_ROOT_FOLDER)
            .ifBlank { DocumentFormat.APP_DRIVE_ROOT_FOLDER }
        val message = json.optString("message", "").ifBlank {
            if (connected) {
                "Personal Google Drive linked ($linkedEmail → $rootFolder)."
            } else {
                "Deploy the free Apps Script while signed in as $expected."
            }
        }
        return AdminDriveStatusResponse(
            connected = connected,
            expectedAdminEmail = expected,
            linkedEmail = linkedEmail,
            matchesExpectedAdmin = matches,
            rootFolderName = rootFolder,
            message = message,
        )
    }

    suspend fun checkBackendHealth(): Result<String> = withContext(Dispatchers.IO) {
        if (isBuiltInVaultActive()) {
            return@withContext Result.success(
                "Built-in Cloud Storage is active and ready (zero setup required)."
            )
        }
        if (isAppsScriptConfigured()) {
            return@withContext fetchAdminDriveStatus().map { status ->
                if (status.connected) {
                    "Personal Google Drive relay reachable (${status.linkedEmail} → ${status.rootFolderName})."
                } else {
                    status.message
                }
            }
        }
        try {
            val healthzRequest = Request.Builder()
                .url("${normalizedBaseUrl()}healthz")
                .get()
                .build()
            okHttpClient.newCall(healthzRequest).execute().use { response ->
                if (response.isSuccessful) {
                    return@withContext Result.success("Storage server reachable at ${normalizedBaseUrl().removeSuffix("/")}")
                }
            }
            val fallbackRequest = Request.Builder()
                .url("${normalizedBaseUrl()}health")
                .get()
                .build()
            okHttpClient.newCall(fallbackRequest).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success("Storage server reachable at ${normalizedBaseUrl().removeSuffix("/")}")
                } else {
                    Result.failure(
                        IllegalStateException("Storage server responded with HTTP ${response.code}. Verify the HTTPS URL in Admin Settings.")
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Cannot reach storage server (${e.message ?: "connection failed"}). Check the HTTPS URL and internet connection.")
            )
        }
    }

    suspend fun fetchAdminDriveStatus(): Result<AdminDriveStatusResponse> = withContext(Dispatchers.IO) {
        if (isBuiltInVaultActive()) {
            return@withContext Result.success(
                AdminDriveStatusResponse(
                    connected = true,
                    expectedAdminEmail = DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                    linkedEmail = DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                    matchesExpectedAdmin = true,
                    rootFolderName = DocumentFormat.APP_DRIVE_ROOT_FOLDER,
                    message = "Built-in Cloud Storage active — uploads and in-app reading work immediately with zero setup.",
                )
            )
        }
        if (isAppsScriptConfigured()) {
            return@withContext try {
                val url = appendQueryParam(rawConfiguredUrl(), "action=status")
                val request = Request.Builder().url(url).get().build()
                okHttpClient.newCall(request).execute().use { response ->
                    val bodyText = response.body?.string().orEmpty().trim()
                    if (!response.isSuccessful || !bodyText.startsWith("{")) {
                        return@withContext Result.failure(
                            IllegalStateException(
                                "Personal Drive Apps Script returned HTTP ${response.code}. Ensure deployment access is set to 'Anyone' and URL ends with /exec."
                            )
                        )
                    }
                    Result.success(parseAppsScriptStatus(bodyText))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException("Personal Drive check failed: ${e.message ?: "Unable to reach Apps Script URL."}")
                )
            }
        }
        try {
            val (bearer, appCheck) = getAuthHeaders()
            val response = createApi().getAdminDriveStatus(bearer, appCheck)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                val detail = extractErrorMessage(
                    response,
                    "Storage status returned HTTP ${response.code()}. Verify the HTTPS URL in Admin Settings.",
                )
                Result.failure(IllegalStateException(detail))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Storage check failed: ${e.message ?: "Unable to reach server."}")
            )
        }
    }

    suspend fun requestAdminDriveConnectUrl(adminDriveEmail: String): Result<AdminDriveConnectResponse> =
        withContext(Dispatchers.IO) {
            if (!isCustomBackendConfigured()) {
                return@withContext Result.success(
                    AdminDriveConnectResponse(
                        authUrl = PersonalDriveScriptTemplate.APPS_SCRIPT_START_URL,
                        expectedAdminEmail = DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                    )
                )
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
                    if (!body.authUrl.startsWith("https://accounts.google.com/")) {
                        return@withContext Result.failure(
                            IllegalStateException("Unexpected OAuth authorization host returned by server.")
                        )
                    }
                    Result.success(body)
                } else {
                    val detail = extractErrorMessage(
                        response,
                        "Drive connect endpoint returned HTTP ${response.code()}.",
                    )
                    Result.failure(IllegalStateException(detail))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException("Unable to start Drive sign-in: ${e.message ?: "Cannot reach server."}")
                )
            }
        }

    private class ProgressRequestBody(
        private val content: ByteArray,
        private val mediaType: MediaType,
        private val onProgress: (bytesWritten: Long, totalBytes: Long) -> Unit,
    ) : RequestBody() {
        override fun contentType(): MediaType = mediaType
        override fun contentLength(): Long = content.size.toLong()
        override fun writeTo(sink: BufferedSink) {
            val total = content.size.toLong().coerceAtLeast(1L)
            var offset = 0
            val chunkSize = 16 * 1024
            onProgress(0L, total)
            while (offset < content.size) {
                val toWrite = minOf(chunkSize, content.size - offset)
                sink.write(content, offset, toWrite)
                offset += toWrite
                onProgress(offset.toLong(), total)
            }
        }
    }

    private suspend fun uploadViaAppsScript(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        stateName: String,
        boardName: String,
        collegeName: String,
        branchName: String,
        semester: Int,
        subjectName: String,
        category: String,
        title: String,
        onProgress: (fraction: Float, bytesSent: Long, totalBytes: Long) -> Unit = { _, _, _ -> },
    ): Result<DriveUploadResponse> = withContext(Dispatchers.IO) {
        try {
            val totalFileBytes = bytes.size.toLong().coerceAtLeast(1L)
            onProgress(0.10f, 0L, totalFileBytes)
            val segments = JSONArray().apply {
                stateName.trim().takeIf { it.isNotBlank() }?.let { put(it) }
                boardName.trim().takeIf { it.isNotBlank() }?.let { put(it) }
                collegeName.trim().takeIf { it.isNotBlank() }?.let { put(it) }
                put(branchName.trim().ifBlank { "General Branch" })
                put("Semester ${semester.coerceIn(1, 8)}")
                subjectName.trim().takeIf { it.isNotBlank() }?.let { put(it) }
                category.trim().takeIf { it.isNotBlank() }?.let { put(it) }
            }
            val payload = JSONObject().apply {
                put("action", "upload")
                put("fileName", fileName)
                put("mimeType", mimeType)
                put("title", title.trim())
                put("folderSegments", segments)
                put("fileBase64", Base64.encodeToString(bytes, Base64.NO_WRAP))
            }
            val payloadBytes = payload.toString().toByteArray(Charsets.UTF_8)
            val requestBody = ProgressRequestBody(
                content = payloadBytes,
                mediaType = "application/json; charset=utf-8".toMediaType(),
                onProgress = { sent, total ->
                    val wireRatio = (sent.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    val mappedFileBytes = (totalFileBytes * wireRatio).toLong()
                    onProgress(0.14f + wireRatio * 0.72f, mappedFileBytes, totalFileBytes)
                },
            )
            val request = Request.Builder()
                .url(rawConfiguredUrl())
                .post(requestBody)
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful || !bodyText.startsWith("{")) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Personal Drive upload failed (HTTP ${response.code}). Verify the Apps Script Web App URL in Admin Settings."
                        )
                    )
                }
                val json = JSONObject(bodyText)
                if (!json.optBoolean("ok", false)) {
                    return@withContext Result.failure(
                        IllegalStateException(json.optString("error", "Personal Drive upload rejected."))
                    )
                }
                val fileId = json.optString("driveFileId", "").trim()
                if (fileId.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Personal Drive did not return a valid file ID.")
                    )
                }
                Result.success(
                    DriveUploadResponse(
                        driveFileId = fileId,
                        folderPath = json.optString(
                            "folderPath",
                            PersonalDriveScriptTemplate.buildStructuredFolderPath(
                                stateName = stateName,
                                boardName = boardName,
                                collegeName = collegeName,
                                branchName = branchName,
                                semester = semester,
                                subjectName = subjectName,
                                category = category,
                            )
                        ),
                        driveOwnerEmail = json.optString("driveOwnerEmail", DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL),
                        fileName = json.optString("fileName", fileName),
                        mimeType = json.optString("mimeType", mimeType),
                        fileSizeBytes = json.optLong("fileSizeBytes", bytes.size.toLong()),
                        message = json.optString("message", "Saved structure-wise to Personal Google Drive."),
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Apps Script Drive upload failed: ${e.message}")
            Result.failure(
                IllegalStateException("Personal Drive upload failed: ${e.message ?: "Check internet connection."}")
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
        onProgress: (fraction: Float, bytesSent: Long, totalBytes: Long) -> Unit = { _, _, _ -> },
    ): Result<DriveUploadResponse> = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(fileUri)?.use { it.readBytes() }
            ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected document."))
        val totalBytes = bytes.size.toLong().coerceAtLeast(1L)
        onProgress(0.08f, 0L, totalBytes)
        val resolvedFormat = DocumentFormat.detectOrDefault(fileName, mimeType)

        if (isAppsScriptConfigured()) {
            return@withContext uploadViaAppsScript(
                bytes = bytes,
                fileName = fileName,
                mimeType = resolvedFormat.primaryMimeType,
                stateName = stateName,
                boardName = boardName,
                collegeName = collegeName,
                branchName = branchName,
                semester = semester,
                subjectName = subjectName,
                category = category,
                title = title,
                onProgress = onProgress,
            )
        }

        if (!isCustomBackendConfigured()) {
            return@withContext Result.failure(unconfiguredBackendError())
        }
        try {
            val (bearer, appCheck) = getAuthHeaders()
            val fileBody = ProgressRequestBody(
                content = bytes,
                mediaType = resolvedFormat.primaryMimeType.toMediaType(),
                onProgress = { sent, total ->
                    val ratio = (sent.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    onProgress(0.14f + ratio * 0.72f, sent, total)
                },
            )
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
                onProgress(0.92f, totalBytes, totalBytes)
                Result.success(response.body()!!)
            } else {
                val detail = extractErrorMessage(
                    response,
                    "Storage upload returned HTTP ${response.code()}.",
                )
                Result.failure(IllegalStateException(detail))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Storage document upload failed: ${e.message}")
            Result.failure(
                IllegalStateException("Upload failed: ${e.message ?: "Unable to connect to storage server."}")
            )
        }
    }

    private suspend fun downloadViaAppsScript(
        driveFileId: String,
        targetFile: File,
        fallbackFileName: String,
        fallbackMimeType: String,
    ): Result<StreamedDocument> = withContext(Dispatchers.IO) {
        if (!isAppsScriptConfigured()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "This document is stored in Personal Google Drive. Paste the free Apps Script URL in Admin Settings to open it."
                )
            )
        }
        try {
            val cleanId = driveFileId.removePrefix(PersonalDriveScriptTemplate.APPS_SCRIPT_DRIVE_PREFIX).trim()
            val url = appendQueryParam(
                rawConfiguredUrl(),
                "action=download&fileId=${Uri.encode(cleanId)}",
            )
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful || !bodyText.startsWith("{")) {
                    return@withContext Result.failure(
                        IllegalStateException("Unable to load document from Personal Google Drive (HTTP ${response.code}).")
                    )
                }
                val json = JSONObject(bodyText)
                if (!json.optBoolean("ok", false)) {
                    return@withContext Result.failure(
                        IllegalStateException(json.optString("error", "Document not available in Personal Google Drive."))
                    )
                }
                val b64 = json.optString("fileBase64", "")
                if (b64.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Empty document returned from Personal Google Drive.")
                    )
                }
                val decoded = Base64.decode(b64, Base64.DEFAULT)
                targetFile.parentFile?.mkdirs()
                FileOutputStream(targetFile).use { it.write(decoded) }
                val resolvedName = json.optString("fileName", fallbackFileName).ifBlank { fallbackFileName }
                val resolvedMime = json.optString("mimeType", fallbackMimeType).ifBlank { fallbackMimeType }
                val resolvedFormat = DocumentFormat.detect(resolvedName, resolvedMime)
                    ?: DocumentFormat.detectOrDefault(fallbackFileName, fallbackMimeType)
                Result.success(
                    StreamedDocument(
                        file = targetFile,
                        format = resolvedFormat,
                        fileName = resolvedName.ifBlank { "document${resolvedFormat.extension}" },
                        mimeType = resolvedFormat.primaryMimeType,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Apps Script download failed: ${e.message}")
            Result.failure(
                IllegalStateException("Unable to load document from Personal Google Drive: ${e.message ?: "connection error"}")
            )
        }
    }

    /**
     * Streams PDF, Word (.docx), PowerPoint (.pptx), or Jupyter Notebook (.ipynb) content
     * from Built-in Cloud Storage, Personal Google Drive (Apps Script), or custom HTTPS server
     * into app-private cacheDir only (never shared external storage) for strictly in-app reading.
     */
    suspend fun streamDocumentToPrivateCache(
        materialId: String,
        fileNameHint: String = "",
        mimeTypeHint: String = "",
    ): Result<StreamedDocument> = withContext(Dispatchers.IO) {
        val materialMeta = materialRepository?.getMaterialById(materialId)?.getOrNull()
        val effectiveFileName = materialMeta?.fileName?.ifBlank { fileNameHint } ?: fileNameHint
        val effectiveMimeType = materialMeta?.mimeType?.ifBlank { mimeTypeHint } ?: mimeTypeHint
        val initialFormat = DocumentFormat.detectOrDefault(effectiveFileName, effectiveMimeType)
        val secureDir = File(context.cacheDir, "secure_doc_sessions").apply { mkdirs() }
        val safeId = materialId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val targetFile = File(secureDir, "session_${safeId}${initialFormat.extension}")
        val driveFileId = materialMeta?.driveFileId.orEmpty().trim()

        // 1. Built-in Zero-Setup Cloud Vault (default — works out of the box with no external server)
        if (driveFileId.startsWith(PersonalDriveScriptTemplate.FIRESTORE_VAULT_PREFIX)) {
            val repo = materialRepository
                ?: return@withContext Result.failure(IllegalStateException("Built-in cloud storage is unavailable."))
            return@withContext repo.downloadDocumentChunksFromVault(materialId, targetFile).map { file ->
                StreamedDocument(
                    file = file,
                    format = initialFormat,
                    fileName = effectiveFileName.ifBlank { "document${initialFormat.extension}" },
                    mimeType = initialFormat.primaryMimeType,
                )
            }
        }

        // 2. Optional Free Personal Google Drive via Google Apps Script
        if (driveFileId.startsWith(PersonalDriveScriptTemplate.APPS_SCRIPT_DRIVE_PREFIX)) {
            return@withContext downloadViaAppsScript(
                driveFileId = driveFileId,
                targetFile = targetFile,
                fallbackFileName = effectiveFileName,
                fallbackMimeType = effectiveMimeType,
            )
        }

        // 3. Optional Custom HTTPS Storage Server (if explicitly configured)
        if (isCustomBackendConfigured()) {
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
                            404 -> "Document not found on storage server (404)."
                            else -> "Unable to load document (HTTP ${response.code})."
                        }
                        return@withContext Result.failure(IllegalStateException(reason))
                    }
                    val body = response.body
                        ?: return@withContext Result.failure(IllegalStateException("Empty document response stream."))

                    val responseMime = response.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                    val dispositionFileName = response.header("Content-Disposition")
                        ?.let { Regex("filename=\"?([^\";]+)\"?").find(it)?.groupValues?.getOrNull(1) }
                        .orEmpty()
                    val resolvedFileName = dispositionFileName.ifBlank { effectiveFileName }
                    val resolvedFormat = DocumentFormat.detect(
                        fileName = resolvedFileName,
                        mimeType = responseMime.ifBlank { effectiveMimeType },
                    ) ?: initialFormat

                    val finalFile = File(secureDir, "session_${safeId}${resolvedFormat.extension}")
                    body.byteStream().use { input ->
                        FileOutputStream(finalFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    return@withContext Result.success(
                        StreamedDocument(
                            file = finalFile,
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
                return@withContext Result.failure(e)
            }
        }

        // 4. Fallback: check built-in cloud vault chunks before returning a clean message
        if (materialRepository != null) {
            val fallback = materialRepository.downloadDocumentChunksFromVault(materialId, targetFile)
            if (fallback.isSuccess) {
                return@withContext fallback.map { file ->
                    StreamedDocument(
                        file = file,
                        format = initialFormat,
                        fileName = effectiveFileName.ifBlank { "document${initialFormat.extension}" },
                        mimeType = initialFormat.primaryMimeType,
                    )
                }
            }
        }

        Result.failure(
            IllegalStateException(
                "Document file could not be loaded. Re-upload this file or verify the optional Personal Drive link in Admin Settings."
            )
        )
    }

    suspend fun streamPdfToPrivateCache(materialId: String): Result<File> =
        streamDocumentToPrivateCache(materialId).map { it.file }

    suspend fun createStaffViaBackend(request: CreateStaffRequest): Result<CreateStaffResponse> =
        withContext(Dispatchers.IO) {
            if (!isCustomBackendConfigured()) {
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
            if (!isCustomBackendConfigured()) {
                return@withContext Result.success(ApiStatusResponse(ok = true, message = "Saved in-app notification."))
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
