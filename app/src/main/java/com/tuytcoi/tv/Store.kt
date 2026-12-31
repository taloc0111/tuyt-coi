package com.tuytcoi.tv

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import java.util.Calendar

class Store(private val p: SharedPreferences, private val clock: () -> Long = SystemClock::elapsedRealtime) {
    // Keep short, artificial test limits out of the family's daily totals.
    constructor(context: Context) : this(context.getSharedPreferences(
        if (BuildConfig.DEBUG) "trial-${BuildConfig.TRIAL_MINUTES}" else "guard", Context.MODE_PRIVATE))
    private fun option(key: String, default: Int, allowed: List<Int>) =
        p.getInt(key, default).takeIf { it in allowed } ?: default
    private fun save(key: String, v: Int) = p.edit().putInt(key, v).apply()
    var warningMinutes: Int
        get() = option("warning", 5, listOf(0, 3, 5, 10))
        set(v) = save("warning", v)
    var popupSeconds: Int
        get() = option("popup", 5, listOf(3, 5, 8, 10))
        set(v) = save("popup", v)
    var corner: Int
        get() = p.getInt("corner", 0).coerceIn(0, 3)
        set(v) = save("corner", v)
    var fontSize: Int
        get() = option("clockSize", 15, listOf(15, 19))
        set(v) = save("clockSize", v)
    var opacity: Int
        get() = option("opacity", 90, listOf(30, 60, 90))
        set(v) = save("opacity", v)
    var lastTenOnly: Boolean
        get() = p.getBoolean("lastTen", false)
        set(v) = p.edit().putBoolean("lastTen", v).apply()
    var expiry: Int
        get() = p.getInt("expiry", BLOCK).coerceIn(BLOCK, SOFT_ONLY)
        set(v) = save("expiry", v)
    var sleepSeconds: Int
        get() = option("sleepSeconds", 60, listOf(0, 30, 60))
        set(v) = save("sleepSeconds", v)
    var messageIndex: Int
        get() = option("message", 0, Reminders.choices)
        set(v) = save("message", v)
    fun nextReminder(place: ReminderPlace): String {
        val key = "lastReminder.${place.name}"
        val selected = messageIndex
        val index = Reminders.pick(selected, p.getInt(key, -1))
        if (selected == Reminders.RANDOM) save(key, index)
        return Reminders.messages[index]
    }
    fun nextCoachNote(): String {
        val draw = Reminders.drawCoachNote(p.getStringSet("coachRemaining", null).orEmpty(),
            p.getString("coachLast", null))
        p.edit().putStringSet("coachRemaining", draw.remaining).putString("coachLast", draw.note).apply()
        return draw.note
    }
    var graceSeconds: Int
        get() = option("grace", 10, listOf(0, 10, 20))
        set(v) = save("grace", v)
    var maxFailures: Int
        get() = option("maxFailures", 5, listOf(3, 5))
        set(v) = save("maxFailures", v)
    companion object {
        const val BLOCK = 0
        const val AUTO_HOME = 1
        const val SOFT_ONLY = 2
        const val FIXED_PIN = 3
    }
    init {
        val missing = Schedule.migrate(p.all, BuildConfig.TRIAL_MINUTES)
        if (missing.isNotEmpty()) {
            val edit = p.edit()
            for ((k, value) in missing) when (value) {
                is Int -> edit.putInt(k, value)
                is Boolean -> edit.putBoolean(k, value)
            }
            edit.apply()
        }
    }

    fun limit(key: String) = p.getInt(key, 90)
    fun setLimit(key: String, value: Int) = save(key, value)
    private fun date() = GuardLogic.date(Calendar.getInstance())
    fun holidayMode(day: String = date()): Int {
        val mode = p.getInt("holidayMode", 0)
        if (Schedule.holiday(mode, p.getString("holidayDate", null), day)) return mode
        if (mode != 0) setHoliday(0)
        return 0
    }
    fun setHoliday(mode: Int) {
        p.edit().putInt("holidayMode", mode).putString("holidayDate", if (mode == 1) date() else null).apply()
    }
    var manual: Boolean
        get() = p.getString("manualDate", null) == date()
        set(v) = p.edit().putString("manualDate", if (v) date() else null).apply()

