package com.tuytcoi.tv

import android.content.SharedPreferences
import java.util.Calendar
import java.util.GregorianCalendar
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class KidsTest {
    private val prefs = MemoryPrefs()
    private var elapsed = 1_000_000L
    private val store = Store(prefs) { elapsed }
    private val monday = GregorianCalendar(2026, 11, 28, 15, 0, 0)
    private val saturday = GregorianCalendar(2027, 0, 2, 15, 0, 0)
    private val minute = 60_000L

    @Before fun start() = Viewer.clear()
    @After fun end() = Viewer.clear()

    private fun add(name: String, code: String): Kid = store.newKid().copy(name = name).also { store.saveKid(it, code) }
    private fun three() = listOf(add("An", "1111"), add("Bo", "2222"), add("Chi", "3333"))
    private fun reason(now: Calendar = monday) = store.reason(now, store.today(now))?.reason

    @Test fun withoutProfilesNothingChanges() {
        assertTrue(store.kids.isEmpty())
        assertNull(reason())
        store.addUsage(5 * minute, monday)
        assertEquals(5 * minute, store.today(monday).usedMs)
        assertTrue("used.2026-12-28" in prefs.all)
        store.addUsage(85 * minute, monday)
        assertEquals(LockReason.DAILY_LIMIT, reason())
    }

    @Test fun asksWhoIsWatchingAndCountsOnlyThatChild() {
        val (an, bo, chi) = three()
        assertEquals(LockReason.CHOOSE_VIEWER, reason())
        Viewer.watch(listOf(bo))
        assertNull(reason())
        store.addUsage(20 * minute, monday)
        assertEquals(listOf(0L, 20 * minute, 0L), listOf(an, bo, chi).map { store.usage(it.id, monday).usedMs })
        store.addUsage(25 * minute, monday)
        assertEquals(LockReason.DAILY_LIMIT, reason())
        Viewer.watch(listOf(an))
        assertNull(reason())
        assertEquals(45 * minute, store.today(monday).remainingMs)
    }

    @Test fun watchingTogetherSpendsEveryonesTimeAndStopsAtTheFirstLimit() {
        val (an, bo, chi) = three()
        store.setKidLimit(an.id, false, 30)
        Viewer.watch(listOf(an, bo))
        store.addUsage(30 * minute, monday)
        assertEquals(LockReason.DAILY_LIMIT, reason())
        assertEquals(15 * minute, store.usage(bo.id, monday).remainingMs)
        assertEquals(0L, store.usage(chi.id, monday).usedMs)
        Viewer.watch(listOf(bo))
        assertNull(reason())
    }

    @Test fun togetherCanHaveMinutesOfItsOwn() {
        val (an, bo, chi) = three()
        assertFalse(store.sharedTime(monday))
        store.setKidLimit(Kid.TOGETHER, false, 30)
        assertTrue(store.sharedTime(monday))
        assertFalse("weekends keep their own setting", store.sharedTime(saturday))
        // A child whose own time is over can still join, and nobody's own minutes are touched.
        Viewer.watch(listOf(an))
        store.addUsage(45 * minute, monday)
        assertEquals(LockReason.DAILY_LIMIT, reason())
        Viewer.watch(listOf(an, bo))
        assertNull(reason())
        store.addUsage(20 * minute, monday)
        assertEquals(10 * minute, store.today(monday).remainingMs)
        assertEquals(listOf(45 * minute, 0L, 0L), listOf(an, bo, chi).map { store.usage(it.id, monday).usedMs })
        // Any group draws from the same minutes.
        Viewer.watch(listOf(bo, chi))
        store.addUsage(10 * minute, monday)
        assertEquals(LockReason.DAILY_LIMIT, reason())
        Viewer.watch(listOf(bo))
        assertNull(reason())
        // Deleting the first child must not touch the shared counter.
        store.removeKid(an.id)
        assertEquals(30 * minute, store.usage(Kid.TOGETHER, monday).usedMs)
        store.removeKid(bo.id)
        assertFalse(store.sharedTime(monday))
    }

    @Test fun eyeBreaksStayWithEachChildWhenMinutesAreShared() {
        val (an, bo, chi) = three()
        store.setKidLimit(Kid.TOGETHER, false, 0)
        store.sessionMinutes = 30
        Viewer.watch(listOf(an, bo))
        store.addUsage(30 * minute, monday)
        assertEquals(LockReason.SESSION_BREAK, reason())
        Viewer.watch(listOf(bo, chi))
        assertEquals(LockReason.SESSION_BREAK, reason())
        Viewer.watch(listOf(chi))
        assertNull(reason())
    }

    @Test fun extraMinutesGoToTheSharedTime() {
        val (an, bo, _) = three()
        for (dayOff in listOf(false, true)) store.setKidLimit(Kid.TOGETHER, dayOff, 30)
        assertEquals(Kid.TOGETHER, store.budgets.last().id)
        Viewer.watch(listOf(an, bo))
        store.grant(15)
        assertEquals(15, store.usage(Kid.TOGETHER).bonusMinutes)
        assertEquals(0, store.usage(an.id).bonusMinutes)
    }

    @Test fun parentsConfirmTheWholeGroupAndChildrenOnlyThemselves() {
        val (an, bo, chi) = three()
        store.setPin("135790")
        assertEquals(listOf(bo), store.confirm("2222", listOf(an, bo)))
        assertEquals(listOf(an), store.confirm("1111", listOf(an, bo)))
        assertEquals("a child outside the group does not count", emptyList<Kid>(), store.confirm("3333", listOf(an, bo)))
        assertEquals(listOf(an, bo, chi), store.confirm("135790", listOf(an, bo, chi)))
        assertEquals(0, store.failures())
    }

    @Test fun aChildsCodeDoesNotGiveMoreTriesAtTheParentsCode() {
        val (an, bo, _) = three()
        store.setPin("135790")
        repeat(4) { assertTrue(store.confirm("00000$it", listOf(an, bo)).isEmpty()) }
        assertEquals(listOf(an), store.confirm("1111", listOf(an, bo)))
        assertEquals(4, store.failures())
        assertTrue(store.confirm("000009", listOf(an, bo)).isEmpty())
        assertTrue(store.lockedSeconds() > 0)
        assertTrue("locked for everyone", store.confirm("135790", listOf(an, bo)).isEmpty())
        elapsed += 31_000
        assertEquals(listOf(an, bo), store.confirm("135790", listOf(an, bo)))
    }

    @Test fun parentsAreNeverCountedOrLocked() {
        val kids = three()
        store.saveWindow(BlockWindow(WindowType.NOON, true, 0, 1439))
        assertEquals(LockReason.BLOCKED_WINDOW, reason())
        Viewer.watchAsParent()
        assertNull(reason())
        assertTrue(store.today(monday).free)
        store.addUsage(500 * minute, monday)
        for (kid in kids) assertEquals(0L, store.usage(kid.id, monday).usedMs)
        assertFalse(prefs.all.keys.any { it.startsWith("used.") })
    }

    @Test fun weekendsAndHolidaysUseTheOtherLimit() {
        val an = add("An", "1111")
        store.setKidLimit(an.id, false, 30)
        store.setKidLimit(an.id, true, 75)
        assertEquals(30, store.usage(an.id, monday).limit)
        assertEquals(75, store.usage(an.id, saturday).limit)
        store.setHoliday(2)
        assertEquals(75, store.usage(an.id, monday).limit)
        store.setKidLimit(an.id, true, 0)
        assertTrue(store.usage(an.id, saturday).free)
    }

    @Test fun extraTimeGoesToOneChild() {
        val (an, bo, _) = three()
        store.grant(15, listOf(an.id))
        assertEquals(15, store.usage(an.id).bonusMinutes)
        assertEquals(0, store.usage(bo.id).bonusMinutes)
        store.grant(-1, listOf(bo.id))
        assertTrue(store.usage(bo.id).free)
        assertFalse(store.usage(an.id).free)
    }

    @Test fun eyeBreakBelongsToTheChildWhoWatched() {
        val (an, bo, _) = three()
        store.sessionMinutes = 15
        Viewer.watch(listOf(an))
        store.addUsage(15 * minute, monday)
        assertEquals(LockReason.SESSION_BREAK, reason())
        Viewer.watch(listOf(bo))
        assertNull(reason())
        store.resetSession()
        Viewer.watch(listOf(an))
        assertNull(reason())
    }

    @Test fun aDeletedChildNeverHandsMinutesToANewOne() {
        val (_, _, chi) = three()
        Viewer.watch(listOf(chi))
        store.addUsage(40 * minute, monday)
        store.removeKid(chi.id)
        assertTrue(Viewer.ids.isEmpty())
        assertFalse(prefs.all.keys.any { it.startsWith("kid.${chi.id}.") || it.endsWith(".k${chi.id}") })
        val next = add("Dan", "3333")
        assertNotEquals(chi.id, next.id)
        assertEquals(0L, store.usage(next.id, monday).usedMs)
        assertEquals(listOf("An", "Bo", "Dan"), store.kids.map { it.name })
    }

    @Test fun codesAreHashedAndMustDiffer() {
        val (an, bo, _) = three()
        assertTrue(store.codeTaken(bo.id, "1111"))
        assertFalse(store.codeTaken(an.id, "1111"))
        assertFalse(store.codeTaken(an.id, "9999"))
        assertFalse(prefs.all.values.any { it == "1111" })
    }

    @Test fun suggestedNamesSkipTheOnesInUse() {
        store.saveKid(store.newKid(), "1111")
        assertEquals("Bé 2", store.newKid().name)
        store.saveKid(store.kids[0].copy(name = "An"))
        assertEquals(listOf("An"), store.kids.map { it.name })
        assertEquals("Bé 1", store.newKid().name)
    }
}

