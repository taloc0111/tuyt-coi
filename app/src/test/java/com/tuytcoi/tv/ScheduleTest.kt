package com.tuytcoi.tv

import java.util.Calendar
import java.util.GregorianCalendar
import org.junit.Assert.*
import org.junit.Test

class ScheduleTest {
    private val date = "2026-12-29"
    @Test fun weekdaysAndSunday() {
        val week = GregorianCalendar(2026, 11, 28)
        val keys = Schedule.days.mapIndexed { i, d -> Schedule.dayKey(d) to (i + 1) * 15 }.toMap()
        repeat(7) { i ->
            val day = week.get(Calendar.DAY_OF_WEEK)
            assertEquals(if (i == 6) Calendar.SUNDAY else i + 2, day)
            assertEquals((i + 1) * 15, Schedule.effective(day, 0, null, date, keys::getValue))
            week.add(Calendar.DATE, 1)
        }
    }
    @Test fun migrateWithoutOverwriting() {
        val old = mapOf("weekdayLimitMinutes" to 45, "weekendLimitMinutes" to 120,
            "bedtimeEnabled" to true, "bedtimeStart" to 1380, "bedtimeEnd" to 390,
            "schedule.day.3" to 60)
        val delta = Schedule.migrate(old, 90)
        assertFalse("schedule.day.3" in delta)
        listOf(2,4,5,6).forEach { assertEquals(45, delta[Schedule.dayKey(it)]) }
        listOf(7,1).forEach { assertEquals(120, delta[Schedule.dayKey(it)]) }
        assertEquals(120, delta["schedule.holiday"])
        assertEquals(true, delta["BED.enabled"])
        assertEquals(1380, delta["BED.start"])
        assertEquals(390, delta["BED.end"])
        assertTrue(Schedule.migrate(old + delta, 90).isEmpty())
        val prior = Schedule.migrate(mapOf("limit" to 2), 90)
        Schedule.days.forEach { assertEquals(15, prior[Schedule.dayKey(it)]) }
        assertEquals(75, Schedule.migrate(mapOf("schedule.day.1" to 75), 90)["schedule.holiday"])
    }
    @Test fun holidayModes() {
        val read = { key: String -> if (key == "schedule.holiday") 150 else 60 }
        assertEquals(60, Schedule.effective(3, 0, date, date, read))
        assertEquals(150, Schedule.effective(3, 1, date, date, read))
        assertEquals(60, Schedule.effective(4, 1, date, "2026-12-30", read))
        assertEquals(150, Schedule.effective(4, 2, null, "2026-12-30", read))
    }
    @Test fun midnightAndEqualBoundary() {
        val bed = BlockWindow(WindowType.BED, true, 1320, 390)
        for (m in listOf(1320,1439,0,389)) assertTrue(bed.active(m, false))
        for (m in listOf(390, 1200, 1319)) assertFalse(bed.active(m, false))
        assertFalse(bed.copy(end=1320).active(1320, false))
        assertFalse(bed.copy(enabled=false).active(1320, false))
        assertTrue(bed.active(0, true))
        assertTrue(BlockWindow(WindowType.NOON, true).active(780, true))
        assertFalse(BlockWindow(WindowType.STUDY, true).active(1200, true))
    }
    @Test fun overlappingAndPriority() {
        val all = listOf(WindowType.NOON, WindowType.STUDY, WindowType.BED).map { BlockWindow(it, true, 600, 900) }
        fun lock(list: List<BlockWindow>, manual: Boolean = false, holiday: Boolean = false,
                 expired: Boolean = true, rest: Long = 100) =
            Schedule.resolve(manual, list, 720, holiday, expired, rest, 50)
        assertEquals(LockReason.MANUAL_LOCK, lock(all, true)?.reason)
        assertEquals(WindowType.BED, lock(all)?.window?.type)
        assertEquals(WindowType.STUDY, lock(all.take(2))?.window?.type)
        assertEquals(WindowType.NOON, lock(all.take(2), holiday = true)?.window?.type)
        assertEquals(LockReason.DAILY_LIMIT, lock(emptyList())?.reason)
        assertEquals(LockReason.SESSION_BREAK, lock(emptyList(), expired=false)?.reason)
        assertNull(lock(emptyList(), expired=false, rest=50))
    }
    @Test fun dashboardText() {
        val day = DayUsage(date,0,0,false,90,false)
        val normal = day.copyForScreen()
        assertEquals("01:30:00", normal.counter)
        assertEquals("100% còn lại · Chưa dùng phút nào", normal.caption)
        assertTrue(normal.limitLine.contains("1 giờ 30 phút (90 phút)"))
        assertTrue(normal.watched.endsWith("Sẵn sàng!"))
        val free = day.copy(limit=0,free=true).copyForScreen()
        assertEquals("Không giới hạn", free.counter)
        assertTrue(free.reminder.contains("không giới hạn giờ xem"))
        val bonus = day.copy(limit=120, bonusMinutes=30, usedMs=30*60_000L,holiday=true)
        assertEquals(120*60_000L,bonus.remainingMs)
        assertEquals("80% còn lại · Đã xem 30 phút",bonus.copyForScreen().caption)
        assertTrue(bonus.copyForScreen().limitLine.endsWith("+30p · Ngày lễ"))
        assertEquals("00:00:00",day.copy(usedMs=90*60_000L).copyForScreen().counter)
    }
    @Test fun fourReasons() {
        val daily = LockState(LockReason.DAILY_LIMIT).copyForScreen(0)
        assertEquals("Đã khóa • Hết giờ xem", daily.status)
        assertEquals("Tuýt còi! Hết giờ rồi con ơi!",daily.title)
        val manual = LockState(LockReason.MANUAL_LOCK).copyForScreen(0)
        assertEquals("LỆNH NHẮC • TẠM KHÓA",manual.pill)
        assertEquals("Tuýt còi! Tạm nghỉ xem nhé!",manual.title)
        val rest = LockState(LockReason.SESSION_BREAK,breakUntil=91000).copyForScreen(1000)
        assertEquals("Tạm nghỉ • Mắt cần nghỉ",rest.status)
        assertEquals("Tuýt còi! Cho mắt nghỉ chút nhé!",rest.title)
        assertTrue(rest.note.endsWith("01:30"))
        val study = LockState(LockReason.BLOCKED_WINDOW,BlockWindow(WindowType.STUDY,true)).copyForScreen(0)
        assertEquals("Đã khóa • Giờ học tối",study.status)
        assertEquals("LỆNH NHẮC • GIỜ HỌC TỐI", study.pill)
        assertEquals("Tuýt còi! Đang giờ cấm xem!",study.title)
        assertTrue(study.note.contains("19:00–20:30"))
    }
}
