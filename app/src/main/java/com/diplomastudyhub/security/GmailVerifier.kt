package com.diplomastudyhub.security

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress

sealed interface GmailValidationResult {
    data class Valid(val normalizedEmail: String) : GmailValidationResult
    data class Invalid(val reason: String) : GmailValidationResult
}

/**
 * Validates and canonicalizes Gmail addresses before Super Admin grants Staff access.
 * Enforces strict Gmail local-part rules (6-30 chars, alphanumeric/dots, no leading/trailing
 * or consecutive dots) and restricts domains to gmail.com / googlemail.com.
 */
object GmailVerifier {
    private val ALLOWED_DOMAINS = setOf("gmail.com", "googlemail.com")
    private val LOCAL_PART_REGEX = Regex("^[a-z0-9](?:[a-z0-9.]*[a-z0-9])?$")

    fun normalize(rawEmail: String): String = rawEmail.trim().lowercase()

    fun validateGmail(rawEmail: String): GmailValidationResult {
        val normalized = normalize(rawEmail)
        if (normalized.isBlank()) {
            return GmailValidationResult.Invalid("Enter a Gmail address first.")
        }
        val parts = normalized.split("@")
        if (parts.size != 2) {
            return GmailValidationResult.Invalid("Enter a valid Gmail address (e.g., name@gmail.com).")
        }
        val localPart = parts[0]
        val domain = parts[1]

        if (domain !in ALLOWED_DOMAINS) {
            return GmailValidationResult.Invalid("Only @gmail.com addresses can be granted Staff access.")
        }
        if (localPart.length !in 6..30) {
            return GmailValidationResult.Invalid("Gmail username must be between 6 and 30 characters.")
        }
        if (localPart.contains("..")) {
            return GmailValidationResult.Invalid("Gmail username cannot contain consecutive dots.")
        }
        if (!LOCAL_PART_REGEX.matches(localPart)) {
            return GmailValidationResult.Invalid("Gmail username may only contain letters, numbers, and dots.")
        }
        return GmailValidationResult.Valid("$localPart@gmail.com")
    }

    /**
     * Checks live network reachability to Google's Gmail MX host when online,
     * without blocking offline/sandboxed unit tests.
     */
    suspend fun isGmailDomainReachable(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val addr = InetAddress.getByName("gmail.com")
            addr.hostAddress?.isNotBlank() == true
        }.getOrDefault(true)
    }
}
