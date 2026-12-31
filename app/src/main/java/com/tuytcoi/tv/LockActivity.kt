package com.tuytcoi.tv

import android.app.Activity
import android.content.*
import android.os.*
import android.util.Log
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
import android.widget.Toast
import java.util.Calendar

class LockActivity : Activity() {
    companion object {
        var visible = false
            private set
    }

    private val store by lazy { Store(this) }
    private val access by lazy { Access(this) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val audio by lazy { PauseAudio(this) }
    private val handler = Handler(Looper.getMainLooper())
    private var panel: LockPanel? = null
    private var date = ""
    private var running = false
    var timer: LockTimer? = null
        private set

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) close()
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenOff, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(screenOff, filter)
        // Restoring an old task must not start a sleep countdown on wake.
        if (state != null) finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // singleTop delivers this between pause and resume.
        stopLock()
    }

    override fun onResume() {
        super.onResume()
        if (isFinishing) return
        val now = Calendar.getInstance()
        val day = store.today(now)
        val reason = store.reason(now, day)
        if (reason == null || !power.isInteractive || !access.ready) {
            finish()
            return
        }
        visible = true
        running = true
        date = day.date
        audio.pause()
        showPanel(reason)
        startTimer(reason)
        if (BuildConfig.DEBUG) Log.i(TAG, "LockActivity ${reason.reason} timer=${timer?.action} " +
            "seconds=${store.sleepSeconds} admin=${access.active} supported=${access.adminAvailable}")
        tick.run()
    }

    private fun startTimer(reason: LockState) {
        val now = SystemClock.elapsedRealtime()
        timer = if (reason.reason == LockReason.CHOOSE_VIEWER) LockTimer.choosing(now)
            else LockTimer.start(now, store.sleepSeconds, store.expiry == Store.AUTO_HOME)
        if (timer != null) window.addFlags(FLAG_KEEP_SCREEN_ON)
    }

    fun recheck() {
        handler.removeCallbacks(tick)
        tick.run()
    }

    private fun showPanel(reason: LockState) {
        panel = LockPanel(this, store, reason).also { setContentView(it) }
    }

    // The service now sees our own package. Recheck the rule here while it is covered.
    private val tick = object : Runnable {
        override fun run() {
            if (!running || isFinishing) return
            if (!power.isInteractive || !access.ready) return close()
            val now = Calendar.getInstance()
            val day = store.today(now)
            if (day.date != date) return close()
            val reason = store.reason(now, day) ?: return close()
            val shown = panel?.reason
            if (reason != shown) {
                if (reason.reason == LockReason.CHOOSE_VIEWER || shown?.reason == LockReason.CHOOSE_VIEWER) startTimer(reason)
                showPanel(reason)
            }
            panel?.refresh()
            val elapsed = SystemClock.elapsedRealtime()
            val current = timer
            panel?.showCountdown(current, elapsed)
            if (current != null && current.secondsLeft(elapsed) == 0) {
                cancelTimer()
                if (!hasWindowFocus() || !power.isInteractive) return close()
                if (current.action == LockAction.HOME) goHome() else sleepOrHome()
                return
            }
            val next = current?.nextTickMs(elapsed) ?: 1000L
            handler.postDelayed(this, next)
        }
    }

    private fun cancelTimer() {
        timer = null
        window.clearFlags(FLAG_KEEP_SCREEN_ON)
    }

    fun enterPin() {
        if (timer?.action == LockAction.HOME) cancelTimer()
    }

    fun authenticated() {
        cancelTimer()
        audio.release()
        if (BuildConfig.DEBUG) Log.i(TAG, "Unlock accepted, timer cancelled")
    }

    private fun sleepOrHome() {
        audio.release()
        val active = access.active
        Log.i(TAG, "Countdown finished, admin=$active supported=${access.adminAvailable}")
        if (active) {
            try {
                access.policy.lockNow()
                Log.i(TAG, "lockNow requested")
                finish()
                return
            } catch (e: SecurityException) {
                Log.w(TAG, "Thiếu quyền khóa màn hình", e)
            } catch (e: RuntimeException) {
                Log.w(TAG, "TV không thể khóa màn hình", e)
            }
        }
        val hint = when {
            active -> tr("Không thể khóa màn hình. Hãy kiểm tra quyền Quản trị viên thiết bị.", "Could not lock the screen. Check the Device admin permission.")
            access.adminAvailable -> tr("Hãy bật Quản trị viên thiết bị để dùng chức năng tự tắt TV.", "Turn on Device admin to let the TV switch off by itself.")
            else -> tr("TV không hỗ trợ Quản trị viên thiết bị. Đã về màn hình chính.", "This TV does not support Device admin. Returned to Home.")
        }
        goHome()
        Toast.makeText(applicationContext, hint, Toast.LENGTH_SHORT).show()
    }

    fun goHome() {
        stopLock()
        runCatching {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Log.w(TAG, "Không mở được màn hình chính", it) }
        finish()
    }

    private fun stopLock() {
        if (!running) return
        running = false
        visible = false
        handler.removeCallbacks(tick)
        cancelTimer()
        audio.release()
        if (BuildConfig.DEBUG) Log.i(TAG, "LockActivity stopped, timer cancelled")
    }

    private fun close() {
        stopLock()
        finish()
    }

    @Deprecated("TV remote")
    override fun onBackPressed() { panel?.back() }

    override fun onPause() {
        stopLock()
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        finish()
    }

    override fun onDestroy() {
        stopLock()
        unregisterReceiver(screenOff)
        super.onDestroy()
    }
}
