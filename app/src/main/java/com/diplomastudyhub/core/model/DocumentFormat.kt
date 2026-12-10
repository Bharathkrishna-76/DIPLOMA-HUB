package com.diplomastudyhub.core.model

/**
 * Supported in-app study document formats.
 * All four formats are validated client-side and server-side, stored privately in
 * Super Admin's Google Drive under the "Diploma Study Hub" folder, and rendered strictly
 * inside the app without external file handoff.
 */
enum class DocumentFormat(
    val badge: String,
    val displayLabel: String,
    val extension: String,
    val primaryMimeType: String,
    val acceptedMimeTypes: Set<String>,
) {
    PDF(
        badge = "PDF",
        displayLabel = "PDF Document",
        extension = ".pdf",
        primaryMimeType = "application/pdf",
        acceptedMimeTypes = setOf("application/pdf"),
    ),
    WORD(
        badge = "WORD",
        displayLabel = "Word Document (.docx)",
        extension = ".docx",
        primaryMimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        acceptedMimeTypes = setOf(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/octet-stream",
            "application/zip",
        ),
    ),
    POWERPOINT(
        badge = "PPTX",
        displayLabel = "PowerPoint (.pptx)",
        extension = ".pptx",
        primaryMimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        acceptedMimeTypes = setOf(
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/octet-stream",
            "application/zip",
        ),
    ),
    NOTEBOOK(
        badge = "IPYNB",
        displayLabel = "Jupyter Notebook (.ipynb)",
        extension = ".ipynb",
        primaryMimeType = "application/x-ipynb+json",
        acceptedMimeTypes = setOf(
            "application/x-ipynb+json",
            "application/json",
            "text/plain",
            "application/octet-stream",
        ),
    );

    companion object {
        const val APP_DRIVE_ROOT_FOLDER = "Diploma Study Hub"
        const val LOCKED_ADMIN_DRIVE_EMAIL = "echo.cloud76@gmail.com"

        /**
         * Broad Android SAF picker MIME list covering PDF, DOCX, PPTX, and IPYNB
         * (many Android devices tag .ipynb as application/octet-stream or application/json).
         */
        val pickerMimeTypes: Array<String> = arrayOf(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/x-ipynb+json",
            "application/json",
            "application/octet-stream",
        )

        val firestoreAllowedMimeTypes: Set<String> = setOf(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/x-ipynb+json",
            "application/json",
        )

        fun fromFileName(fileName: String?): DocumentFormat? {
            val lower = fileName?.trim()?.lowercase().orEmpty()
            return when {
                lower.endsWith(".pdf") -> PDF
                lower.endsWith(".docx") -> WORD
                lower.endsWith(".pptx") -> POWERPOINT
                lower.endsWith(".ipynb") -> NOTEBOOK
                else -> null
            }
        }

        fun fromMimeType(mimeType: String?): DocumentFormat? {
            val clean = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            return when (clean) {
                "application/pdf" -> PDF
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> WORD
                "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> POWERPOINT
                "application/x-ipynb+json", "application/json" -> NOTEBOOK
                else -> null
            }
        }

        fun detect(fileName: String?, mimeType: String?): DocumentFormat? =
            fromFileName(fileName) ?: fromMimeType(mimeType)

        fun detectOrDefault(fileName: String?, mimeType: String?): DocumentFormat =
            detect(fileName, mimeType) ?: PDF
    }
}
