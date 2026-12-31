package com.tuytcoi.tv

import android.content.*
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.view.WindowManager.LayoutParams
import android.widget.*

class GuardWindows(private val c: Context, private val store: Store) {
    private val wm = c.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var timer: TextView? = null
    private var warning: TextView? = null
    private var retryAfter = 0L
    private var remindedDay: String? = null

    @Suppress("DEPRECATION")
    private fun params(): LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= 26) LayoutParams.TYPE_APPLICATION_OVERLAY else LayoutParams.TYPE_PHONE
        val flags = LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE
        return LayoutParams(-2, -2, type, flags, PixelFormat.TRANSLUCENT)
    }

    private fun chip(size: Int, opacity: Int = 95) = TextView(c).apply {
        textSize = size.toFloat()
        gravity = Gravity.CENTER
        setShadowLayer(3f, 0f, 1f, 0xcc000000.toInt())
        setTextColor(-1)
        setPadding(c.dp(size), c.dp(size/2), c.dp(size), c.dp(size/2))
        background = GradientDrawable().apply {
            cornerRadius = c.dp(24).toFloat()
            setColor(android.graphics.Color.argb(255 * opacity / 100, 10, 33, 50))
            setStroke(c.dp(1), MINT)
        }
    }

    fun countdown(text: String?, who: String = "") {
        remindedDay = null
        if (text == null) {
            remove(timer)
            timer = null
            return
        }
        if (timer == null) {
            val v = chip(store.fontSize, store.opacity)
            wm.addView(v, params().apply {
                gravity = when (store.corner) {
                    1 -> Gravity.BOTTOM or Gravity.END
                    2 -> Gravity.BOTTOM or Gravity.START
                    3 -> Gravity.TOP or Gravity.START
                    else -> Gravity.TOP or Gravity.END
                }
                x = c.dp(21)
                y = c.dp(16)
            })
            timer = v
        }
        val left = tr("Còn $text", "$text left")
        timer?.text = if (who.isEmpty()) left else "$who · $left"
    }

    private fun remove(view: View?) {
        if (view != null) runCatching { wm.removeViewImmediate(view) }
    }

    fun gentle(day: String) {
        if (remindedDay == day) return
        hide()
        warn(true)
        remindedDay = day
    }

    fun warn(expired: Boolean = false) {
        clearWarning()
        val title = if (expired) tr("Đã hết thời gian", "Time is up") else tr("Còn ${store.warningMinutes} phút", "${store.warningMinutes} minutes left")
        val message = store.nextReminder(ReminderPlace.POPUP)
        val v = chip(21).apply { text = listOf(title, message).joinToString("\n") }
        wm.addView(v, params().apply { gravity = Gravity.CENTER })
        warning = v
        if (BuildConfig.DEBUG) v.postDelayed({
            android.util.Log.i(TAG, "reminder visible=${v.isShown} expired=$expired")
        }, 300)
        handler.postDelayed({ if (warning == v) clearWarning() }, store.popupSeconds * 1000L)
    }
    private fun clearWarning() {
        if (warning != null && BuildConfig.DEBUG) android.util.Log.i(TAG, "Reminder hidden")
        remove(warning)
        warning = null
    }

    fun hide() {
        countdown(null)
        clearWarning()
    }

    fun lock() = cover(Intent(c, LockActivity::class.java), LockActivity.visible)
    fun lockSettings(uninstalling: Boolean) = cover(Intent(c, if (uninstalling) UninstallGateActivity::class.java else SettingsGateActivity::class.java)
        .putExtra(SettingsGateActivity.UNINSTALL, uninstalling), SettingsGateActivity.visible)
    fun lockApp(app: AppEntry) = cover(Intent(c, SettingsGateActivity::class.java)
        .putExtra(SettingsGateActivity.APP, app.pkg).putExtra(SettingsGateActivity.NAME, app.label), SettingsGateActivity.visible)

    private fun cover(screen: Intent, visible: Boolean) {
        hide()
        if (visible || SystemClock.elapsedRealtime() < retryAfter) return
        retryAfter = SystemClock.elapsedRealtime() + 900
        c.startActivity(screen.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}
