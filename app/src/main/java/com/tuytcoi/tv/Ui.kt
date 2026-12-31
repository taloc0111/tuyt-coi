package com.tuytcoi.tv

import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.*
import android.widget.*

const val MINT = 0xff70edcb.toInt()
const val SOFT = 0xffbdd5df.toInt()
const val GOLD = 0xfff3d37a.toInt()
const val INK = 0xff092533.toInt()
fun Context.dp(n: Int) = (resources.displayMetrics.density * n + 0.5f).toInt()

class Page(val ctx: Context, badge: String) {
    val root = LayoutInflater.from(ctx).inflate(R.layout.page, FrameLayout(ctx), false) as LinearLayout
    val status = root.findViewById<TextView>(R.id.status).apply { text = badge }
    init {
        val name = ctx.getString(R.string.app_name)
        root.findViewById<TextView>(R.id.brand).text = SpannableString(name + tr(" • Giờ xem TV cho bé", " • TV time for kids")).apply {
            setSpan(ForegroundColorSpan(GOLD), name.length, length, 0)
        }
    }
    private val body = root.findViewById<LinearLayout>(R.id.body)
    fun column(weight: Float = 1f): LinearLayout {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dp(8), 0, ctx.dp(8), 0)
        }
        body.addView(col, LinearLayout.LayoutParams(0, -2, weight))
        return col
    }
    fun art(lock: Boolean = false) {
        val frame = FrameLayout(ctx)
        val size = minOf(ctx.resources.displayMetrics.widthPixels * 41 / 100, ctx.resources.displayMetrics.heightPixels * 77 / 100)
        fun layer(drawable: Int, percent: Int) {
            val side = size * percent / 100
            frame.addView(ImageView(ctx).apply { setImageResource(drawable) },
                FrameLayout.LayoutParams(side, side, Gravity.CENTER))
        }
        layer(R.drawable.shine, 106)
        layer(R.drawable.outer_ring, 88)
        layer(R.drawable.ring, 83)
        layer(if (lock) R.drawable.rooster_clock else R.drawable.rooster_ball, 80)
        layer(R.drawable.gold_stars, 100)
        body.addView(frame, LinearLayout.LayoutParams(0, -1, .87f))
    }
}

fun LinearLayout.label(s: String, sp: Int = 17, color: Int = SOFT, top: Int = 0, bold: Boolean = false): TextView {
    val v = TextView(context).apply {
        text = s
        includeFontPadding = false
        textSize = sp.toFloat()
        setTextColor(color)
        setPadding(0, context.dp(top), 0, 0)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    addView(v, -1, -2)
    return v
}
fun LinearLayout.title(s: String) = label(s, 34, -1, 6, true)
fun LinearLayout.button(s: String, focus: Boolean = false, height: Int = 49, click: () -> Unit): Button {
    val v = Button(context).apply {
        text = s
        isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        isFocusable = true
        isFocusableInTouchMode = true
        textSize = 17f
        stateListAnimator = null
        minWidth = 0
        minHeight = 0
        setBackgroundResource(R.drawable.action)
        setTextColor(context.getColorStateList(R.color.action_text))
        setPadding(context.dp(10), 0, context.dp(10), 0)
        setOnClickListener { click() }
    }
    val row = orientation == LinearLayout.HORIZONTAL
    addView(v, LinearLayout.LayoutParams(if (row) 0 else -1, context.dp(height), if (row) 1f else 0f).apply {
        setMargins(if (row) context.dp(4) else 0, context.dp(8), if (row) context.dp(4) else 0, 0)
    })
    if (focus) v.requestFocus()
    return v
}

fun TextView.symbol(drawable: Int, size: Int, color: Int) {
    val icon = context.getDrawable(drawable)!!.mutate()
    icon.setBounds(0, 0, context.dp(size), context.dp(size))
    icon.setTint(color)
    setCompoundDrawables(icon, null, null, null)
    compoundDrawablePadding = context.dp(5)
    gravity = Gravity.CENTER_VERTICAL
}

fun LinearLayout.pill(name: String, accent: Boolean) {
    label(name, if (accent) 13 else 12, if (accent) INK else MINT, bold = true).apply {
        setBackgroundResource(if (accent) R.drawable.accent_pill else R.drawable.pill)
        layoutParams.width = -2
        if (!accent) symbol(R.drawable.ic_clock, 14, MINT)
        setPadding(context.dp(11), context.dp(5), context.dp(11), context.dp(5))
    }
}

fun LinearLayout.card(content: LinearLayout.() -> Unit) {
    val view = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.info_card)
        setPadding(context.dp(13), context.dp(9), context.dp(13), context.dp(9))
        content()
    }
    addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(10) })
}

fun LinearLayout.coachNote(note: String, large: Boolean = false): TextView {
    lateinit var copy: TextView
    card {
        label(tr("GÀ TRỐNG NHẮC CON:", "COACH ROOSTER SAYS:"), if (large) 15 else 12,
            GOLD, bold = true).symbol(R.drawable.ic_whistle, if (large) 18 else 15, GOLD)
        copy = label(note, if (large) 16 else 13, -1, if (large) 6 else 4)
    }
    return copy
}

fun Button.actionIcon(res: Int) {
    setCompoundDrawablesRelativeWithIntrinsicBounds(res, 0, 0, 0)
    compoundDrawableTintList = context.getColorStateList(R.color.action_text)
    setPadding(context.dp(14), 0, context.dp(35), 0)
}

fun LinearLayout.footer() = label(tr("▲▼  Chọn  ·  OK  Xác nhận", "▲▼  Select  ·  OK  Confirm"), 13, SOFT, 9).apply { gravity = Gravity.CENTER }
