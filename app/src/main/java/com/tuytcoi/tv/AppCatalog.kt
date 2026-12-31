package com.tuytcoi.tv

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.Settings

@Suppress("DEPRECATION")
class AppCatalog(context: Context) {
    private val pm = context.applicationContext.packageManager
    private fun main(category: String) = Intent(Intent.ACTION_MAIN).addCategory(category)

    private fun excluded(): Set<String> {
        val home = main(Intent.CATEGORY_HOME)
        val result = mutableSetOf<String>()
        for (intent in listOf(home, Intent(Settings.ACTION_SETTINGS))) {
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.let { result += it.packageName }
            pm.queryIntentActivities(intent, 0).forEach { result += it.activityInfo.packageName }
        }
        return result
    }

    // Every app that can show TV settings or the permission pages this guard depends on.
    fun settingsPackages(): Set<String> {
        val found = listOf(Settings.ACTION_SETTINGS, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
            Settings.ACTION_USAGE_ACCESS_SETTINGS, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Settings.ACTION_DATE_SETTINGS)
            .flatMap { pm.queryIntentActivities(Intent(it), 0) }.map { it.activityInfo.packageName }.toSet()
        val home = pm.resolveActivity(main(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
        return AppRules.settings(found, home?.activityInfo?.packageName)
    }

    fun homePackages() = pm.queryIntentActivities(main(Intent.CATEGORY_HOME), 0)
        .map { it.activityInfo.packageName }.toSet() - settingsPackages()

    private fun entry(info: ApplicationInfo): AppEntry {
        val name = runCatching { info.loadLabel(pm).toString().trim() }.getOrNull()
        val system = info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        return AppEntry(info.packageName, name?.takeIf { it.isNotEmpty() } ?: info.packageName, system)
    }

    private fun launchable() = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
        .flatMap { pm.queryIntentActivities(main(it), 0) }
        .map { it.activityInfo.applicationInfo }
        .distinctBy { it.packageName }

    fun packages() = launchable().map { it.packageName }.toSet()

    // The app in front, or null when it must never be covered: Home, settings, permission prompts and other system screens.
    fun find(pkg: String): AppEntry? = runCatching {
        val opens = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
        if (opens == null || !AppRules.allowed(pkg, excluded())) null else entry(pm.getApplicationInfo(pkg, 0))
    }.getOrNull()

    fun load(): List<AppEntry> {
        val blocked = excluded()
        return AppRules.sorted(launchable().filter { it.enabled && AppRules.allowed(it.packageName, blocked) }.map(::entry))
    }
}
