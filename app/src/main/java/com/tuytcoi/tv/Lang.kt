package com.tuytcoi.tv

import android.app.Application
import android.content.Context

// The parent picks the language here, so it can differ from the language of the TV.
object Lang {
    var english = false

    private fun prefs(c: Context) = c.getSharedPreferences("setup", Context.MODE_PRIVATE)
    fun load(c: Context) { english = prefs(c).getBoolean("english", false) }
    fun toggle(c: Context) {
        english = !english
        prefs(c).edit().putBoolean("english", english).apply()
    }
    val name get() = tr("Tiếng Việt", "English")
}

fun tr(vi: String, en: String) = if (Lang.english) en else vi

class GuardApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Lang.load(this)
    }
}
