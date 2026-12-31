package com.tuytcoi.tv

// Permission to stay in TV settings after a correct PIN. It lives in memory only and
// lasts while settings are open, plus a short grace for pages that hop to another app.
object SettingsPass {
    const val GRACE_MS = 30_000L
    private var until = 0L

    fun grant(elapsed: Long) { until = elapsed + GRACE_MS }
    fun active(elapsed: Long) = elapsed < until
    fun clear() { until = 0L }

    // Called while settings are in front. An expired pass must not come back to life.
    fun renew(elapsed: Long): Boolean {
        if (!active(elapsed)) return false
        grant(elapsed)
        return true
    }
}

// A blocked app the parents have opened. It ends on Home or when the screen goes dark.
object AppPass {
    private var pkg: String? = null

    fun grant(name: String) { pkg = name }
    fun active(name: String) = pkg == name
    fun clear() { pkg = null }
}
