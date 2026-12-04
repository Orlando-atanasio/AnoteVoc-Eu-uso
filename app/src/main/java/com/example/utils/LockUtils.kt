package com.example.utils

import java.security.MessageDigest
import java.security.SecureRandom

object LockUtils {
    private const val ITERATIONS = 20_000
    private val secureRandom = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(password: String, saltHex: String): String {
        val saltBytes = hexToBytes(saltHex)
        val passBytes = password.toByteArray(Charsets.UTF_8)
        var data = ByteArray(saltBytes.size + passBytes.size)
        System.arraycopy(saltBytes, 0, data, 0, saltBytes.size)
        System.arraycopy(passBytes, 0, data, saltBytes.size, passBytes.size)

        val digest = MessageDigest.getInstance("SHA-256")
        repeat(ITERATIONS) {
            digest.reset()
            data = digest.digest(data)
        }
        return data.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(password: String, saltHex: String?, expectedHash: String?): Boolean {
        if (saltHex.isNullOrBlank() || expectedHash.isNullOrBlank()) return false
        val actual = hashPassword(password, saltHex)
        return actual.equals(expectedHash, ignoreCase = true)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = if (hex.length % 2 == 0) hex else "0$hex"
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
