package com.tuytcoi.tv

import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class LangTest {
    private val vietnamese = Regex("[À-ỹĐđ]")

    @After fun reset() { Lang.english = false }

    private fun texts(): List<String> {
        val day = DayUsage("2026-12-29", 30 * 60_000L, 15, false, 90, true)
        val windows = WindowType.values().map { LockState(LockReason.BLOCKED_WINDOW, BlockWindow(it, true)) }
        val others = (LockReason.values().toList() - LockReason.BLOCKED_WINDOW).map { LockState(it) }
        val locks = (windows + others).map { it.copyForScreen(0) }.flatMap { listOf(it.status, it.pill, it.title, it.note) }
        val boards = listOf(day, day.copy(free = true), day.copy(usedMs = 0), day.copy(usedMs = 105 * 60_000L))
            .map { it.copyForScreen() }.flatMap { listOf(it.counter, it.caption, it.limitLine, it.watched, it.reminder) }
        return locks + boards + Schedule.modes + Reminders.messages + Reminders.coachNotes +
            listOf(15, 60, 90).map(::minutesText) + listOf(day, day.copy(free = true), day.copy(usedMs = 105 * 60_000L)).map { it.left() }
    }

    @Test fun englishScreensHaveNoVietnameseLeft() {
        val before = texts()
        Lang.english = true
        val after = texts()
        assertEquals(before.size, after.size)
        for (text in after) assertFalse(text, vietnamese.containsMatchIn(text))
        assertEquals("Locked • Bedtime", LockState(LockReason.BLOCKED_WINDOW,
            BlockWindow(WindowType.BED, true)).copyForScreen(0).status)
        assertEquals("1 hr 30 min", minutesText(90))
    }

    @Test fun switchingBackRestoresVietnamese() {
        val before = texts()
        Lang.english = true
        Lang.english = false
        assertEquals(before, texts())
    }

    @Test fun storedReminderPositionsFitBothLanguages() {
        for (english in listOf(false, true)) {
            Lang.english = english
            assertEquals(10, Reminders.messages.distinct().size)
            assertEquals(7, Reminders.coachNotes.distinct().size)
            for (i in Reminders.choices - Reminders.RANDOM) assertEquals(i, Reminders.pick(i, -1))
        }
    }

    @Test fun coachNotesSurviveALanguageChange() {
        val old = Reminders.drawCoachNote(emptySet(), null)
        Lang.english = true
        assertTrue(Reminders.drawCoachNote(old.remaining, old.note).note in Reminders.coachNotes)
    }
}
