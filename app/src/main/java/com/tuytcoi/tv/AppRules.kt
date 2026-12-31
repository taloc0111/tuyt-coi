package com.tuytcoi.tv

import java.text.Collator
import java.util.Locale

data class AppEntry(val pkg: String, val label: String, val system: Boolean = false)

// Stored by position, so new levels go at the end.
enum class AppLevel { FREE, LIMITED, BLOCKED }

object AppRules {
    val defaults = setOf("com.google.android.youtube.tv", "com.google.android.youtube.tvkids",
        "com.google.android.youtube.tvmusic")
    const val APP_STORE = "com.android.vending"
    val protected = setOf("com.tuytcoi.tv", "com.android.settings", "com.android.tv.settings", "android",
        "com.android.systemui", "com.google.android.tvlauncher", "com.google.android.apps.tv.launcherx")
    val tvSettings = setOf("com.android.settings", "com.android.tv.settings")
    private val terms = listOf("youtube", "tube", "video", "netflix", "browser", "chrome", "puffin",
        "tvbro", "silk", "web", "tiktok", "vieon", "fptplay", "tv360", "disney", "vending")
    fun allowed(pkg: String, excluded: Set<String>) = pkg !in protected && pkg !in excluded

    // Used until a parent picks a level. The store asks for the PIN so a child cannot add or remove apps.
    fun level(pkg: String, isNew: Boolean, forNew: AppLevel) = when {
        pkg in defaults -> AppLevel.LIMITED
        pkg == APP_STORE -> AppLevel.BLOCKED
        isNew -> forNew
        else -> AppLevel.FREE
    }

    // Launchers and file managers all hand over to a system screen with this in its name.
    fun uninstalling(screen: String?) = screen?.contains("uninstall", ignoreCase = true) == true

    // Stock settings can also provide a fallback Home, so they stay in the set regardless.
    fun settings(found: Set<String>, home: String?): Set<String> =
        tvSettings + found.filter { it !in protected && it != home }

    private fun priority(app: AppEntry) = terms.any {
        app.pkg.contains(it, ignoreCase = true) || app.label.contains(it, ignoreCase = true)
    }

    fun sorted(apps: List<AppEntry>): List<AppEntry> {
        val az = Collator.getInstance(Locale("vi")).apply { strength = Collator.SECONDARY }
        return apps.distinctBy { it.pkg }.sortedWith(compareByDescending<AppEntry> { priority(it) }
            .thenComparator { a, b -> az.compare(a.label, b.label) }.thenBy { it.pkg })
    }
}
