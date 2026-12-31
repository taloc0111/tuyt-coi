package com.tuytcoi.tv

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent

// Covers TV settings, the uninstall prompt and blocked apps until a parent enters the PIN.
open class SettingsGateActivity : Activity() {
    companion object {
        const val UNINSTALL = "uninstall"
        const val APP = "app"
        const val NAME = "name"
        var visible = false
            private set
    }

    private val store by lazy { Store(this) }
    private val access by lazy { Access(this) }
    private val audio by lazy { PauseAudio(this) }
    private var pad: PinPad? = null
    private val app get() = intent.getStringExtra(APP)
    private val name get() = intent.getStringExtra(NAME).orEmpty()
    private val uninstalling get() = intent.getBooleanExtra(UNINSTALL, false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private fun needed(): Boolean {
        val blocked = app ?: return store.lockSettings && !SettingsPass.active(SystemClock.elapsedRealtime())
        return !AppPass.active(blocked)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // The service opens a new gate if settings are still in front.
        if (state != null) finish()
    }

    override fun onResume() {
        super.onResume()
        if (isFinishing) return
        if (!access.ready || !needed()) {
            finish()
            return
        }
        visible = true
        // A blocked app may have started playing before it was covered.
        if (app != null) audio.pause()
        val pin = PinPad(this, store, if (app != null) tr("Ứng dụng này cần bố mẹ mở giúp. Nhập mã để tiếp tục.", "Ask a parent to open this app. Enter the PIN to continue.")
            else tr("Phần này chỉ dành cho bố mẹ. Nhập mã để tiếp tục.", "This part is for parents. Enter the PIN to continue."),
            purpose = if (app != null) name else if (uninstalling) tr("Gỡ ứng dụng", "Uninstall an app") else tr("Cài đặt TV", "TV Settings")) {
            pad = null
            choose()
        }
        pad = pin
        setContentView(pin.page.root)
    }

    private fun home() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    // This is also the way back into the app while its Home icon is hidden.
    private fun choose() {
        val page = Page(this, tr("Dành cho bố mẹ", "For parents"))
        page.column().apply {
            title(tr("Mã đúng", "PIN accepted"))
            label(tr("Bố mẹ muốn mở phần nào?", "What would you like to open?"), top = 12)
        }
        page.column().apply {
            val next = if (app != null) tr("Mở $name", "Open $name")
                else if (uninstalling) tr("Tiếp tục gỡ ứng dụng", "Continue uninstalling")
                else tr("Vào Cài đặt TV", "Open TV Settings")
            button(next, true) {
                app?.let(AppPass::grant) ?: SettingsPass.grant(SystemClock.elapsedRealtime())
                finish()
            }
            button(tr("Vào Cài đặt Tuýt Còi", "Open Tuýt Còi Settings")) {
                // Leave TV settings behind so Back returns to the app and then Home.
                startActivities(arrayOf(home(), Intent(this@SettingsGateActivity, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), Intent(this@SettingsGateActivity, SettingsActivity::class.java)))
                finish()
            }
        }
        setContentView(page.root)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (pad?.onKey(event) == true) return true
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("TV remote")
    override fun onBackPressed() {
        runCatching {
            startActivity(home())
        }.onFailure { Log.w(TAG, "Không mở được màn hình chính", it) }
        finish()
    }

    override fun onPause() {
        visible = false
        if (app != null) audio.release()
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // When the screen goes off, the prompt stays alive underneath. It must not be there when the TV wakes up.
        if (uninstalling && !isFinishing && !getSystemService(PowerManager::class.java).isInteractive) {
            runCatching { startActivity(home()) }
        }
        finish()
    }
}

// Android closes its uninstall prompt once it is fully covered. The theme of this one counts as see-through,
// so the prompt is still there after the PIN.
class UninstallGateActivity : SettingsGateActivity()