    fun window(type: WindowType) = BlockWindow(type, p.getBoolean("$type.enabled", false),
        p.getInt("$type.start", type.start), p.getInt("$type.end", type.end),
        p.getBoolean("$type.skip", type == WindowType.STUDY))
    fun saveWindow(w: BlockWindow) {
        val key = w.type.name
        p.edit().putBoolean("$key.enabled", w.enabled).putInt("$key.start", w.start)
            .putInt("$key.end", w.end).putBoolean("$key.skip", w.skipHoliday).apply()
    }
    var sessionMinutes: Int
        get() = p.getInt("sessionMinutes", 0)
        set(v) { save("sessionMinutes", v); resetSession() }
    var restMinutes: Int
        get() = p.getInt("restMinutes", 5)
        set(v) = save("restMinutes", v)
    fun resetSession() {
        val edit = p.edit()
        for (id in kids.map { it.id } + null) for (key in listOf("sessionUsed", "lastViewed", "restUntil"))
            edit.remove(key + suffix(id))
        edit.apply()
    }
    fun restUntil(id: Int?) = if (sessionMinutes > 0) p.getLong("restUntil" + suffix(id), 0) else 0

    fun describe(kid: Kid): String {
        val rest = restUntil(kid.id) - System.currentTimeMillis()
        return if (rest > 0) minutesText(((rest + 59_999) / 60_000).toInt()).let { tr("Nghỉ mắt $it", "Eye break $it") }
            else usage(kid.id).left()
    }

    // Every child keeps separate counters. Without profiles the original keys stay in use.
    private fun suffix(id: Int?) = if (id == null) "" else ".k$id"
    private val counted: List<Int?> get() {
        val all = kids
        return if (all.isEmpty()) listOf(null) else all.map { it.id }.filter { it in Viewer.ids }
    }
    // Whose minutes are being spent. Eye breaks always stay with each child.
    private fun spending(now: Calendar = Calendar.getInstance()): List<Int?> =
        if (counted.size > 1 && sharedTime(now)) listOf(Kid.TOGETHER) else counted
    fun sharedTime(now: Calendar = Calendar.getInstance()) = kids.size > 1 && kidLimit(Kid.TOGETHER, dayOff(now)) != Kid.OWN_TIME
    // Everything with minutes of its own today.
    val budgets: List<Kid> get() = if (sharedTime()) kids + Kid(Kid.TOGETHER, tr("Xem chung", "Together")) else kids
    val kids: List<Kid> get() = p.getString("kids", null).orEmpty().split(',').mapNotNull { it.toIntOrNull() }
        .map { Kid(it, p.getString("kid.$it.name", null).orEmpty()) }
    val watching: String get() = kids.filter { it.id in Viewer.ids }.let {
        if (it.size > 1) tr("Xem chung", "Together") else it.firstOrNull()?.name.orEmpty()
    }

    // Not stored until saveKid, and an id is never reused, so old minutes cannot leak to a new child.
    fun newKid(): Kid {
        val names = kids.map { it.name }
        val name = (1..Kid.MAX + 1).map { tr("Bé $it", "Child $it") }.first { it !in names }
        return Kid(p.getInt("kidSeq", 0) + 1, name)
    }
    fun saveKid(kid: Kid, code: String? = null) {
        val ids = kids.map { it.id }
        val edit = p.edit().putString("kid.${kid.id}.name", kid.name)
        if (code != null) edit.putString("kid.${kid.id}.code", ParentPin.encode(code))
            .remove("failures.k${kid.id}").remove("until.k${kid.id}")
        if (kid.id !in ids) edit.putString("kids", (ids + kid.id).joinToString(",")).putInt("kidSeq", kid.id)
        edit.apply()
    }
    fun removeKid(id: Int) {
        val edit = p.edit().putString("kids", kids.map { it.id }.filter { it != id }.joinToString(","))
        p.all.keys.filter { it.startsWith("kid.$id.") || it.endsWith(".k$id") }.forEach { edit.remove(it) }
        edit.apply()
        Viewer.clear()
    }
    fun codeTaken(id: Int, code: String) = kids.any {
        it.id != id && ParentPin.matches(code, p.getString("kid.${it.id}.code", null))
    }
    private fun kidKey(id: Int, dayOff: Boolean) = "kid.$id." + if (dayOff) "weekend" else "weekday"
    private fun dayOff(now: Calendar) = holidayMode(GuardLogic.date(now)) != 0 || Schedule.weekend(now)
    fun kidLimit(id: Int, dayOff: Boolean) = p.getInt(kidKey(id, dayOff), if (id == Kid.TOGETHER) Kid.OWN_TIME else if (dayOff) 60 else 45)
    fun setKidLimit(id: Int, dayOff: Boolean, minutes: Int) = save(kidKey(id, dayOff), minutes)

