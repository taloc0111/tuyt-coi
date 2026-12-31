package com.tuytcoi.tv

import android.app.*
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import android.content.*
import android.content.pm.ServiceInfo
import android.os.*
import android.util.Log
import java.util.Calendar
import kotlin.math.abs

const val TAG = "TuytCoi"

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            PauseAudio.restore(context)
            HomeIcon.update(context, GuardService.start(context))
        }
    }
}

class GuardService : Service() {
    companion object {
        fun start(ctx: Context): Boolean {
            val access = Access(ctx)
            if (!access.ready || !access.finished) return false
            return try {
                val i = Intent(ctx, GuardService::class.java)
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
                true
            } catch (e: RuntimeException) {
                Log.w(TAG, "Không thể chạy nền, mở lại ứng dụng để tiếp tục", e)
                false
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val access by lazy { Access(this) }
    private val store by lazy { Store(this) }
    private val windows by lazy { GuardWindows(this, store) }
    private val remote by lazy { RemoteServer(this, store) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val events by lazy { getSystemService(UsageStatsManager::class.java) }
    private var lastQuery = 0L
    private var lastTick = 0L
    private var foreground: String? = null
    private var counting = false
    private var blocked = false
    private val catalog by lazy { AppCatalog(this) }
    private var screen: String? = null
    private val settingsPackages by lazy { catalog.settingsPackages() }
    private val homePackages by lazy { catalog.homePackages() }
    private var checkedPackage: String? = null
    private var app: AppEntry? = null

    override fun onBind(intent: Intent?) = null
    override fun onCreate() {
        super.onCreate()
        if (!LockActivity.visible) PauseAudio.restore(this)
        if (showNotification()) {
            if (store.knownApps == null) store.knownApps = catalog.packages()
            HomeIcon.update(this, true)
            handler.post(ticker)
        }
    }

    // Repeated on every start so the text follows the chosen language.
    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        showNotification()
        return START_STICKY
    }

    private fun showNotification(): Boolean = try {
        val channel = "watch"
        val manager = getSystemService(NotificationManager::class.java)
        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channel, tr("Hạn mức xem", "Watch limit"), NotificationManager.IMPORTANCE_LOW))
            Notification.Builder(this, channel)
        } else Notification.Builder(this)
        val pending = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val note = builder.setContentTitle(getString(R.string.app_name))
            .setSmallIcon(R.drawable.notification).setContentText(tr("Đang theo dõi thời gian của ứng dụng đã chọn", "Tracking time in the selected apps"))
            .setShowWhen(false).setOngoing(true).setContentIntent(pending).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, note)
        true
    } catch (e: RuntimeException) {
        Log.e(TAG, "Không được phép chạy dịch vụ", e)
        stopSelf()
        false
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!access.ready || !access.finished) {
                stopSelf()
                return
            }
            try {
                remote.sync()
                poll()
            } catch (e: RuntimeException) {
                Log.w(TAG, "Không đọc được trạng thái TV", e)
                counting = false
                windows.hide()
            }
            // The uninstall prompt opens from Home with OK preselected, so cover it quickly.
            handler.postDelayed(this, if (power.isInteractive && foreground in homePackages) 250 else 1000)
        }
    }

    @Suppress("DEPRECATION")
    private fun poll() {
        val now = Calendar.getInstance()
        val wall = now.timeInMillis
        val elapsed = SystemClock.elapsedRealtime()
        val step = elapsed - lastTick
        lastTick = elapsed
        // A long gap means the TV slept without a poll while the screen was dark.
        if (!power.isInteractive || step > 10_000) Viewer.clear()
        if (!power.isInteractive) {
            SettingsPass.clear()
            AppPass.clear()
            counting = false
            windows.hide()
            return
        }
        // Replay a short overlap so events delivered slightly late still take effect.
        val restart = lastQuery == 0L || abs(wall - lastQuery - step) > 5000
        val start = if (restart) wall - 86_400_000 else lastQuery - 5000
        if (restart) {
            foreground = null
            screen = null
        }
        val stream = events.queryEvents(start, wall + 1)
        if (stream == null) {
            counting = false
            windows.hide()
            return
        }
        val event = Event()
        while (stream.hasNextEvent()) {
            stream.getNextEvent(event)
            when (event.eventType) {
                Event.MOVE_TO_FOREGROUND -> {
                    foreground = event.packageName
                    screen = event.className
                }
                Event.MOVE_TO_BACKGROUND -> if (foreground == event.packageName) {
                    foreground = null
                    screen = null
                }
            }
        }
        lastQuery = wall
        if (foreground in homePackages) {
            SettingsPass.clear()
            AppPass.clear()
            Viewer.clear()
        }
        val restricted = foreground in settingsPackages || AppRules.uninstalling(screen)
        if (restricted && store.lockSettings && !SettingsPass.renew(elapsed)) {
            if (BuildConfig.DEBUG) Log.i(TAG, "Parents only: $foreground/$screen")
            counting = false
            windows.lockSettings(AppRules.uninstalling(screen))
            return
        }
        if (foreground != checkedPackage) {
            app = foreground?.let(catalog::find)
            checkedPackage = foreground
        }
        val front = app
        val level = if (front == null) AppLevel.FREE else store.level(front)
        if (front != null && level == AppLevel.BLOCKED && !AppPass.active(front.pkg)) {
            if (BuildConfig.DEBUG) Log.i(TAG, "Blocked: ${front.pkg}")
            counting = false
            windows.lockApp(front)
            return
        }
        val managed = level == AppLevel.LIMITED
        if (managed != counting && BuildConfig.DEBUG) {
            Log.i(TAG, "managed=$managed usedMs=${store.today().usedMs}")
        }
        if (!managed) {
            counting = false
            windows.hide()
            return
        }
        var day = store.today(now)
        var reason = store.reason(now, day)
        val unrestricted = day.free || store.expiry == Store.SOFT_ONLY
        if (counting && !blocked && reason == null && !restart && step in 1..3000) {
            val before = day.remainingMs
            store.addUsage(if (unrestricted) step else minOf(step, before), now)
            day = store.today(now)
            reason = store.reason(now, day)
            if (!day.free && GuardLogic.warning(before, day.remainingMs, store.warningMinutes)) windows.warn()
        }
        counting = true
        blocked = reason != null
        if (BuildConfig.DEBUG && day.usedMs / 1000 % 10 == 0L && day.remainingMs > 0) {
            Log.i(TAG, "usedMs=${day.usedMs} remainingMs=${day.remainingMs}")
        }
        if (reason != null) windows.lock()
        else if (day.expired) windows.gentle(day.date + store.watching)
        else {
            val visible = store.showClock && !day.free && GuardLogic.clockVisible(day.remainingMs, store.lastTenOnly)
            windows.countdown(if (visible) duration(day.remainingMs) else null, store.watching)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        windows.hide()
        remote.stop()
        HomeIcon.update(this, false)
        super.onDestroy()
    }
}
