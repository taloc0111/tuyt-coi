package com.tuytcoi.tv

import java.security.MessageDigest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class TotpTest {
    // "12345678901234567890" from RFC 6238, in base 32.
    private val secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    @Test fun matchesThePublishedExamples() {
        val published = mapOf(59L to "287082", 1111111109L to "081804", 1111111111L to "050471",
            1234567890L to "005924", 2000000000L to "279037", 20000000000L to "353130")
        for ((seconds, code) in published) assertEquals(code, Totp.code(secret, seconds / 30))
    }

    @Test fun aCodeWorksOnceAndOnlyAroundItsTime() {
        val now = 1111111111_000L
        val code = Totp.code(secret, now / 30_000)
        val used = Totp.match(secret, code, now, 0)!!
        assertNull("used twice", Totp.match(secret, code, now, used))
        assertNotNull("30 seconds late", Totp.match(secret, code, now + 30_000, 0))
        assertNull("90 seconds late", Totp.match(secret, code, now + 90_000, 0))
        assertNull("90 seconds early", Totp.match(secret, code, now - 90_000, 0))
        assertNotNull("next code still works", Totp.match(secret, Totp.code(secret, now / 30_000 + 1), now + 30_000, used))
        for (wrong in listOf("", "12345", "abcdef", "0000000")) assertNull(Totp.match(secret, wrong, now, 0))
    }

    @Test fun aWrongTvClockDoesNotBlockLaterCodes() {
        val now = 1111111111_000L
        val farFuture = now / 30_000 + 1_000_000
        assertNotNull(Totp.match(secret, Totp.code(secret, now / 30_000), now, farFuture))
    }

    @Test fun secretsAreFreshAndReadable() {
        val made = List(20) { Totp.newSecret() }
        assertEquals(20, made.toSet().size)
        assertTrue(made.all { Regex("[A-Z2-7]{32}").matches(it) })
        assertTrue(Totp.uri(made[0]).length <= 106)
    }
}

class QrTest {
    private fun digest(m: Array<BooleanArray>): String {
        val text = m.joinToString(" ") { row -> row.fold(0L) { n, on -> n * 2 + if (on) 1 else 0 }.toString(16) }
        return MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }.take(10)
    }

    // Made with the independent Python library qrcode for every size and mask used here.
    @Test fun matchesAnotherEncoder() {
        val link = "otpauth://totp/Tuyt%20Coi?secret=ABCDEFGHIJKLMNOPQRSTUVWXYZ234567&issuer=Tuyt%20Coi"
        val expected = mapOf(
            "1234567890" to "f2d8a7d057 37c0f06cda 3a1cc62995 31541f32e1 49cf8c6254 a605efae7a af322688df a12d60ca11",
            "http://192.168.1.50:8765" to "d223918199 8393272820 8d4f15654e cdb94bc11e 43c1ccac12 5d7fde838b e128ce5c97 74ada51d05",
            "x".repeat(50) to "9e41eed6f6 eec6f7a755 2e7ae79de6 d76c246c9a f20754e404 8dcfbcb09a 60e1726218 e31cd7ccb9",
            "y".repeat(70) to "beb2b42dd2 83941d032e 6d02288628 2516c5d5f0 d7c9d7db2a 426935f060 72341bb19f f68049362e",
            link to "1fda9c4305 290ee729b2 c84d7bb08d 95e658ce85 be853d2803 f9fdf232a6 7d61015c4d d7db81cbdb")
        for ((text, masks) in expected) masks.split(' ').forEachIndexed { mask, hash ->
            assertEquals("$text mask $mask", hash, digest(Qr.encode(text, mask)))
        }
    }

    @Test fun refusesTextThatDoesNotFit() {
        assertEquals(37, Qr.encode("z".repeat(106)).size)
        assertThrows(IllegalArgumentException::class.java) { Qr.encode("z".repeat(107)) }
    }
}

class PhoneApiTest {
    private val store = Store(MemoryPrefs())
    private val api = PhoneApi(store, { byteArrayOf(7) }) { "<html>" }
    private var now = 1_000_000L

    @Before fun start() { Viewer.clear(); store.setPin("246810") }
    @After fun end() = Viewer.clear()

    private fun send(path: String, form: Map<String, String> = emptyMap(), token: String? = "-", method: String = "POST", host: String = "192.168.1.50:8765") =
        api.handle(PhoneRequest(method, path, host, token, form), now)
    private fun login(pin: String = "246810") = send("/login", mapOf("pin" to pin))
    private fun token() = login().let { assertEquals(200, it.status); it.body.substringAfter("\":\"").substringBefore('"') }

    @Test fun nothingWorksWithoutThePin() {
        for (path in listOf("/state", "/grant", "/unlock", "/logout")) {
            assertEquals(path, 401, send(path).status)
            assertEquals(path, 401, send(path, token = "").status)
        }
        assertEquals(403, login("111111").status)
        assertEquals(200, send("/", method = "GET", token = null).status)
        assertEquals(404, send("/state", method = "GET").status)
        assertArrayEquals(byteArrayOf(7), send("/icon.png", method = "GET", token = null).file)
    }

    @Test fun otherWebsitesAreRefused() {
        assertEquals(403, send("/", method = "GET", host = "evil.example:8765").status)
        assertEquals(400, send("/login", mapOf("pin" to "246810"), token = null).status)
    }

