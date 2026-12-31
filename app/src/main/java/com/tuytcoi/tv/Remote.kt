package com.tuytcoi.tv

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.io.IOException
import java.io.InputStream
import java.net.*
import java.security.SecureRandom
import java.util.concurrent.*

// A small web page for the parents' phones on the same Wi-Fi: enter the PIN there and add time from the sofa.
// It stays off until a parent turns it on, and nothing is ever sent to the Internet.
object Remote {
    class Waiting(val purpose: String, val visible: () -> Boolean, val unlock: () -> Unit)

    // The PIN screen now on the TV, if any. Used on the main thread only.
    private var pad: Waiting? = null
    val waiting get() = pad?.takeIf { it.visible() }
    fun show(w: Waiting) { pad = w }
    fun leave(w: Waiting) { if (pad === w) pad = null }

    // Where a phone can open the page, or null while it is off or the TV has no home network.
    @Volatile var address: String? = null
}

class PhoneRequest(val method: String, val path: String, val host: String, val token: String?, val form: Map<String, String>) {
    companion object {
        private const val MAX_HEAD = 8192
        private const val MAX_BODY = 1024

        fun read(input: InputStream): PhoneRequest? {
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) {
                val c = input.read()
                if (c < 0 || head.length >= MAX_HEAD) return null
                head.append(c.toChar())
            }
            val lines = head.trimEnd().split("\r\n")
            val first = lines[0].split(' ')
            if (first.size != 3) return null
            val headers = lines.drop(1).associate { it.substringBefore(':').trim().lowercase() to it.substringAfter(':', "").trim() }
            val length = headers["content-length"]?.let { it.toIntOrNull() ?: return null } ?: 0
            if (length !in 0..MAX_BODY) return null
            val body = ByteArray(length)
            var at = 0
            while (at < length) {
                val n = input.read(body, at, length - at)
                if (n < 0) return null
                at += n
            }
            val form = try {
                String(body).split('&').filter { '=' in it }
                    .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
            } catch (_: IllegalArgumentException) { return null }
            return PhoneRequest(first[0], first[1].substringBefore('?'), headers["host"].orEmpty(), headers["x-token"], form)
        }
    }
}

class PhoneReply(val status: Int, val body: String, val type: String = "application/json; charset=utf-8", val file: ByteArray? = null)

// Decides what a phone may do. Free of sockets so it can be tested on its own.
class PhoneApi(private val store: Store, private val icon: () -> ByteArray = { ByteArray(0) }, private val page: () -> String) {
    private companion object {
        const val SESSION = 15 * 60_000L
        const val TRIES = 5
        val AMOUNTS = listOf(15, 30, 60, -1)
    }
    private val sessions = mutableMapOf<String, Long>()
    private var stamp = store.parentStamp
    private var failures = 0
    private var rounds = 0
    private var until = 0L

    fun handle(r: PhoneRequest, now: Long): PhoneReply {
        // Only the plain address of this TV. A name here means another website is trying to reach in.
        if (!Regex("([0-9.]+|localhost)(:[0-9]+)?").matches(r.host)) return PhoneReply(403, "{}")
        if (r.method == "GET") return when (r.path) {
            "/" -> PhoneReply(200, page(), "text/html; charset=utf-8")
            "/icon.png" -> PhoneReply(200, "", "image/png", icon())
            else -> PhoneReply(404, "{}")
        }
        // Other sites cannot add this header, so they cannot use up the parents' attempts.
        if (r.method != "POST" || r.token == null) return PhoneReply(400, "{}")
        // A new PIN signs every phone out.
        if (stamp != store.parentStamp) {
            stamp = store.parentStamp
            sessions.clear()
        }
        if (r.path == "/login") return login(r.form["pin"].orEmpty(), now)
        if (!signedIn(r.token, now)) return PhoneReply(401, "{}")
        return when (r.path) {
            "/state" -> PhoneReply(200, state())
            "/grant" -> grant(r)
            "/unlock" -> unlock(r.form["purpose"])
            "/logout" -> { sessions.remove(r.token); PhoneReply(200, "{}") }
            else -> PhoneReply(404, "{}")
        }.also { if (it.status == 200 && r.path != "/state" && r.path != "/logout") sessions[r.token] = now + SESSION }
    }

    // Guessing is far quicker from a computer than with a TV remote, so each round locks for twice as long.
    private fun login(pin: String, now: Long): PhoneReply {
        if (now < until) return PhoneReply(429, """{"wait":${(until - now + 999) / 1000}}""")
        if (!store.parentCode(pin)) {
            failures++
            if (failures < TRIES) return PhoneReply(403, """{"left":${TRIES - failures}}""")
            failures = 0
            until = now + (30_000L shl rounds.coerceAtMost(7)).coerceAtMost(3_600_000L)
            rounds++
            return PhoneReply(429, """{"wait":${(until - now + 999) / 1000}}""")
        }
        failures = 0
        rounds = 0
        val random = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val token = random.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        sessions.entries.removeAll { it.value <= now }
        sessions[token] = now + SESSION
        return PhoneReply(200, """{"token":"$token"}""")
    }

    private fun signedIn(token: String, now: Long) = (sessions[token] ?: 0) > now

