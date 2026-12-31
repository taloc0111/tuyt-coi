package com.tuytcoi.tv

enum class LockAction { SLEEP, HOME }

class LockTimer private constructor(val action: LockAction, private val deadline: Long) {
    fun secondsLeft(elapsed: Long): Int =
        (((deadline - elapsed).coerceAtLeast(0) + 999) / 1000).toInt()

    // Align with the next displayed second even if a frame was delayed.
    fun nextTickMs(elapsed: Long): Long =
        (deadline - elapsed - (secondsLeft(elapsed) - 1) * 1000L).coerceIn(1L, 1000L)

    companion object {
        fun choosing(elapsed: Long) = LockTimer(LockAction.HOME, elapsed + 120_000L)

        fun start(elapsed: Long, sleepSeconds: Int, autoHome: Boolean): LockTimer? = when {
            sleepSeconds > 0 -> LockTimer(LockAction.SLEEP, elapsed + sleepSeconds * 1000L)
            autoHome -> LockTimer(LockAction.HOME, elapsed + 10_000L)
            else -> null
        }
    }
}
