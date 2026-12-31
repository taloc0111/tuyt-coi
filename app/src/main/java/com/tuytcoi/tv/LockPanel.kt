package com.tuytcoi.tv

import android.os.SystemClock
import android.view.*
import android.widget.*

@android.annotation.SuppressLint("ViewConstructor")
class LockPanel(private val host: LockActivity, private val store: Store, val reason: LockState) : FrameLayout(host) {
    private var breakNote: TextView? = null
    private val dailyNote = if (reason.reason == LockReason.DAILY_LIMIT) store.nextCoachNote() else null
    private val choosing = reason.reason == LockReason.CHOOSE_VIEWER
    private val kids = store.kids
    private var choices = emptyList<String>()
    private var pad: PinPad? = null
    private var atStart = true
    private var countdown: TextView? = null
    private val canLockScreen = Access(host).active

    init { start() }

    private fun start() = if (choosing) chooser() else locked()

    fun showCountdown(timer: LockTimer?, elapsed: Long) {
        val label = countdown ?: return
        label.visibility = if (timer == null) GONE else VISIBLE
        if (timer == null) return
        val seconds = timer.secondsLeft(elapsed)
        label.text = if (timer.action == LockAction.SLEEP && canLockScreen) tr("$seconds giây nữa sẽ khóa màn hình", "Screen locks in ${seconds}s")
            else tr("$seconds giây nữa sẽ chuyển về màn hình chính", "Going to Home in ${seconds}s")
    }

    private fun show(page: Page, initial: Boolean = false) {
        atStart = initial
        val bar = page.status.parent as LinearLayout
        countdown = bar.label("", 15, GOLD, bold = true).apply {
            layoutParams.width = LayoutParams.WRAP_CONTENT
            symbol(R.drawable.ic_clock, 16, GOLD)
            setPadding(context.dp(18), 0, 0, 0)
        }
        showCountdown(host.timer, SystemClock.elapsedRealtime())
        removeAllViews()
        addView(page.root, -1, -1)
        if (findFocus() == null) page.root.requestFocus()
    }

    // --- choosing who watches

    private fun resting(kid: Kid) = store.restUntil(kid.id) - System.currentTimeMillis()
    private fun left(id: Int) = !store.usage(id).let { it.expired && store.expiry != Store.SOFT_ONLY }
    private fun ready(kid: Kid) = resting(kid) <= 0 && left(kid.id)
    private fun describe(kid: Kid) = "${kid.name}   ·   ${store.describe(kid)}"

    private fun chooser() {
        pad = null
        val text = reason.copyForScreen(0)
        val page = Page(context, text.status)
        page.column(.95f).apply {
            pill(text.pill, true)
            label(text.title, 32, 0xffffe8b0.toInt(), 13, true)
            label(text.note, 16, top = 12)
        }
        val budgets = store.budgets
        choices = budgets.map(::describe)
        val free = kids.filter(::ready)
        page.column(1.05f).apply {
            var focused = false
            fun entry(name: String, enabled: Boolean = true, click: () -> Unit) {
                button(name, enabled && !focused, 45, click).apply {
                    isEnabled = enabled
                    isFocusable = enabled
                    alpha = if (enabled) 1f else .5f
                }
                focused = focused || enabled
            }
            kids.forEachIndexed { i, kid -> entry(choices[i], kid in free) { ask(listOf(kid)) } }
            // With minutes of its own, a child whose own time is over may still join.
            val shared = budgets.size > kids.size
            val group = if (shared) kids.filter { resting(it) <= 0 } else free
            if (shared) entry(choices.last(), group.size > 1 && left(Kid.TOGETHER)) { together(group) }
            else if (group.size > 1) entry(tr("Xem chung", "Watch together") + "   ·   " + group.joinToString(", ") { it.name }) { together(group) }
            entry(tr("Bố mẹ", "Parents")) { parents() }
            entry(tr("Về màn hình chính", "Go to Home")) { host.goHome() }
        }
        show(page, true)
    }

