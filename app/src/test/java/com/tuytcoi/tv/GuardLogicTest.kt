package com.tuytcoi.tv

import java.util.Calendar
import java.util.GregorianCalendar
import org.junit.Assert.*
import org.junit.Test

class GuardLogicTest {
    private fun at(hour: Int, min: Int, sec: Int) = GregorianCalendar(2027, 0, 1, hour, min, sec)
    @Test fun clock() {
        assertTrue(GuardLogic.valid("0805", at(8,5,45), 0, 0))
        assertTrue(GuardLogic.valid("1630", at(16,30,59), 0, 0))
        assertTrue(GuardLogic.valid("0009", at(0,9,0), 0, 0))
        assertFalse(GuardLogic.valid("805", at(8,5,3), 0, 0))
        assertFalse(GuardLogic.valid("0802", at(8,5,3), 0, 0))
    }
    @Test fun grace() {
        assertTrue(GuardLogic.valid("2359", at(0,0,9), 0, 0))
        assertFalse(GuardLogic.valid("2359", at(0,0,10), 0, 0))
        assertTrue(GuardLogic.valid("0759", at(8,0,0), 0, 0))
    }
    @Test fun modes() {
        assertTrue(GuardLogic.valid("0518", at(18,5,44), 1, 0))
        assertTrue(GuardLogic.valid("5923", at(0,0,5), 1, 0))
        assertTrue(GuardLogic.valid("0001", at(23,55,55), 2, 6))
        assertTrue(GuardLogic.valid("0000", at(23,55,9), 2, 6))
        assertFalse(GuardLogic.valid("0000", at(23,55,10), 2, 6))
    }
    @Test fun midnight() {
        val stamp = at(0,0,0).apply { set(Calendar.MILLISECOND, 200) }
        val days = mutableMapOf<String,Long>()
        GuardLogic.split(stamp, 1000) { day, ms -> days[day] = ms }
        assertEquals(mapOf("2026-12-31" to 800L, "2027-01-01" to 200L), days)
    }
    @Test fun allowance() {
        assertEquals(0L, GuardLogic.remaining(2, 0, 121000L))
        assertEquals(900000L, GuardLogic.remaining(2, 15, 120000L))
        assertTrue(GuardLogic.warning(300512, 299600))
        assertFalse(GuardLogic.warning(299600, 298500))
        assertEquals("01:00",duration(59300))
    }
    @Test fun configurableGrace() {
        for (grace in listOf(0, 10, 20)) for (second in 0..59) {
            val c = at(0,0,second)
            assertTrue(GuardLogic.valid("0000", c, 0, 0, grace))
            assertEquals(second < grace, GuardLogic.valid("2359", c, 0, 0, grace))
            assertFalse(GuardLogic.valid("2358", c, 0, 0, grace))
        }
    }
    @Test fun threeOrFiveFailures() {
        for (limit in listOf(3, 5)) {
            var result = GuardLogic.Attempts(0, 0)
            for (attempt in 1 until limit) {
                result = GuardLogic.afterAttempt(result.failures, false, limit, 1234)
                assertEquals(GuardLogic.Attempts(attempt, 0), result)
            }
            assertEquals(GuardLogic.Attempts(0, 0), GuardLogic.afterAttempt(result.failures, true, limit, 1234))
            assertEquals(GuardLogic.Attempts(0, 31234), GuardLogic.afterAttempt(result.failures, false, limit, 1234))
        }
    }
    @Test fun warningAndClock() {
        for (minutes in listOf(3,5,10)) {
            val t = minutes * 60000L
            assertTrue(GuardLogic.warning(t + 1, t, minutes))
            assertFalse(GuardLogic.warning(t, t - 1, minutes))
            assertFalse(GuardLogic.warning(t + 1, t - 1, 0))
        }
        assertFalse(GuardLogic.clockVisible(600000, true))
        assertTrue(GuardLogic.clockVisible(599999, true))
        assertTrue(GuardLogic.clockVisible(600000, false))
        assertFalse(GuardLogic.clockVisible(0, false))
    }
    @Test fun appSafety() {
        val blocked = setOf("tv.home", "vendor.settings")
        for (name in blocked + AppRules.protected) assertFalse(AppRules.allowed(name, blocked))
        for (pkg in AppRules.defaults + "system.netflix" + AppRules.APP_STORE) assertTrue(AppRules.allowed(pkg, blocked))
        val list = listOf(AppEntry("a", "Books"), AppEntry("z.browser", "Zebra"),
            AppEntry("v", "My VIDEO"), AppEntry("b", "Art"), AppEntry("v", "Second"))
        assertEquals(listOf("v", "z.browser", "b", "a"), AppRules.sorted(list).map { it.pkg })
    }
}
