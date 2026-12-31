package com.tuytcoi.tv

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ReminderAndResetTest {
    @Test fun sevenCoachNotesPerRoundWithoutAdjacentRepeats() {
        val random = Random(71)
        var remaining = emptySet<String>()
        var previous: String? = null
        assertEquals(7, Reminders.coachNotes.distinct().size)
        repeat(20) {
            val seen = mutableSetOf<String>()
            repeat(7) {
                val draw = Reminders.drawCoachNote(remaining, previous, random)
                assertTrue(seen.add(draw.note))
                assertNotEquals(previous, draw.note)
                remaining = draw.remaining
                previous = draw.note
            }
            assertEquals(Reminders.coachNotes.toSet(), seen)
            assertTrue(remaining.isEmpty())
        }
    }

    @Test fun coachNoteStaysInsideDailyCopyAndDoesNotReplaceOtherReasons() {
        val daily = LockState(LockReason.DAILY_LIMIT)
        val manual = LockState(LockReason.MANUAL_LOCK)
        val rest = LockState(LockReason.SESSION_BREAK, breakUntil = 60_000)
        val blocked = LockState(LockReason.BLOCKED_WINDOW, BlockWindow(WindowType.BED, true))
        for (note in Reminders.coachNotes) {
            assertEquals(note, daily.copyForScreen(0, note).note)
            assertEquals(note, daily.copyForScreen(55_000, note).note)
            for (other in listOf(manual, rest, blocked)) {
                assertEquals(other.copyForScreen(0), other.copyForScreen(0, note))
            }
        }
        assertTrue(rest.copyForScreen(15_000).note.endsWith("00:45"))
    }

    @Test fun resetOnlyTheSelectedDay() {
        val day = "2026-12-29"
        val data = mutableMapOf("used.$day" to 900_000L, "used.2026-12-28" to 42L,
            "bonus.$day" to 15L, "schedule.day.3" to 90L, "restUntil" to 123L)
        val expected = data - "used.$day"
        data.remove(GuardLogic.resetKey(day, day))
        assertEquals(expected, data)
        assertEquals(105 * 60000L, GuardLogic.remaining(90, 15, data["used.$day"] ?: 0))
    }

    @Test fun midnightInvalidatesConfirmation() {
        assertNull(GuardLogic.resetKey("2026-12-31", "2027-01-01"))
    }

    @Test fun randomRemindersDoNotRepeat() {
        val random = Random(23)
        var last = -1
        val seen = mutableSetOf<Int>()
        repeat(300) {
            val next = Reminders.pick(Reminders.RANDOM, last, random)
            assertTrue(next in Reminders.messages.indices)
            assertNotEquals(next, last)
            last = next
            seen += next
        }
        assertEquals(Reminders.messages.size, seen.size)
        assertEquals(seen.size, Reminders.messages.distinct().size)
    }

    @Test fun fixedSelectionAndDailyLimitStillWork() {
        for (i in Reminders.messages.indices) assertEquals(i, Reminders.pick(i, i))
        assertEquals(0, Reminders.pick(1000, -1))
        val day = DayUsage("2026-12-29", 0, 15, false, 90, true)
        val tip = Reminders.messages.last()
        assertEquals("Hôm nay con có 1 giờ 45 phút để xem. $tip", day.copyForScreen(tip = tip).reminder)
        assertTrue(day.copy(free = true).copyForScreen(tip = tip).reminder.contains("không giới hạn"))
    }
}
