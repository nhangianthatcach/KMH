package com.mymoney.app.core.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PinHasher {
    private const val ITERATIONS = 15_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    data class HashedPin(val hashBase64: String, val saltBase64: String)

    fun hashPin(pin: String, saltBase64: String? = null): HashedPin {
        val salt = if (saltBase64 != null) {
            Base64.getDecoder().decode(saltBase64)
        } else {
            ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        }
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return HashedPin(
            hashBase64 = Base64.getEncoder().encodeToString(derived),
            saltBase64 = Base64.getEncoder().encodeToString(salt)
        )
    }

    fun verifyPin(pin: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
        if (storedHashBase64.isBlank() || storedSaltBase64.isBlank()) return false
        val computed = hashPin(pin, storedSaltBase64)
        val a = Base64.getDecoder().decode(computed.hashBase64)
        val b = Base64.getDecoder().decode(storedHashBase64)
        return MessageDigest.isEqual(a, b)
    }
}
