package com.penny.app.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLockManager @Inject constructor() {

    fun createSaltedPinHash(pin: String): Pair<String, String> {
        require(pin.length in 4..8 && pin.all { it.isDigit() }) { "PIN must be 4 to 8 digits." }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        return hashPin(pin, saltHex) to saltHex
    }

    fun verifyPin(pin: String, storedHash: String?, storedSaltHex: String?): Boolean {
        if (storedHash.isNullOrBlank() || storedSaltHex.isNullOrBlank()) return false
        return MessageDigest.isEqual(
            hashPin(pin, storedSaltHex).toByteArray(Charsets.UTF_8),
            storedHash.toByteArray(Charsets.UTF_8)
        )
    }

    private fun hashPin(pin: String, saltHex: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest("$saltHex:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
