package com.tuytcoi.tv

import android.content.Context
import android.view.View
import android.widget.*

// The home page of the app once children have their own profiles.
class KidsDashboard(ctx: Context, private val store: Store, started: Boolean, settings: () -> Unit, home: () -> Unit) {
    val page = Page(ctx, "")
    private val rows = mutableMapOf<Int, Pair<TextView, View>>()
    private val refresh = object : Runnable {
        override fun run() {
            for ((id, row) in rows) {
                val day = store.usage(id)
                val (left, fill) = row
                val text = day.left()
                if (left.text != text) left.text = text
                val percent = if (day.free) 100f else day.copyForScreen().remainingPercent.toFloat()
                val size = fill.layoutParams as LinearLayout.LayoutParams
                if (size.weight != percent) fill.layoutParams = size.apply { weight = percent }
            }
            page.root.postDelayed(this, 1000)
        }
    }

    init {
        val active = started && !store.manual
        page.status.text = if (active) tr("Đang hoạt động • Theo dõi từng bé", "Active • Tracking each child")
            else tr("Tạm dừng • Theo dõi từng bé", "Paused • Tracking each child")
        page.status.symbol(R.drawable.status_green, 10, if (active) 0xff54dc91.toInt() else GOLD)
        val col = page.column()
        col.pill(tr("GIỜ XEM HÔM NAY CỦA CÁC BÉ", "TODAY'S TIME FOR EACH CHILD"), false)
        for (kid in store.budgets) {
            val line = LinearLayout(ctx)
            col.addView(line, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(11) })
            line.label(kid.name, 18, -1, bold = true).layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            val left = line.label("", 16, GOLD, bold = true).apply { layoutParams = LinearLayout.LayoutParams(-2, -2) }
            val track = LinearLayout(ctx).apply {
                setBackgroundResource(R.drawable.bar_track)
                setPadding(ctx.dp(2), ctx.dp(2), ctx.dp(2), ctx.dp(2))
                weightSum = 100f
            }
            val fill = View(ctx).apply { setBackgroundResource(R.drawable.time_fill) }
            track.addView(fill, LinearLayout.LayoutParams(0, -1, 100f))
            col.addView(track, LinearLayout.LayoutParams(-1, ctx.dp(11)).apply { topMargin = ctx.dp(5) })
            rows[kid.id] = left to fill
        }
        col.button(tr("Về màn hình chính", "Go to Home"), true, 41, home).apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = ctx.dp(18)
        }.actionIcon(R.drawable.ic_home)
        col.button(tr("Cài đặt (Bố mẹ)", "Settings (Parents)"), height = 41, click = settings).actionIcon(R.drawable.ic_parent)
        col.footer()
        page.art()
        page.root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { refresh.run() }
            override fun onViewDetachedFromWindow(v: View) { v.removeCallbacks(refresh) }
        })
    }
}
