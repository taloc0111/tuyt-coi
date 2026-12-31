package com.tuytcoi.tv

import java.util.Calendar
import java.util.Locale
import kotlin.math.min

object GuardLogic {
    fun resetKey(confirmedDate: String, today: String): String? =
        if (confirmedDate == today) "used.$today" else null

    fun date(c: Calendar) = String.format(Locale.US, "%04d-%02d-%02d",
        c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))

    private fun code(now: Calendar, shift: Int, reverse: Boolean): String {
        val c = now.clone() as Calendar
        c.add(Calendar.MINUTE, shift)
        val h = c.get(Calendar.HOUR_OF_DAY)
        val m = c.get(Calendar.MINUTE)
        return if (reverse) String.format(Locale.US, "%02d%02d", m, h)
            else String.format(Locale.US, "%02d%02d", h, m)
    }

    fun valid(pin: String, now: Calendar, mode: Int, offset: Int, grace: Int = 10): Boolean {
        val shift = if (mode == 2) offset else 0
        return pin == code(now, shift, mode == 1) ||
            (now.get(Calendar.SECOND) < grace && pin == code(now, shift - 1, mode == 1))
    }

    data class Attempts(val failures: Int, val until: Long)

    fun afterAttempt(failures: Int, valid: Boolean, max: Int, now: Long): Attempts = when {
        valid -> Attempts(0, 0L)
        failures + 1 >= max -> Attempts(0, now + 30_000L)
        else -> Attempts(failures + 1, 0L)
    }

    fun remaining(limit: Int, bonus: Int, used: Long) =
        ((limit + bonus) * 60_000L - used).coerceAtLeast(0L)

    fun warning(previous: Long, current: Long, minutes: Int = 5): Boolean {
        val threshold = minutes * 60_000L
        return minutes > 0 && previous > threshold && current in 1..threshold
    }

    fun clockVisible(ms: Long, lastTenOnly: Boolean) = ms > 0 && (!lastTenOnly || ms < 600_000L)

    // The polling interval straddling midnight belongs partly to each date.
    fun split(now: Calendar, ms: Long, add: (String, Long) -> Unit) {
        val elapsedToday = ((now.get(Calendar.HOUR_OF_DAY) * 60L + now.get(Calendar.MINUTE)) * 60L +
            now.get(Calendar.SECOND)) * 1000 + now.get(Calendar.MILLISECOND)
        val today = min(ms, elapsedToday)
        if (ms > today) {
            val yesterday = now.clone() as Calendar
            yesterday.add(Calendar.DAY_OF_MONTH, -1)
            add(date(yesterday), ms - today)
        }
        if (today > 0) add(date(now), today)
    }
}

fun duration(ms: Long): String {
    val n = (ms + 999) / 1000
    return if (n >= 3600) String.format(Locale.US, "%d:%02d:%02d", n / 3600, n / 60 % 60, n % 60)
        else String.format(Locale.US, "%02d:%02d", n / 60, n % 60)
}

fun minutesText(n: Int): String = when {
    n < 60 -> tr("$n phút", "$n min")
    n % 60 == 0 -> tr("${n / 60} giờ", "${n / 60} hr")
    else -> tr("${n / 60} giờ ${n % 60} phút", "${n / 60} hr ${n % 60} min")
}
