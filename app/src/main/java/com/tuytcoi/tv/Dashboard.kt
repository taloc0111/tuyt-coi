package com.tuytcoi.tv

import android.content.Context
import android.view.View
import android.widget.*
import java.util.Calendar

class Dashboard(ctx: Context, private val store: Store, private val started: Boolean,
                settings: () -> Unit, home: () -> Unit) {
    val page = Page(ctx, "")
    private val counter: TextView
    private val caption: TextView
    private val line: TextView
    private val watched: TextView
    private val note: TextView
    private val bar: LinearLayout.LayoutParams
    private val fill: View
    private var previous: DayUsage? = null
    private val tip = if (store.messageIndex == Reminders.RANDOM)
        store.nextReminder(ReminderPlace.DASHBOARD) else null
    private val refresh = object : Runnable {
        override fun run() {
            val now = Calendar.getInstance()
            val d = store.today(now)
            if (d != previous) {
                val active = started && !store.manual
                val status = if (active) tr("Đang hoạt động • Theo dõi giờ xem", "Active • Tracking watch time") else tr("Tạm dừng • Theo dõi giờ xem", "Paused • Tracking watch time")
                page.status.text = if (d.holiday) tr("$status · Ngày lễ", "$status · Holiday") else status
                page.status.symbol(R.drawable.status_green, 10, if (active) 0xff54dc91.toInt() else GOLD)
                val text = d.copyForScreen(tip = tip)
                counter.textSize = if (d.free) 39f else 51f
                counter.text = text.counter
                caption.text = text.caption
                line.text = text.limitLine
                watched.text = text.watched
                note.text = text.reminder
                bar.weight = text.remainingPercent.toFloat()
                fill.layoutParams = bar
                previous = d
            }
            page.root.postDelayed(this, 1000)
        }
    }

    init {
        val col = page.column()
        col.pill(tr("HẠN MỨC XEM HÔM NAY", "TODAY'S WATCH LIMIT"), false)
        counter = col.label("", 51, 0xfffff7e0.toInt(), 4, true).apply {
            setShadowLayer(ctx.dp(8).toFloat(), 0f, 0f, 0x99ffca60.toInt())
        }
        col.label(tr("Thời gian còn lại để xem", "Watch time left"), 14)
        val track = LinearLayout(ctx).apply {
            setBackgroundResource(R.drawable.bar_track)
            setPadding(ctx.dp(3),ctx.dp(3),ctx.dp(3),ctx.dp(3))
            weightSum = 100f
        }
        fill = View(ctx).apply { setBackgroundResource(R.drawable.time_fill) }
        bar = LinearLayout.LayoutParams(0,-1,100f)
        track.addView(fill, bar)
        col.addView(track, LinearLayout.LayoutParams(-1, ctx.dp(15)).apply { topMargin = ctx.dp(9) })
        caption = col.label("", 12, SOFT, 4)
        var first: TextView? = null
        var second: TextView? = null
        col.card {
            first = label("", 13, -1).apply { symbol(R.drawable.ic_clock, 15, SOFT) }
            second = label("", 13, -1, 5).apply { symbol(R.drawable.ic_tv, 15, SOFT) }
        }
        line = requireNotNull(first)
        watched = requireNotNull(second)
        note = col.coachNote("")
        col.button(tr("Về màn hình chính", "Go to Home"), true, 41, home).actionIcon(R.drawable.ic_home)
        col.button(tr("Cài đặt (Bố mẹ)", "Settings (Parents)"), height = 41, click = settings).actionIcon(R.drawable.ic_parent)
        col.footer()
        page.art()
        page.root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { refresh.run() }
            override fun onViewDetachedFromWindow(v: View) { v.removeCallbacks(refresh) }
        })
    }
}
