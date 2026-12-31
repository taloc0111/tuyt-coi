package com.tuytcoi.tv

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

// Without an icon on Home there is nothing to hold and uninstall. Parents get back in through
// the PIN screen over TV settings, so the icon may only be hidden while that screen works.
object HomeIcon {
    fun hidden(guarding: Boolean, wanted: Boolean, locked: Boolean) = guarding && wanted && locked

    fun update(c: Context, guarding: Boolean) {
        val store = Store(c)
        val state = if (hidden(guarding, store.hideIcon, store.lockSettings)) PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        val icon = ComponentName(c, "com.tuytcoi.tv.Launcher")
        val pm = c.packageManager
        if (pm.getComponentEnabledSetting(icon) != state)
            pm.setComponentEnabledSetting(icon, state, PackageManager.DONT_KILL_APP)
    }
}
