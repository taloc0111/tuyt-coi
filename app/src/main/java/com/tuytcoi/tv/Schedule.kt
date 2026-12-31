package com.tuytcoi.tv

import java.util.Calendar
import java.util.Locale

enum class LockReason { MANUAL_LOCK, BLOCKED_WINDOW, CHOOSE_VIEWER, DAILY_LIMIT, SESSION_BREAK }

enum class WindowType(private val vi: String, private val en: String, val start: Int, val end: Int) {
    BED("Giờ đi ngủ", "Bedtime", 21 * 60, 7 * 60),
    NOON("Nghỉ trưa", "Nap time", 12 * 60, 13 * 60 + 30),
    STUDY("Giờ học tối", "Homework time", 19 * 60, 20 * 60 + 30);

    val label get() = tr(vi, en)
}

data class BlockWindow(val type: WindowType, val enabled: Boolean = false,
    val start: Int = type.start, val end: Int = type.end,
    val skipHoliday: Boolean = type == WindowType.STUDY) {
    fun active(minute: Int, holiday: Boolean): Boolean {
        if (!enabled || (holiday && skipHoliday) || start == end) return false
        return if (start < end) minute in start until end else minute >= start || minute < end
    }
}

data class LockState(val reason: LockReason, val window: BlockWindow? = null, val breakUntil: Long = 0)
data class DayUsage(val date: String, val usedMs: Long, val bonusMinutes: Int,
    val free: Boolean, val limit: Int, val holiday: Boolean) {
    val total get() = limit + bonusMinutes
    val remainingMs get() = GuardLogic.remaining(limit, bonusMinutes, usedMs)
    val expired get() = !free && remainingMs == 0L
}

object Schedule {
    val days = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
        Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)
    val limits = (0..360 step 15).toList()
    val modes get() = listOf(tr("Tắt", "Off"), tr("Chỉ hôm nay", "Today only"), tr("Bật dài ngày", "Until turned off"))
    private val priority = listOf(WindowType.BED, WindowType.STUDY, WindowType.NOON)

    fun minute(c: Calendar) = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    fun weekend(c: Calendar) = c.get(Calendar.DAY_OF_WEEK) in listOf(Calendar.SATURDAY, Calendar.SUNDAY)
    // Watching together stops when the first child runs out.
    fun tightest(all: List<DayUsage>): DayUsage? = all.filter { !it.free }.minByOrNull { it.remainingMs } ?: all.firstOrNull()
    fun time(min: Int) = String.format(Locale.US, "%02d:%02d", min / 60, min % 60)
    fun dayKey(day: Int) = "schedule.day.$day"
    fun holiday(mode: Int, saved: String?, day: String) = mode == 2 || (mode == 1 && saved == day)
    fun effective(day: Int, mode: Int, saved: String?, date: String, read: (String) -> Int): Int =
        read(if (holiday(mode, saved, date)) "schedule.holiday" else dayKey(day))

    fun migrate(old: Map<String, *>, fallback: Int): Map<String, Any> {
        val values = mutableMapOf<String, Any>()
        fun number(keys: List<String>, default: Int) = keys.firstNotNullOfOrNull {
            (old[it] as? Number)?.toInt()
        } ?: default
        fun seed(key: String, value: Any) { if (key !in old) values[key] = value }
        val common = number(listOf("limit"), fallback)
        fun limit(keys: List<String>): Int {
            val minutes = number(keys, common)
            return if (minutes <= 0) 0 else ((minutes.coerceAtMost(360) + 14) / 15) * 15
        }
        val weekday = limit(listOf("weekdayLimitMinutes", "weekdayLimit", "weekday_limit", "limitWeekday", "limit_weekday"))
        val weekend = limit(listOf("weekendLimitMinutes", "weekendLimit", "weekend_limit", "limitWeekend", "limit_weekend"))
        for (d in days) seed(dayKey(d), if (d == Calendar.SUNDAY || d == Calendar.SATURDAY) weekend else weekday)
        seed("schedule.holiday", number(listOf(dayKey(Calendar.SUNDAY)), weekend))
        seed("BED.enabled", old["bedtimeEnabled"] as? Boolean ?: old["bedtime_enabled"] as? Boolean ?: false)
        seed("BED.start", number(listOf("bedtimeStartMinutes", "bedtimeStart", "bedtime_start"), WindowType.BED.start))
        seed("BED.end", number(listOf("bedtimeEndMinutes", "bedtimeEnd", "bedtime_end"), WindowType.BED.end))
        return values
    }

    fun resolve(manual: Boolean, windows: List<BlockWindow>, minute: Int, holiday: Boolean,
                expired: Boolean, restUntil: Long, now: Long, choose: Boolean = false): LockState? {
        if (manual) return LockState(LockReason.MANUAL_LOCK)
        for (type in priority) {
            val hit = windows.firstOrNull { it.type == type && it.active(minute, holiday) }
            if (hit != null) return LockState(LockReason.BLOCKED_WINDOW, hit)
        }
        if (choose) return LockState(LockReason.CHOOSE_VIEWER)
        if (expired) return LockState(LockReason.DAILY_LIMIT)
        if (restUntil > now) return LockState(LockReason.SESSION_BREAK, breakUntil = restUntil)
        return null
    }
}

data class LockCopy(val status: String, val pill: String, val title: String, val note: String)

