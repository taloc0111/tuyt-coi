package com.tuytcoi.tv

import org.junit.Assert.*
import org.junit.Test

class LockTimerTest {
    @Test fun monotonicDeadlineRoundsUpAndSkipsMissedTicks() {
        val start = 987_654_321L
        val timer = LockTimer.start(start, 60, false)!!
        assertEquals(60, timer.secondsLeft(start))
        assertEquals(1000L, timer.nextTickMs(start))
        assertEquals(60, timer.secondsLeft(start + 999))
        assertEquals(59, timer.secondsLeft(start + 1_000))
        assertEquals(24, timer.secondsLeft(start + 36_872))
        assertEquals(128L, timer.nextTickMs(start + 36_872))
        assertEquals(1, timer.secondsLeft(start + 59_999))
        assertEquals(0, timer.secondsLeft(start + 60_000))
        assertEquals(0, timer.secondsLeft(start + 100_000))
    }

    @Test fun sleepTakesPriorityOverTenSecondHome() {
        for (seconds in listOf(30, 60)) {
            val timer = LockTimer.start(120, seconds, true)!!
            assertEquals(LockAction.SLEEP, timer.action)
            assertEquals(seconds - 10, timer.secondsLeft(10_120))
        }
    }

    @Test fun onlyUseLegacyHomeWhenSleepDisabled() {
        assertNull(LockTimer.start(5, 0, false))
        val timer = LockTimer.start(5, 0, true)!!
        assertEquals(LockAction.HOME, timer.action)
        assertEquals(10, timer.secondsLeft(5))
        assertEquals(0, timer.secondsLeft(10_005))
    }

    @Test fun reopeningRestartsCountdown() {
        val first = LockTimer.start(0, 30, false)!!
        val reopened = LockTimer.start(28_000, 30, false)!!
        assertEquals(2, first.secondsLeft(28_000))
        assertEquals(30, reopened.secondsLeft(28_000))
        assertEquals(28, reopened.secondsLeft(30_000))
    }
}