    fun reason(now: Calendar, d: DayUsage): LockState? = if (Viewer.parent && kids.isNotEmpty()) null else Schedule.resolve(
        p.getString("manualDate", null) == d.date, WindowType.values().map(::window),
        Schedule.minute(now), d.holiday, d.expired && expiry != SOFT_ONLY,
        counted.maxOfOrNull(::restUntil) ?: 0, now.timeInMillis, counted.isEmpty())
    var showClock: Boolean
        get() = p.getBoolean("countdown", true)
        set(v) = p.edit().putBoolean("countdown", v).apply()
    var mode: Int
        get() = p.getInt("mode", 0).takeIf { it != FIXED_PIN || hasPin } ?: 0
        set(v) = p.edit().putInt("mode", v).apply()
    val hasPin get() = p.contains("pinHash")
    // Clock codes are HHmm, so only the fixed PIN is longer.
    val codeLength get() = if (mode == FIXED_PIN) ParentPin.LENGTH else 4
    fun setPin(pin: String) {
        p.edit().putString("pinHash", ParentPin.encode(pin)).putInt("mode", FIXED_PIN)
            .putInt("failures", 0).putLong("until", 0).apply()
    }
    var hideIcon: Boolean
        get() = p.getBoolean("hideIcon", false)
        set(v) = p.edit().putBoolean("hideIcon", v).apply()
    var lockSettings: Boolean
        get() = p.getBoolean("lockSettings", true)
        set(v) = p.edit().putBoolean("lockSettings", v).apply()
    var offsetMinutes: Int
        get() = p.getInt("offset", 0)
        set(v) = p.edit().putInt("offset", v.coerceIn(0, 1439)).apply()

    // What was on the TV when the guard first ran. Anything a child installs later follows the level for new apps.
    var knownApps: Set<String>?
        get() = p.getStringSet("knownApps", null)
        set(v) = p.edit().putStringSet("knownApps", v).apply()
    var newApps: AppLevel
        get() = AppLevel.values()[option("newApps", AppLevel.LIMITED.ordinal, AppLevel.values().indices.toList())]
        set(v) = save("newApps", v.ordinal)
    fun level(app: AppEntry): AppLevel {
        if (app.pkg in AppRules.protected) return AppLevel.FREE
        // TV updates can add system apps, so only downloaded ones count as new.
        val added = !app.system && knownApps?.contains(app.pkg) == false
        return AppLevel.values().getOrNull(p.getInt("level.${app.pkg}", -1)) ?: AppRules.level(app.pkg, added, newApps)
    }
    fun setLevel(app: AppEntry, level: AppLevel) {
        if (app.pkg !in AppRules.protected) save("level.${app.pkg}", level.ordinal)
    }

    // The usage that decides when the current viewers must stop. Parents have no limit.
    fun today(now: Calendar = Calendar.getInstance()): DayUsage = Schedule.tightest(spending(now).map { usage(it, now) })
        ?: GuardLogic.date(now).let { DayUsage(it, 0, 0, true, 0, holidayMode(it) != 0) }

    fun usage(id: Int?, now: Calendar = Calendar.getInstance()): DayUsage {
        val day = GuardLogic.date(now)
        val used = p.getLong("used.$day" + suffix(id), 0)
        val extra = p.getInt("bonus.$day" + suffix(id), 0)
        val holiday = holidayMode(day)
        val limit = if (id != null) kidLimit(id, dayOff(now))
            else Schedule.effective(now.get(Calendar.DAY_OF_WEEK), holiday, p.getString("holidayDate", null), day, ::limit)
        return DayUsage(day, used, extra, p.getBoolean("free.$day" + suffix(id), false) || limit == 0, limit, holiday != 0)
    }