fun LockState.copyForScreen(now: Long, coachNote: String? = null): LockCopy {
    val prefix = tr("LỆNH NHẮC • ", "REMINDER • ")
    return when (reason) {
        LockReason.DAILY_LIMIT -> LockCopy(tr("Đã khóa • Hết giờ xem", "Locked • Time is up"), prefix + tr("HẾT GIỜ", "TIME IS UP"),
            tr("Tuýt còi! Hết giờ rồi con ơi!", "Tweet! Time is up, buddy!"), coachNote ?: Reminders.coachNotes.first())
        LockReason.BLOCKED_WINDOW -> {
            val w = requireNotNull(window)
            val label = w.type.label
            LockCopy(tr("Đã khóa • $label", "Locked • $label"), prefix + label.uppercase(Locale.ROOT),
                tr("Tuýt còi! Đang giờ cấm xem!", "Tweet! No watching right now!"),
                tr("Đang trong khung giờ cấm: $label (${Schedule.time(w.start)}–${Schedule.time(w.end)}). Con ngoan ngoãn tắt TV nhé!", "No watching during this time: $label (${Schedule.time(w.start)}–${Schedule.time(w.end)}). Please turn off the TV!"))
        }
        LockReason.CHOOSE_VIEWER -> LockCopy(tr("Chọn người xem", "Choose who watches"), tr("GIỜ XEM RIÊNG TỪNG BÉ", "A TURN FOR EACH CHILD"),
            tr("Ai đang xem?", "Who is watching?"),
            tr("Chọn tên của con rồi nhập mã riêng.\nVề màn hình chính là hết lượt, giờ còn lại vẫn được giữ.",
                "Pick your name, then enter your own code.\nGoing Home ends your turn and keeps the time you have left."))
        LockReason.MANUAL_LOCK -> LockCopy(tr("Đã khóa • Bố mẹ tạm khóa", "Locked • Paused by parents"), prefix + tr("TẠM KHÓA", "PAUSED"),
            tr("Tuýt còi! Tạm nghỉ xem nhé!", "Tweet! Let's take a break!"), tr("Bố mẹ đã tạm khóa giờ xem hôm nay. Con cùng cả nhà nghỉ ngơi nhé!", "Your parents have paused watching for today. Enjoy some family time!"))
        LockReason.SESSION_BREAK -> LockCopy(tr("Tạm nghỉ • Mắt cần nghỉ", "Break • Rest your eyes"), prefix + tr("NGHỈ MẮT", "EYE BREAK"),
            tr("Tuýt còi! Cho mắt nghỉ chút nhé!", "Tweet! Give your eyes a rest!"),
            tr("Con nhìn ra xa và thư giãn đôi mắt nhé!\nThời gian nghỉ còn lại: ", "Look far away and relax your eyes!\nBreak time left: ") + duration((breakUntil - now).coerceAtLeast(0)))
    }
}

fun DayUsage.left(): String = when {
    free -> tr("Không giới hạn", "No limit")
    expired -> tr("Đã hết giờ", "Time is up")
    else -> minutesText(((remainingMs + 59_999) / 60_000).toInt()).let { tr("Còn $it", "$it left") }
}

data class DashboardCopy(val counter: String, val remainingPercent: Int, val caption: String,
    val limitLine: String, val watched: String, val reminder: String)

fun DayUsage.copyForScreen(watching: Boolean = false, tip: String? = null): DashboardCopy {
    val seconds = (remainingMs + 999) / 1000
    val counter = if (free) tr("Không giới hạn", "No limit") else String.format(Locale.US, "%02d:%02d:%02d",
        seconds / 3600, seconds / 60 % 60, seconds % 60)
    val spent = usedMs / 60_000
    val percent = if (free) 0 else if (total == 0) 100 else
        ((100 * usedMs) / (total * 60_000L)).coerceIn(0, 100).toInt()
    val caption = (if (free) tr("Không giới hạn", "No limit") else tr("${100 - percent}% còn lại", "${100 - percent}% left")) +
        (if (spent == 0L) tr(" · Chưa dùng phút nào", " · Nothing watched yet") else tr(" · Đã xem $spent phút", " · Watched $spent min"))
    val line = tr("Hạn mức hôm nay: ", "Today's limit: ") + (if (free) tr("Không giới hạn", "No limit") else if (limit < 60) minutesText(limit) else tr("${minutesText(limit)} ($limit phút)", "${minutesText(limit)} ($limit min)")) +
        (if (bonusMinutes > 0) tr(" +${bonusMinutes}p", " +$bonusMinutes min") else "") + if (holiday) tr(" · Ngày lễ", " · Holiday") else ""
    val phase = when { expired -> tr("Đã hết giờ", "Time is up"); watching || usedMs > 0 -> tr("Đang xem", "Watching"); else -> tr("Sẵn sàng!", "Ready!") }
    val watched = tr("Đã xem hôm nay: ${spent.toString().padStart(2,'0')} phút ($percent%) · $phase", "Watched today: ${spent.toString().padStart(2,'0')} min ($percent%) · $phase")
    val intro = if (free) tr("Hôm nay con không giới hạn giờ xem.", "You have no limit today.") else
        tr("Hôm nay con có ${minutesText(total)} để xem.", "You have ${minutesText(total)} to watch today.")
    val advice = tip ?: tr("Hãy xem những điều bổ ích, ngồi xa màn hình và nhớ cho mắt nghỉ ngơi nhé!", "Pick something good, sit back from the screen and remember to rest your eyes!")
    return DashboardCopy(counter, 100 - percent, caption, line, watched, "$intro $advice")
}
