package com.tuytcoi.tv

import android.Manifest
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*

class MainActivity : Activity() {
    companion object {
        fun openSettings(c: android.content.Context) {
            val i = Intent(c, SettingsActivity::class.java)
            if (c !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { c.startActivity(i) }.onFailure {
                Toast.makeText(c, tr("Hãy mở Cài đặt trong ứng dụng.", "Please open Settings in the app."), Toast.LENGTH_SHORT).show()
            }
        }
    }
    private var pin: PinPad? = null
    private val access by lazy { Access(this) }
    private val store by lazy { Store(this) }
    private var reviewingPermissions = false
    private var askingIcon = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Opened again from Home, so a permission review left by a parent must not linger.
        reviewingPermissions = false
    }

    override fun onResume() {
        super.onResume()
        if (!LockActivity.visible) PauseAudio.restore(this)
        pin = null
        askingIcon = false
        if (intent.getBooleanExtra("permissions", false)) {
            intent.removeExtra("permissions")
            reviewingPermissions = true
        }
        if (!reviewingPermissions && access.ready && access.finished) dashboard() else setup()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (pin?.onKey(event) == true) return true
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("TV remote")
    override fun onBackPressed() {
        if ((pin != null || askingIcon) && !access.finished) {
            pin = null
            askingIcon = false
            setup()
        } else if (pin != null || (reviewingPermissions && access.ready)) {
            pin = null
            dashboard()
        } else finish()
    }

    private fun setup(languageChanged: Boolean = false) {
        val page = Page(this, tr("Thiết lập ban đầu", "First-time setup"))
        val hint = page.column().run {
            label(tr("BẮT ĐẦU", "GET STARTED"), 15, MINT, bold = true)
            title(tr("Cấp quyền cho TV", "Allow permissions"))
            label(tr("Hai quyền đầu giúp nhận biết ứng dụng đang mở và hiện màn hình nghỉ khi hết giờ.", "The first two permissions let the app see what is open and show the break screen when time is up."), top = 12)
            label(if (access.adminAvailable) tr("Quản trị viên giúp hạn chế việc gỡ ứng dụng.", "Device admin makes the app harder to uninstall.") else
                tr("TV này không hỗ trợ quản trị viên thiết bị. Bước sau có tùy chọn ẩn biểu tượng để con không gỡ được.", "This TV does not support Device admin. A later step can hide the icon so a child cannot uninstall the app."), 15, GOLD, 20)
        }
        fun open(vararg intents: Intent) {
            for (intent in intents) {
                if (runCatching { startActivity(intent) }.isSuccess) return
            }
            hint.text = tr("TV ẩn mục này. Hãy mở Cài đặt TV › Ứng dụng › Quyền truy cập đặc biệt hoặc cấp quyền bằng ADB.", "The TV hides this page. Open TV Settings › Apps › Special app access, or grant it with ADB.")
        }
        val data = Uri.parse("package:$packageName")
        val need = when {
            !access.overlay -> 0
            !access.usage -> 1
            !access.notifyOk -> 2
            access.adminAvailable && !access.active -> 3
            else -> 4
        }
        page.column(1.12f).apply {
            // Later changes go through Settings, which asks for the PIN.
            if (!access.finished) button("Ngôn ngữ / Language:  ${Lang.name}", languageChanged) {
                Lang.toggle(this@MainActivity)
                setup(true)
            }
            fun row(i: Int, name: String, ok: Boolean, action: () -> Unit) {
                button(name + if (ok) "    ✓" else "    ›", i == need && !languageChanged) {
                    if (!ok) action() else setup()
                }
            }
            row(0, tr("Hiện trên ứng dụng khác", "Display over other apps"), access.overlay) {
                open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, data), Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }
            row(1, tr("Truy cập dữ liệu sử dụng", "Usage access"), access.usage) {
                open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, data), Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            if (Build.VERSION.SDK_INT >= 33) row(2, tr("Cho phép thông báo", "Allow notifications"), access.notifyOk) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
            if (access.adminAvailable) row(3, tr("Quản trị viên thiết bị", "Device admin"), access.active) {
                open(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, access.admin)
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        tr("Cho phép khóa màn hình khi hết đếm ngược và hạn chế việc gỡ ứng dụng.", "Lets the app lock the screen after the countdown and makes it harder to uninstall.")))
            }
            button(if (access.ready) tr("Hoàn tất", "Finish") else tr("Kiểm tra lại quyền", "Check again"), need == 4 && !languageChanged) {
                if (!access.ready) setup()
                else if (access.finished) complete()
                else if (store.hasPin) askIcon()
                else {
                    val pad = PinPad(this@MainActivity, store, tr("Chọn ${ParentPin.LENGTH} số chỉ bố mẹ biết rồi nhấn OK. Mã này cũng dùng để mở Cài đặt TV và gỡ ứng dụng.", "Pick ${ParentPin.LENGTH} digits only parents know, then press OK. TV settings and uninstalling apps will need it too."), true) { askIcon() }
                    pin = pad
                    this@MainActivity.setContentView(pad.page.root)
                }
            }
        }
        setContentView(page.root)
    }

    private fun askIcon() {
        pin = null
        askingIcon = true
        val page = Page(this, tr("Thiết lập ban đầu", "First-time setup"))
        page.column().apply {
            title(tr("Ẩn biểu tượng ở Home?", "Hide the Home icon?"))
            label(tr("Trên TV này, con có thể nhấn giữ biểu tượng để gỡ ứng dụng. Ẩn đi thì con không còn chỗ để gỡ.",
                "On Home, a child can hold the icon and uninstall the app. Hiding it takes that away."), top = 12)
            label(tr("Muốn mở lại Tuýt Còi: vào Cài đặt TV, nhập mã, rồi chọn Vào Cài đặt Tuýt Còi.",
                "To open the app again: open TV Settings, enter the PIN, then choose Open Tuýt Còi Settings."), 15, GOLD, 20)
        }
        page.column().apply {
            for (hide in listOf(true, false)) button(if (hide) tr("Ẩn (nên chọn)", "Hide (recommended)")
                else tr("Vẫn hiện", "Keep it visible"), hide) {
                store.hideIcon = hide
                complete()
            }
        }
        setContentView(page.root)
    }

    private fun complete() {
        access.finished = true
        askingIcon = false
        dashboard()
    }

    private fun dashboard() {
        reviewingPermissions = false
        val started = GuardService.start(this)
        val settings = {
            val pad = PinPad(this, store, purpose = tr("Cài đặt Tuýt Còi", "Tuýt Còi Settings")) { openSettings(this) }
            pin = pad
            setContentView(pad.page.root)
        }
        val home = { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)) }
        val page = if (store.kids.isEmpty()) Dashboard(this, store, started, settings, home).page
            else KidsDashboard(this, store, started, settings, home).page
        setContentView(page.root)
    }
}