class MemoryPrefs : SharedPreferences {
    private val data = mutableMapOf<String, Any?>()
    override fun getAll(): MutableMap<String, *> = data.toMutableMap()
    override fun getString(key: String, d: String?) = data[key] as String? ?: d
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, d: MutableSet<String>?) = (data[key] as Set<String>?)?.toMutableSet() ?: d
    override fun getInt(key: String, d: Int) = data[key] as Int? ?: d
    override fun getLong(key: String, d: Long) = data[key] as Long? ?: d
    override fun getFloat(key: String, d: Float) = data[key] as Float? ?: d
    override fun getBoolean(key: String, d: Boolean) = data[key] as Boolean? ?: d
    override fun contains(key: String) = key in data
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun edit() = object : SharedPreferences.Editor {
        private val changes = mutableMapOf<String, Any?>()
        private fun put(key: String, v: Any?) = apply { changes[key] = v }
        override fun putString(key: String, v: String?) = put(key, v)
        override fun putStringSet(key: String, v: MutableSet<String>?) = put(key, v)
        override fun putInt(key: String, v: Int) = put(key, v)
        override fun putLong(key: String, v: Long) = put(key, v)
        override fun putFloat(key: String, v: Float) = put(key, v)
        override fun putBoolean(key: String, v: Boolean) = put(key, v)
        override fun remove(key: String) = put(key, null)
        override fun clear() = apply { data.keys.forEach { changes[it] = null } }
        override fun commit(): Boolean {
            for ((k, v) in changes) if (v == null) data.remove(k) else data[k] = v
            return true
        }
        override fun apply() { commit() }
    }
}
