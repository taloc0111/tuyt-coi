package com.tuytcoi.tv

import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

// Codes from an authenticator app on the parents' phones (RFC 6238: SHA-1, 6 digits, 30 seconds).
// A child who sees one on screen gains nothing, because each code opens the lock only once.
object Totp {
    private const val STEP = 30_000L
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun newSecret(): String {
        val random = SecureRandom()
        return String(CharArray(32) { ALPHABET[random.nextInt(32)] })
    }

    fun uri(secret: String) = "otpauth://totp/Tuyt%20Coi?secret=$secret&issuer=Tuyt%20Coi"

    fun code(secret: String, step: Long): String {
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(bytes(secret), "HmacSHA1"))
        val hash = mac.doFinal(ByteArray(8) { (step shr (56 - 8 * it)).toByte() })
        val at = hash.last().toInt() and 15
        val number = (0..3).fold(0) { n, i -> (n shl 8) or (hash[at + i].toInt() and 0xff) } and 0x7fffffff
        return (number % 1_000_000).toString().padStart(6, '0')
    }

    // Returns the time step to remember as used, or null. One step either way forgives a small clock error.
    fun match(secret: String, code: String, now: Long, lastUsed: Long): Long? {
        val current = now / STEP
        // A step from the future was saved while the TV clock was wrong, so it says nothing about today.
        val used = if (lastUsed > current + 1) 0 else lastUsed
        return (current - 1..current + 1).firstOrNull { it > used && code(secret, it) == code }
    }

    private fun bytes(secret: String): ByteArray {
        val out = ArrayList<Byte>()
        var buffer = 0
        var bits = 0
        for (c in secret) {
            buffer = (buffer shl 5) or ALPHABET.indexOf(c)
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out += (buffer shr bits).toByte()
                buffer = buffer and ((1 shl bits) - 1)
            }
        }
        return out.toByteArray()
    }
}
