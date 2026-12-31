package com.tuytcoi.tv

import android.Manifest
import android.app.*
import android.app.admin.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings

class GuardAdmin : DeviceAdminReceiver()

class Access(private val c: Context) {
    val admin = ComponentName(c, GuardAdmin::class.java)
    val policy get() = c.getSystemService(DevicePolicyManager::class.java)
    val adminAvailable get() = c.packageManager.hasSystemFeature(PackageManager.FEATURE_DEVICE_ADMIN)
    val active get() = runCatching { policy?.isAdminActive(admin) == true }.getOrDefault(false)
    val overlay get() = runCatching { Settings.canDrawOverlays(c) }.getOrDefault(false)
    val usage get() = runCatching {
        val ops = c.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)
    val notifyOk get() = Build.VERSION.SDK_INT < 33 ||
        c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val ready get() = overlay && usage
    private val prefs = c.getSharedPreferences("setup", Context.MODE_PRIVATE)
    var finished: Boolean
        get() = prefs.getBoolean("done", false)
        set(v) { prefs.edit().putBoolean("done", v).apply() }
}