    private fun together(free: List<Kid>) {
        val shared = store.sharedTime()
        if (free.size == 2) return ask(free)
        val chosen = free.toMutableList()
        val page = Page(context, tr("Xem chung", "Watch together"))
        page.column(.95f).apply {
            title(tr("Ai xem chung?", "Who is watching?"))
            label(tr("Bỏ chọn bé nào không xem.", "Leave out anyone who is not watching."), top = 12)
            label(if (shared) tr("Dùng số phút xem chung, không trừ giờ riêng của bé nào.", "This uses the shared minutes, not anyone's own time.")
                else tr("Trừ vào giờ của từng bé được chọn. Bé nào hết giờ trước thì cả nhóm dừng.", "This uses the time of each child chosen. Everyone stops when the first one runs out."), top = 10)
        }
        page.column(1.05f).apply {
            val names = mutableListOf<Button>()
            var go: Button? = null
            fun update() {
                free.forEachIndexed { i, kid ->
                    val on = kid in chosen
                    names[i].text = if (on) "✓   ${if (shared) kid.name else describe(kid)}" else "–   ${kid.name}   ·   " + tr("Không xem", "Not watching")
                    names[i].alpha = if (on) 1f else .6f
                }
                val enough = chosen.size > 1
                go?.isEnabled = enough
                go?.isFocusable = enough
                go?.alpha = if (enough) 1f else .5f
            }
            for (kid in free) names += button("", height = 45) {
                if (!chosen.remove(kid)) chosen += kid
                update()
            }
            go = button(tr("Tiếp tục", "Continue"), true) { ask(free.filter(chosen::contains)) }
            update()
        }
        show(page)
    }

    // Watching together spends everyone's time, so it needs the parents or every child in the group.
    private fun ask(turn: List<Kid>) {
        val start: () -> Unit = {
            host.authenticated()
            Viewer.watch(turn)
            host.finish()
        }
        host.enterPin()
        enter(if (turn.size == 1) PinPad(context, store, kid = turn[0], success = start)
            else PinPad(context, store, group = turn, purpose = tr("Xem chung", "Watch together") + " · " + turn.joinToString(", ") { it.name }, success = start))
    }

    private fun enter(pin: PinPad) {
        pad = pin
        show(pin.page)
    }

    private fun parents() {
        host.enterPin()
        enter(PinPad(context, store, purpose = reason.copyForScreen(0).status) {
            host.authenticated()
            grants()
        })
    }

    // --- locked

    private fun locked() {
        pad = null
        val text = reason.copyForScreen(System.currentTimeMillis(), dailyNote)
        val personal = reason.reason == LockReason.DAILY_LIMIT || reason.reason == LockReason.SESSION_BREAK
        val names = if (personal) store.watching else ""
        val page = Page(context, if (names.isEmpty()) text.status else "${text.status} • $names")
        page.status.apply {
            setTextColor(0xffff9b79.toInt())
            symbol(R.drawable.status_orange, 11, 0xffff926b.toInt())
        }
        page.column(1.08f).apply {
            pill(text.pill, true)
            label(text.title, if (reason.reason == LockReason.SESSION_BREAK) 27 else 30,
                0xffffe8b0.toInt(), 13, true)
            breakNote = coachNote(text.note, true)
            button(tr("Về màn hình chính", "Go to Home"), true, 52) { host.goHome() }.actionIcon(R.drawable.ic_home)
            if (personal && kids.size > 1) button(tr("Đổi người xem", "Switch viewer"), height = 48) {
                Viewer.clear()
                host.recheck()
            }.actionIcon(R.drawable.nav_kids)
            button(tr("Mở khóa (Bố mẹ)", "Unlock (Parents)"), height = 54) { parents() }.actionIcon(R.drawable.ic_lock)
        }
        page.art(true)
        page.root.label(tr("▲▼  Chọn  ·  OK  Xác nhận", "▲▼  Select  ·  OK  Confirm"), 14).setPadding(context.dp(48), 0, 0, context.dp(22))
        show(page, true)
    }

