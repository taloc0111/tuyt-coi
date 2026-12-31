package com.tuytcoi.tv

import android.content.Context
import android.os.*
import android.view.*
import android.widget.*

class PinPad(ctx: Context, private val store: Store, detail: String? = null,
             private val creating: Boolean = false, private val kid: Kid? = null, private val group: List<Kid> = emptyList(), purpose: String = "",
             private val check: ((String) -> Boolean)? = null, private val success: () -> Unit) {
    val page = Page(ctx, "")
    private val dots = mutableListOf<TextView>()
    private val heading: TextView
    private val message: TextView
    private var pin = ""
    private var first: String? = null
    private val length = when {
        kid != null -> Kid.CODE_LENGTH
        creating || check != null -> ParentPin.LENGTH
        group.isNotEmpty() -> maxOf(Kid.CODE_LENGTH, store.codeLength)
        else -> store.codeLength
    }
    private val confirmed = mutableSetOf<Kid>()
    private var error = ""
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val left = store.lockedSeconds(kid?.id)
            val clock = Schedule.time(Schedule.minute(java.util.Calendar.getInstance())).let {
                if ((kid != null || group.isNotEmpty()) && !creating) tr("Giờ TV: $it", "TV time: $it") else tr("Dành cho bố mẹ · Giờ TV: $it", "For parents · TV time: $it")
            }
            if (page.status.text != clock) page.status.text = clock
            val warning = if (left > 0) tr("Tạm khóa. Thử lại sau $left giây.", "Locked. Try again in ${left}s.") else error
            val hint = warning.ifEmpty { if (group.isEmpty()) tr("Mật khẩu gồm $length chữ số", "The PIN has $length digits") else progress() }
            if (message.text != hint) {
                message.text = hint
                message.setTextColor(if (warning.isEmpty()) SOFT else 0xffff996d.toInt())
            }
            handler.postDelayed(this, 500)
        }
    }

    // Parents can also enter their code on a phone, where children do not see it.
    private val phone = if (creating || kid != null || check != null) null
        else Remote.Waiting(purpose, { page.root.isShown && page.root.windowVisibility == View.VISIBLE }) { success() }

    init {
        page.status.apply {
            setBackgroundResource(R.drawable.pill)
            symbol(R.drawable.ic_clock, 16, MINT)
            setPadding(ctx.dp(12), ctx.dp(6), ctx.dp(12), ctx.dp(6))
        }
        page.column().apply {
            heading = title(if (creating) newPin() else if (kid != null) tr("Mã của ${kid.name}", "${kid.name}'s code")
                else if (group.isNotEmpty()) tr("Xem chung", "Watch together")
                else if (check != null) tr("Nhập mã trên điện thoại", "Enter the phone's code")
                else tr("Nhập mật khẩu", "Enter the PIN"))
            val tip = if (group.isNotEmpty()) tr("Bố mẹ: nhập mã một lần cho cả nhóm.\nCác bé: từng bé nhập mã ${Kid.CODE_LENGTH} số rồi nhấn OK, bé nào trước cũng được.",
                    "Parents: enter your code once for everyone.\nChildren: each enter your ${Kid.CODE_LENGTH}-digit code and press OK, in any order.")
                else if (phone != null && store.phoneCodes) tr("Dùng mã đang hiện trong app xác thực, hoặc mã cố định.", "Use the code now in your authenticator app, or the fixed PIN.") else null
            label(listOfNotNull(detail ?: if (tip == null) tr("Chọn $length số bằng remote rồi nhấn OK.", "Pick $length digits with the remote, then press OK.") else null, tip).joinToString("\n"), top = 10)
            val cells = LinearLayout(ctx)
            addView(cells, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ctx.dp(20) })
            repeat(length) {
                val dot = TextView(ctx).apply { text = "●"; textSize = 19f; gravity = Gravity.CENTER }
                cells.addView(dot, LinearLayout.LayoutParams(ctx.dp(49),ctx.dp(49)).apply { marginEnd = ctx.dp(10) })
                dots += dot
            }
            message = label("", 15, SOFT, 10)
            val address = Remote.address
            if (phone != null && address != null) {
                val scan = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
                addView(scan, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(14) })
                scan.qr(address, 132)
                scan.label(tr("Không muốn con thấy mã?\nQuét bằng điện thoại để nhập ở đó.", "Keep the PIN private?\nScan with your phone to enter it there.") + "\n" + address.removePrefix("http://"), 14)
                    .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f); setPadding(ctx.dp(14), 0, 0, 0) }
            }
        }
        val pad = page.column(.9f)
        val keys = mutableListOf<Button>()
        listOf("123", "456", "789", "X0K").forEach { values ->
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            pad.addView(row, -1, -2)
            values.forEach { key ->
                val name = when (key) { 'X' -> tr("Xóa", "Delete"); 'K' -> "OK"; else -> key.toString() }
                keys += row.button(name, key == '1', 59) { press(key) }.apply { id = View.generateViewId() }
            }
        }
        keys.forEachIndexed { i, key ->
            key.nextFocusUpId = keys[if (i >= 3) i-3 else i].id
            key.nextFocusDownId = keys[if (i < 9) i+3 else i].id
            key.nextFocusLeftId = keys[if (i % 3 == 0) i else i-1].id
            key.nextFocusRightId = keys[if (i % 3 == 2) i else i+1].id
        }
        page.root.label(tr("▲▼◄►  Di chuyển  ·  OK  Chọn  ·  BACK  Quay lại", "▲▼◄►  Move  ·  OK  Select  ·  BACK  Go back"), 14).apply {
            setPadding(ctx.dp(47), 0, 0, ctx.dp(24))
        }
        page.root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                phone?.let(Remote::show)
                refresh()
            }
            override fun onViewDetachedFromWindow(v: View) {
                phone?.let(Remote::leave)
                handler.removeCallbacks(tick)
            }
        })
    }

    private fun refresh() {
        dots.forEachIndexed { i, cell ->
            cell.setBackgroundResource(when {
                i < pin.length -> R.drawable.pin_filled
                i == pin.length -> R.drawable.pin_active
                else -> R.drawable.pin_cell
            })
            cell.setTextColor(if (i < pin.length) MINT else 0x667aa2b5)
            cell.contentDescription = if (i < pin.length) tr("Đã nhập", "Entered") else tr("Trống", "Empty")
        }
        handler.removeCallbacks(tick)
        tick.run()
    }

    fun onKey(event: KeyEvent): Boolean {
        val key = when (val k = event.keyCode) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> '0' + (k - KeyEvent.KEYCODE_0)
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> '0' + (k - KeyEvent.KEYCODE_NUMPAD_0)
            KeyEvent.KEYCODE_DEL -> 'X'
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 'K'
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) press(key)
        return true
    }
    private fun press(key: Char) {
        if (store.lockedSeconds(kid?.id) > 0) return
        error = ""
        when (key) {
            'X' -> pin = pin.dropLast(1)
            'K' -> {
                if (group.isNotEmpty() && pin.length != Kid.CODE_LENGTH && pin.length != length)
                    error = tr("Mã của bé có ${Kid.CODE_LENGTH} số, mã bố mẹ có $length số.", "A child's code has ${Kid.CODE_LENGTH} digits, the parents' has $length.")
                else if (group.isNotEmpty()) { if (join()) return }
                else if (pin.length < length) error = tr("Vui lòng nhập đủ $length số.", "Please enter all $length digits.")
                else if (creating) { if (create()) return }
                else if (check != null) {
                    val valid = check.invoke(pin)
                    pin = ""
                    if (valid) { success(); return }
                    error = tr("Mã chưa khớp. Kiểm tra giờ trên TV và điện thoại.", "The code does not match. Check the time on the TV and phone.")
                }
                else {
                    val valid = store.verify(pin, kid?.id)
                    pin = ""
                    if (valid) { success(); return }
                    wrong()
                }
            }
            else -> if (pin.length < length) pin += key
        }
        refresh()
    }

    private fun wrong() {
        if (store.lockedSeconds(kid?.id) == 0) error = (store.maxFailures - store.failures(kid?.id)).let { tr("Mã chưa đúng. Còn $it lần thử.", "Wrong PIN. $it tries left.") }
    }

    // --- watching together

    private fun names(kids: List<Kid>) = kids.joinToString(", ") { it.name }
    private fun progress() = tr("Đang chờ mã: ", "Waiting for: ") + names(group - confirmed) +
        if (confirmed.isEmpty()) "" else tr("   ·   Đã có: ", "   ·   Done: ") + names(group.filter(confirmed::contains))

    private fun join(): Boolean {
        val known = store.confirm(pin, group)
        pin = ""
        if (known.isEmpty()) wrong()
        else if (confirmed.containsAll(known)) error = known.first().name.let { tr("$it đã nhập mã rồi. Tới bé khác nhé.", "$it is already in. Next child, please.") }
        else confirmed += known
        if (confirmed.size < group.size) return false
        success()
        return true
    }

    // Ask twice, because a mistyped PIN would also lock the parents out of TV settings.
    private fun create(): Boolean {
        val entered = pin
        val expected = first
        pin = ""
        if (expected == entered && kid != null && store.codeTaken(kid.id, entered)) {
            first = null
            heading.text = newPin()
            error = tr("Bé khác đang dùng mã này. Hãy chọn mã khác.", "Another child uses this code. Please pick another.")
            return false
        }
        if (expected == entered) {
            if (kid != null) store.saveKid(kid, entered) else store.setPin(entered)
            success()
            return true
        }
        first = if (expected == null) entered else null
        heading.text = if (expected == null) tr("Nhập lại mã mới", "Repeat the new PIN") else newPin()
        if (expected != null) error = tr("Hai lần nhập không khớp. Hãy đặt lại từ đầu.", "The two PINs do not match. Please start again.")
        return false
    }

    private fun newPin() = if (kid != null) tr("Đặt mã cho ${kid.name}", "Code for ${kid.name}") else tr("Đặt mã mới", "Set a new PIN")
}
