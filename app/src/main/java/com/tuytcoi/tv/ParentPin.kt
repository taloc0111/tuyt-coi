package com.tuytcoi.tv

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Only a salted hash is stored, so the preferences file never holds a PIN or a child's code.
object ParentPin {
    const val LENGTH = 6
    private const val ROUNDS = 10_000

    fun wellFormed(pin: String) = (pin.length == LENGTH || pin.length == Kid.CODE_LENGTH) && pin.all { it in '0'..'9' }

    fun encode(pin: String, salt: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }): String {
        require(wellFormed(pin)) { "PIN has the wrong length" }
        return hex(salt) + ":" + hex(hash(pin, salt))
    }

    fun matches(pin: String, stored: String?): Boolean {
        val parts = stored?.split(':') ?: return false
        if (parts.size != 2 || !wellFormed(pin)) return false
        val salt = bytes(parts[0]) ?: return false
        val expected = bytes(parts[1]) ?: return false
        return MessageDigest.isEqual(expected, hash(pin, salt))
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ROUNDS, 160)).encoded

    private fun hex(data: ByteArray) = data.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

    private fun bytes(text: String): ByteArray? {
        if (text.isEmpty() || text.length % 2 != 0) return null
        val values = text.chunked(2).map { it.toIntOrNull(16) ?: return null }
        return ByteArray(values.size) { values[it].toByte() }
    }
}