    fun resetToday(confirmedDate: String, id: Int? = null): Boolean {
        // A confirmation opened yesterday must never erase the new day's counter.
        val key = (GuardLogic.resetKey(confirmedDate, date()) ?: return false) + suffix(id)
        p.edit().remove(key).apply()
        return true
    }

    fun addUsage(ms: Long, now: Calendar) {
        val edit = p.edit()
        for (id in counted) {
            val own = suffix(id)
            if (sessionMinutes > 0) {
                val wall = now.timeInMillis
                val rest = restMinutes * 60_000L
                val spent = if (wall - p.getLong("lastViewed$own", 0) >= rest) ms else p.getLong("sessionUsed$own", 0) + ms
                edit.putLong("lastViewed$own", wall)
                if (spent >= sessionMinutes * 60_000L) {
                    edit.putLong("restUntil$own", wall + rest).putLong("sessionUsed$own", 0)
                } else edit.putLong("sessionUsed$own", spent)
            }
        }
        for (id in spending(now)) {
            val own = suffix(id)
            GuardLogic.split(now, ms) { day, delta ->
                val key = "used.$day$own"
                edit.putLong(key, p.getLong(key, 0) + delta)
            }
        }
        edit.apply()
    }

    fun grant(minutes: Int, to: List<Int?> = spending()) {
        val edit = p.edit()
        for (id in to) {
            val d = usage(id)
            if (minutes < 0) edit.putBoolean("free.${d.date}" + suffix(id), true)
            else {
                val base = maxOf(d.bonusMinutes, ((d.usedMs + 59999) / 60000).toInt() - d.limit)
                edit.putInt("bonus.${d.date}" + suffix(id), base + minutes)
            }
        }
        edit.apply()
    }

    // Wrong guesses are counted per person, so a child cannot lock the parents' keypad.
    fun failures(id: Int? = null) = p.getInt("failures" + suffix(id), 0)
    fun lockedSeconds(id: Int? = null): Int {
        val left = p.getLong("until" + suffix(id), 0) - clock()
        return if (left in 1..30_000) ((left + 999) / 1000).toInt() else 0
    }
    // Checks a parents' code without counting mistakes. A code from the authenticator app is used up here.
    fun parentCode(pin: String): Boolean {
        if (mode != FIXED_PIN) return GuardLogic.valid(pin, Calendar.getInstance(), mode, offsetMinutes, graceSeconds)
        if (ParentPin.matches(pin, p.getString("pinHash", null))) return true
        val step = phoneSecret?.let { Totp.match(it, pin, System.currentTimeMillis(), p.getLong("phoneCodeUsed", 0)) } ?: return false
        p.edit().putLong("phoneCodeUsed", step).apply()
        return true
    }
    var phoneSecret: String?
        get() = p.getString("phoneCode", null)
        set(v) = p.edit().putString("phoneCode", v).remove("phoneCodeUsed").apply()
    val phoneCodes get() = mode == FIXED_PIN && phoneSecret != null
    // Changes whenever the parents' code does.
    val parentStamp get() = "$mode ${p.getString("pinHash", null)} $phoneSecret"
    var remote: Boolean
        get() = p.getBoolean("remote", false)
        set(v) = p.edit().putBoolean("remote", v).apply()

    fun verify(pin: String, id: Int? = null): Boolean {
        if (lockedSeconds(id) > 0) return false
        val ok = if (id != null) ParentPin.matches(pin, p.getString("kid.$id.code", null)) else parentCode(pin)
        val next = GuardLogic.afterAttempt(failures(id), ok, maxFailures, clock())
        p.edit().putInt("failures" + suffix(id), next.failures).putLong("until" + suffix(id), next.until).apply()
        return ok
    }

    // One code entered for children watching together: the parents' code answers for all of them, a child's
    // code only for that child. A child's code must not reset the count of wrong tries at the parents' code.
    fun confirm(code: String, turn: List<Kid>): List<Kid> {
        if (lockedSeconds() > 0) return emptyList()
        if (code.length == Kid.CODE_LENGTH)
            turn.firstOrNull { ParentPin.matches(code, p.getString("kid.${it.id}.code", null)) }?.let { return listOf(it) }
        return if (verify(code)) turn else emptyList()
    }
}