    @Test fun guessingLocksLongerEachRound() {
        val waits = mutableListOf<Int>()
        repeat(9) {
            repeat(4) { assertEquals(403, login("111111").status) }
            val locked = login("111111")
            assertEquals(429, locked.status)
            assertEquals("right PIN waits too", 429, login().status)
            waits += Regex("[0-9]+").find(locked.body)!!.value.toInt()
            now += waits.last() * 1000L
        }
        assertEquals(listOf(30, 60, 120, 240, 480, 960, 1920, 3600, 3600), waits)
        assertEquals(200, login().status)
        repeat(4) { login("111111") }
        assertEquals("""{"wait":30}""", login("111111").body)
    }

    @Test fun codesFromTheAuthenticatorAppSignInOnce() {
        store.phoneSecret = Totp.newSecret()
        val code = Totp.code(store.phoneSecret!!, System.currentTimeMillis() / 30_000)
        assertEquals(200, login(code).status)
        assertEquals(403, login(code).status)
        assertEquals(200, login().status)
        store.phoneSecret = null
        assertFalse(store.phoneCodes)
    }

    @Test fun addsTimeForOneChildOnly() {
        val an = store.newKid().copy(name = "An").also { store.saveKid(it, "1111") }
        val bo = store.newKid().copy(name = "Bo").also { store.saveKid(it, "2222") }
        val t = token()
        assertEquals(200, send("/grant", mapOf("kid" to "${an.id}", "minutes" to "30"), t).status)
        assertEquals(30, store.usage(an.id).bonusMinutes)
        assertEquals(0, store.usage(bo.id).bonusMinutes)
        assertEquals(200, send("/grant", mapOf("kid" to "${bo.id}", "minutes" to "-1"), t).status)
        assertTrue(store.usage(bo.id).free)
        for (bad in listOf("0" to "15", "99" to "15", "${an.id}" to "1000", "${an.id}" to "-5", "x" to "y"))
            assertEquals("$bad", 400, send("/grant", mapOf("kid" to bad.first, "minutes" to bad.second), t).status)
        assertEquals(30, store.usage(an.id).bonusMinutes)
    }

    @Test fun addsTimeWithoutProfiles() {
        val t = token()
        assertEquals(200, send("/grant", mapOf("kid" to "0", "minutes" to "15"), t).status)
        assertEquals(15, store.usage(null).bonusMinutes)
    }

    @Test fun sessionsEnd() {
        val t = token()
        assertEquals(200, send("/state", token = t).status)
        now += 14 * 60_000
        assertEquals("looking does not extend it", 200, send("/state", token = t).status)
        now += 2 * 60_000
        assertEquals(401, send("/state", token = t).status)
        val second = token()
        store.setPin("135790")
        assertEquals("a new PIN signs phones out", 401, send("/state", token = second).status)
        val third = login("135790").body.substringAfter("\":\"").substringBefore('"')
        send("/logout", token = third)
        assertEquals(401, send("/state", token = third).status)
    }

    @Test fun unlocksOnlyTheScreenTheParentSaw() {
        var opened = 0
        var visible = true
        val pad = Remote.Waiting("Cài đặt TV", { visible }) { opened++ }
        val t = token()
        Remote.show(pad)
        assertTrue("Cài đặt TV" in send("/state", token = t).body)
        assertEquals(409, send("/unlock", mapOf("purpose" to "Gỡ ứng dụng"), t).status)
        assertEquals(401, send("/unlock", mapOf("purpose" to "Cài đặt TV")).status)
        assertEquals(0, opened)
        assertEquals(200, send("/unlock", mapOf("purpose" to "Cài đặt TV"), t).status)
        assertEquals(1, opened)
        visible = false
        assertEquals(409, send("/unlock", mapOf("purpose" to "Cài đặt TV"), t).status)
        Remote.leave(pad)
        assertNull(Remote.waiting)
    }

    @Test fun namesCannotBreakThePage() {
        store.saveKid(store.newKid().copy(name = "\"\\<b>An"), "1111")
        val body = send("/state", token = token()).body
        assertTrue(body, "\\u0022\\u005c\\u003cb>An" in body)
    }

    @Test fun readsAndRefusesRequests() {
        fun read(text: String) = PhoneRequest.read(text.toByteArray().inputStream())
        val ok = read("POST /grant?x=1 HTTP/1.1\r\nHost: 192.168.1.5:8765\r\nX-Token: abc\r\nContent-Length: 16\r\n\r\nkid=1&minutes=30")!!
        assertEquals(listOf("POST", "/grant", "192.168.1.5:8765", "abc"), listOf(ok.method, ok.path, ok.host, ok.token))
        assertEquals(mapOf("kid" to "1", "minutes" to "30"), ok.form)
        for (bad in listOf("", "GET / HTTP/1.1\r\n", "nonsense\r\n\r\n", "POST / HTTP/1.1\r\nContent-Length: 9999\r\n\r\n",
            "POST / HTTP/1.1\r\nContent-Length: x\r\n\r\n", "POST / HTTP/1.1\r\nContent-Length: -1\r\n\r\n", "POST / HTTP/1.1\r\nContent-Length: 5\r\n\r\na=1",
            "POST / HTTP/1.1\r\nContent-Length: 4\r\n\r\na=%z", "GET / HTTP/1.1\r\nA: " + "a".repeat(9000))) assertNull(bad.take(60), read(bad))
    }
}
