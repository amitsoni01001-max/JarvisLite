package com.jarvislite.app.security

import com.jarvislite.app.model.AllowedPasscodeUser
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Pure-Kotlin App Lock passcode manager using salted SHA-256 hashing and constant-time comparison.
 * Supports an Owner passcode plus multiple individually enabled/disabled Allowed People passcodes.
 */
object AppLockManager {

    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 8
    const val MAX_ALLOWED_USERS = 10
    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 15_000L

    private val secureRandom = SecureRandom()

    fun isValidPasscode(pin: String): Boolean {
        return pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it.isDigit() }
    }

    fun generateSaltHex(numBytes: Int = 16): String {
        val bytes = ByteArray(numBytes.coerceAtLeast(8))
        secureRandom.nextBytes(bytes)
        return bytesToHex(bytes)
    }

    fun hashPasscode(pin: String, saltHex: String = generateSaltHex()): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$saltHex:$pin".toByteArray(Charsets.UTF_8))
        return "$saltHex:${bytesToHex(digest)}"
    }

    fun verifyPasscode(pin: String, storedHash: String): Boolean {
        if (!isValidPasscode(pin)) return false
        val parts = storedHash.split(':', limit = 2)
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return false
        val salt = parts[0]
        val expectedHex = parts[1].lowercase()
        val computedBytes = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        val expectedBytes = hexToBytes(expectedHex) ?: return false
        return MessageDigest.isEqual(computedBytes, expectedBytes)
    }

    fun matchPasscodeUser(pin: String, users: List<AllowedPasscodeUser>): AllowedPasscodeUser? {
        if (!isValidPasscode(pin)) return null
        val ordered = users
            .filter { it.enabled }
            .sortedByDescending { it.isOwner }
        return ordered.firstOrNull { verifyPasscode(pin, it.passcodeHash) }
    }

    fun verifyOwnerPasscode(pin: String, users: List<AllowedPasscodeUser>): Boolean {
        val owner = users.firstOrNull { it.isOwner && it.enabled } ?: return false
        return verifyPasscode(pin, owner.passcodeHash)
    }

    fun hasAnyActiveCredentials(
        users: List<AllowedPasscodeUser>,
        fingerprintEnabled: Boolean
    ): Boolean {
        return users.any { it.enabled } || fingerprintEnabled
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val hexChars = CharArray(bytes.size * 2)
        val digits = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            hexChars[i * 2] = digits[v ushr 4]
            hexChars[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hexChars)
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = hex[i * 2].digitToIntOrNull(16) ?: return null
            val lo = hex[i * 2 + 1].digitToIntOrNull(16) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