    private fun state(): String {
        val kids = store.kids
        val rows = if (kids.isEmpty()) listOf(row(0, tr("Hôm nay", "Today"), store.usage(null).left(), false))
            else store.budgets.map { row(it.id, it.name, store.describe(it), if (it.id == Kid.TOGETHER) Viewer.ids.size > 1 else it.id in Viewer.ids) }
        val waiting = Remote.waiting?.let { quote(it.purpose) } ?: "null"
        return """{"waiting":$waiting,"parent":${Viewer.parent && kids.isNotEmpty()},"kids":[${rows.joinToString(",")}]}"""
    }

    private fun row(id: Int, name: String, left: String, now: Boolean) =
        """{"id":$id,"name":${quote(name)},"left":${quote(left)},"now":$now}"""

    private fun grant(r: PhoneRequest): PhoneReply {
        val id = r.form["kid"]?.toIntOrNull()
        val minutes = r.form["minutes"]?.toIntOrNull()
        val known = store.budgets.map { it.id }.ifEmpty { listOf(0) }
        if (id !in known || minutes !in AMOUNTS) return PhoneReply(400, "{}")
        store.grant(minutes!!, listOf(id.takeIf { it != 0 }))
        return PhoneReply(200, state())
    }

    private fun unlock(purpose: String?): PhoneReply {
        // The TV may have moved on to another screen since the phone last looked.
        val waiting = Remote.waiting?.takeIf { it.purpose == purpose } ?: return PhoneReply(409, state())
        waiting.unlock()
        return PhoneReply(200, state())
    }

    private fun quote(s: String) = s.fold(StringBuilder("\"")) { out, c ->
        if (c == '"' || c == '\\' || c < ' ' || c == '<') out.append("\\u" + c.code.toString(16).padStart(4, '0')) else out.append(c)
    }.append('"').toString()
}

class RemoteServer(private val context: Context, private val store: Store) {
    private val main = Handler(Looper.getMainLooper())
    private var socket: ServerSocket? = null
    private var checked = 0L

    // Called often by the guard. Follows the parents' switch and any change of Wi-Fi address.
    fun sync() {
        if (!store.remote) return stop()
        val now = SystemClock.elapsedRealtime()
        if (now - checked < 3000 && Remote.address != null) return
        checked = now
        val server = socket ?: open()?.also { socket = it; listen(it) }
        val host = lanHost()
        Remote.address = if (server != null && host != null) "http://$host:${server.localPort}" else null
    }

    fun stop() {
        Remote.address = null
        socket?.let { runCatching { it.close() } }
        socket = null
    }

    private fun open(): ServerSocket? {
        for (port in 8765..8767) try {
            return ServerSocket(port, 8)
        } catch (e: IOException) {
            Log.w(TAG, "Cổng $port đang bận", e)
        }
        return null
    }

    private fun lanHost(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isPointToPoint }
            .sortedBy { if (it.name.startsWith("wlan") || it.name.startsWith("eth")) 0 else 1 }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
    }.getOrNull()

    private fun listen(server: ServerSocket) {
        val api = PhoneApi(store, { context.resources.openRawResource(R.raw.phone_icon).use { it.readBytes() } }) {
            context.resources.openRawResource(R.raw.remote).use { String(it.readBytes()) }
                .replace("lang=\"vi\"", if (Lang.english) "lang=\"en\"" else "lang=\"vi\"")
        }
        val pool = ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS, ArrayBlockingQueue(8)).apply { allowCoreThreadTimeOut(true) }
        Thread({
            while (!server.isClosed) {
                val client = try { server.accept() } catch (_: IOException) { break }
                try {
                    pool.execute { client.use { serve(it, api) } }
                } catch (_: RejectedExecutionException) {
                    runCatching { client.close() }
                }
            }
            pool.shutdown()
        }, "remote").apply { isDaemon = true }.start()
    }

    private fun serve(client: Socket, api: PhoneApi) {
        try {
            // Never answer the Internet, even if the router lets it in.
            if (!client.inetAddress.isSiteLocalAddress && !client.inetAddress.isLoopbackAddress) return
            client.soTimeout = 5000
            val request = PhoneRequest.read(client.getInputStream().buffered())
            val reply = if (request == null) PhoneReply(400, "{}") else onMain { api.handle(request, SystemClock.elapsedRealtime()) }
            val body = reply.file ?: reply.body.toByteArray()
            client.getOutputStream().apply {
                write(("HTTP/1.1 ${reply.status} OK\r\nContent-Type: ${reply.type}\r\nContent-Length: ${body.size}\r\n" +
                    "Cache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nReferrer-Policy: no-referrer\r\n" +
                    "Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; img-src 'self'; " +
                    "base-uri 'none'; form-action 'none'; frame-ancestors 'none'\r\nConnection: close\r\n\r\n").toByteArray())
                write(body)
                flush()
            }
        } catch (e: IOException) {
            if (BuildConfig.DEBUG) Log.i(TAG, "Phone went away: $e")
        }
    }

    // The guard and the screens live on the main thread, so requests take their turn there.
    private fun onMain(work: () -> PhoneReply): PhoneReply {
        val task = FutureTask(work)
        main.post(task)
        return try {
            task.get(8, TimeUnit.SECONDS)
        } catch (_: TimeoutException) {
            task.cancel(false)
            PhoneReply(503, "{}")
        } catch (e: ExecutionException) {
            Log.w(TAG, "Không xử lý được yêu cầu từ điện thoại", e)
            PhoneReply(500, "{}")
        }
    }
}