    // Called every second while the first page is showing.
    fun refresh() {
        if (!atStart) return
        if (choosing && store.budgets.map(::describe) != choices) chooser()
        if (reason.reason == LockReason.SESSION_BREAK)
            breakNote?.text = reason.copyForScreen(System.currentTimeMillis()).note
    }

    // --- after the parents' PIN

    private fun grants() {
        pad = null
        val page = Page(context, tr("Dành cho bố mẹ", "For parents"))
        page.column().apply {
            title(if (reason.reason == LockReason.DAILY_LIMIT) tr("Cho xem thêm", "Allow more time") else tr("Quản lý thời gian", "Manage time"))
            label(when (reason.reason) {
                LockReason.BLOCKED_WINDOW -> tr("Vào Cài đặt để thay đổi khung giờ cấm xem.", "Open Settings to change the no-watching hours.")
                LockReason.MANUAL_LOCK -> tr("Bố mẹ đang tạm khóa hôm nay.", "Watching is paused for today.")
                LockReason.SESSION_BREAK -> tr("Con đang trong thời gian nghỉ mắt.", "An eye break is in progress.")
                LockReason.DAILY_LIMIT -> tr("Thời gian thêm chỉ có hiệu lực đến hết hôm nay.", "Extra time is valid for today only.")
                LockReason.CHOOSE_VIEWER -> tr("Bố mẹ xem thì không trừ giờ của bé nào.", "When parents watch, no child loses time.")
            }, top = 12)
            if (reason.reason == LockReason.DAILY_LIMIT && kids.isNotEmpty()) label(store.watching, 19, GOLD, 14, true)
        }
        page.column().apply {
            if (kids.isNotEmpty()) button(tr("Bố mẹ xem · Không tính giờ", "Parents watch · Not counted"), choosing) {
                Viewer.watchAsParent()
                host.finish()
            }
            if (choosing) for (kid in store.budgets) button(tr("Cho ${kid.name} thêm giờ", "More time for ${kid.name}"), height = 45) { moreTime(kid) }
            if (reason.reason == LockReason.MANUAL_LOCK) button(tr("Bỏ tạm khóa", "Remove the pause"), true) {
                store.manual = false
                host.finish()
            }
            if (reason.reason == LockReason.SESSION_BREAK) button(tr("Kết thúc nghỉ mắt", "End the eye break"), true) {
                store.resetSession()
                host.finish()
            }
            if (reason.reason == LockReason.DAILY_LIMIT) amounts { store.grant(it); host.finish() }
            button(tr("Vào Cài đặt", "Open Settings"), reason.reason == LockReason.BLOCKED_WINDOW) {
                MainActivity.openSettings(context)
                host.finish()
            }
        }
        show(page)
    }

    private fun LinearLayout.amounts(grant: (Int) -> Unit) {
        for (n in listOf(15, 30, 60, -1)) button(if (n < 0) tr("Cho xem tự do hôm nay", "No limit today")
            else tr("+$n phút", "+$n min"), n == 15) { grant(n) }
    }

    private fun moreTime(kid: Kid) {
        val page = Page(context, tr("Dành cho bố mẹ", "For parents"))
        page.column().apply {
            title(kid.name)
            label(describe(kid), 19, GOLD, 12, true)
            label(tr("Thời gian thêm chỉ có hiệu lực đến hết hôm nay.", "Extra time is valid for today only."), top = 12)
        }
        page.column().apply {
            amounts {
                store.grant(it, listOf(kid.id))
                chooser()
            }
        }
        show(page)
    }

    fun back() {
        if (!atStart) start()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == KeyEvent.ACTION_UP) back()
            return true
        }
        if (pad?.onKey(event) == true) return true
        return super.dispatchKeyEvent(event)
    }
}
