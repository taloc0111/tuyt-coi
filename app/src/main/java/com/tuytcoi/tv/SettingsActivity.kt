package com.tuytcoi.tv

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.*
import android.view.inputmethod.EditorInfo
import android.widget.*
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors

class SettingsActivity : Activity() {
    private val store by lazy { Store(this) }
    private val access by lazy { Access(this) }
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val format = SimpleDateFormat("HH:mm", Locale.US)
    private val groups = listOf(tr("Thời gian", "Time"), tr("Các bé", "Children"), tr("Hiển thị & Chặn", "Display & Lock"), tr("Ứng dụng", "Apps"), tr("Bảo mật", "Security"), tr("Hệ thống", "System"))
    private val icons = listOf(R.drawable.nav_time, R.drawable.nav_kids, R.drawable.nav_display, R.drawable.nav_apps,
        R.drawable.nav_shield, R.drawable.nav_system)
    private val menu = mutableListOf<Button>()
    private lateinit var heading: TextView
    private lateinit var hint: TextView
    private lateinit var scroller: ScrollView
    private lateinit var rows: LinearLayout
    private lateinit var badge: TextView
    private var clockRow: TextView? = null
    private var group = -1
    private var apps: List<AppEntry>? = null
    private var confirmationIndex: Int? = null
    private var enterOnLoad = false
    private lateinit var content: View
    private var pad: PinPad? = null
    private var covered = false
    private companion object {
        const val TIME = 0
        const val CHILDREN = 1
        const val DISPLAY = 2
        const val APPS = 3
        const val SECURITY = 4
        const val SYSTEM = 5
    }

    private val tick = object : Runnable {
        override fun run() {
            val stamp = format.format(Date()).let { tr("Giờ trên TV · $it", "TV time · $it") } + if (store.holidayMode() != 0) tr(" · Ngày lễ", " · Holiday") else ""
            if (badge.text != stamp) badge.text = stamp
            clockRow?.let { if (it.text != stamp) it.text = stamp }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (!BuildConfig.DEBUG) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (state != null || !access.ready) { finish(); return }
        val page = Page(this, "")
        badge = page.status
        page.column(.76f).apply {
            label(tr("Cài đặt", "Settings"), 29, -1, bold = true)
            groups.forEachIndexed { index, name ->
                val item = button(name, height = 48) { enter() }
                menu.add(item)
                item.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                item.setPadding(dp(14), 0, dp(10), 0)
                item.setCompoundDrawablesRelativeWithIntrinsicBounds(icons[index], 0, 0, 0)
                item.compoundDrawablePadding = dp(11)
                item.compoundDrawableTintList = getColorStateList(R.color.action_text)
                item.setBackgroundResource(R.drawable.setting_bg)
                item.setOnFocusChangeListener { _, focused ->
                    if (focused && (group != index || confirmationIndex != null)) display(index)
                }
            }
            label(tr("OK  Chọn     •     Back  Quay lại", "OK  Select     •     Back  Go back"), 13, SOFT, 16)
        }
        page.column(1.85f).apply {
            heading = label("", 25, -1, bold = true)
            hint = label("", 14, MINT, 3)
            scroller = object : ScrollView(context) {
                override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                    // Fit only complete rows so the first and last labels stay readable.
                    val available = MeasureSpec.getSize(heightMeasureSpec)
                    val rowHeight = context.dp(44) + context.dp(6)
                    val height = if (available >= rowHeight) available / rowHeight * rowHeight else available
                    super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
                }
            }.apply {
                isFocusable = false
                isVerticalScrollBarEnabled = true
                isSmoothScrollingEnabled = false
            }
            rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            scroller.addView(rows, -1, -2)
            addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))
            layoutParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            setPadding(dp(16), dp(24), dp(4), dp(10))
        }
        val start = intent.getIntExtra("group", 0)
        display(start)
        content = page.root
        setContentView(content)
        menu[start].requestFocus()
        tick.run()
        val catalog = AppCatalog(applicationContext)
        worker.execute {
            val result = runCatching { catalog.load() }.getOrDefault(emptyList())
            handler.post {
                if (!isFinishing && !isDestroyed) {
                    apps = result
                    if (group == APPS && !covered && confirmationIndex == null) {
                        val enter = enterOnLoad
                        display(APPS)
                        if (enter) enter()
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        finish()
    }

    private fun enter() {
        if (group == APPS && apps == null) enterOnLoad = true
        else rows.getChildAt(0)?.requestFocus()
    }

    @Deprecated("TV remote")
    override fun onBackPressed() {
        when {
            covered -> uncover()
            confirmationIndex != null -> closeConfirmation()
            rows.hasFocus() -> menu[group].requestFocus()
            else -> finish()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (covered) return pad?.onKey(event) == true || super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) {
            val key = event.keyCode
            if (menu.any { it.hasFocus() }) {
                when (key) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> enter()
                    KeyEvent.KEYCODE_DPAD_DOWN -> menu[(group + 1).coerceAtMost(menu.lastIndex)].requestFocus()
                    KeyEvent.KEYCODE_DPAD_UP -> menu[(group - 1).coerceAtLeast(0)].requestFocus()
                    else -> return super.dispatchKeyEvent(event)
                }
                return true
            }
            if (rows.hasFocus() && (key == KeyEvent.KEYCODE_DPAD_DOWN || key == KeyEvent.KEYCODE_DPAD_UP)) {
                val at = rows.indexOfChild(rows.focusedChild)
                val next = at + if (key == KeyEvent.KEYCODE_DPAD_DOWN) 1 else -1
                rows.getChildAt(next)?.takeIf { it.isFocusable }?.requestFocus()
                // Text below the last row cannot take focus, so bring it into view as well.
                if (rows.getChildAt(next + 1)?.isFocusable == false) scroller.post { scroller.scrollTo(0, rows.height) }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun display(index: Int) {
        group = index
        confirmationIndex = null
        enterOnLoad = false
        menu.forEachIndexed { i, b -> b.isSelected = i == group }
        heading.text = groups[index]
        hint.text = tr("◀  ▶　 Điều chỉnh　 •　 Tự động lưu", "◀  ▶　 Adjust　 •　 Saved automatically")
        clockRow = null
        badge.visibility = if (index == SECURITY) View.INVISIBLE else View.VISIBLE
        rows.removeAllViews()
        scroller.scrollTo(0, 0)
        when (index) {
            TIME -> time()
            CHILDREN -> children()
            DISPLAY -> appearance()
            APPS -> applications()
            SECURITY -> security()
            SYSTEM -> system()
        }
    }

    private fun row(name: String, value: String, adjust: ((Int) -> Unit)? = null, click: () -> Unit): View {
        val view = layoutInflater.inflate(R.layout.setting_row, rows, false)
        view.findViewById<TextView>(R.id.key).text = name
        view.findViewById<TextView>(R.id.value).text = value
        view.setOnClickListener { click() }
        view.setOnKeyListener { _, code, e ->
            val dir = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> -1
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                else -> return@setOnKeyListener false
            }
            if (e.action == KeyEvent.ACTION_DOWN) {
                if (adjust != null) adjust(dir)
                else if (dir == -1) menu[group].requestFocus()
            }
            true
        }
        rows.addView(view)
        return view
    }

    private fun step(name: String, text: () -> String, change: (Int) -> Unit): () -> Unit {
        lateinit var update: () -> Unit
        val apply: (Int) -> Unit = { dir -> change(dir); update() }
        val value = row(name, "", apply) { apply(1) }.findViewById<TextView>(R.id.value)
        update = { value.text = listOf("‹", text(), "›").joinToString("　") }
        update()
        return update
    }

    private fun <T> choice(name: String, values: List<T>, current: () -> T, save: (T) -> Unit,
                           label: (T) -> String) {
        step(name, { label(current()) }) { delta ->
            val i = values.indexOf(current())
            save(values[(i + values.size + delta) % values.size])
        }
    }

    private fun time() {
        choice(tr("Chế độ Ngày lễ", "Holiday mode"), listOf(0,1,2), { store.holidayMode() }, store::setHoliday) { Schedule.modes[it] }
        fun limitRow(name: String, key: String) {
            choice(name, Schedule.limits, { store.limit(key) }, { store.setLimit(key, it) }) {
                if (it == 0) tr("Tắt · Không giới hạn", "Off · No limit") else minutesText(it)
            }
        }
        if (store.kids.isNotEmpty()) hint.text = tr("Hạn mức của từng bé nằm ở mục Các bé.", "Limits for each child are under Children.")
        else {
            limitRow(tr("Hạn mức Ngày lễ", "Holiday limit"), "schedule.holiday")
            Schedule.days.forEach { day ->
                limitRow(tr(if (day == Calendar.SUNDAY) "Chủ nhật" else "Thứ $day", DateFormatSymbols(Locale.ENGLISH).weekdays[day]), Schedule.dayKey(day))
            }
        }
        for (type in WindowType.values()) {
            fun current() = store.window(type)
            fun times(name: String, start: Boolean) {
                fun value() = if (start) current().start else current().end
                step("${type.label} · $name", { Schedule.time(value()) }) { d ->
                    val t = (value() + d * 15 + 1440) % 1440
                    store.saveWindow(if (start) current().copy(start = t) else current().copy(end = t))
                }
            }
            step(type.label, { state(current().enabled) }) {
                store.saveWindow(current().copy(enabled = !current().enabled))
            }
            times(tr("Bắt đầu", "Start"), true)
            times(tr("Kết thúc", "End"), false)
            step(tr("${type.label} · Bỏ qua khi Ngày lễ", "${type.label} · Skip on holidays"), { state(current().skipHoliday) }) {
                store.saveWindow(current().copy(skipHoliday = !current().skipHoliday))
            }
        }
        choice(tr("Nghỉ mắt sau mỗi", "Eye break every"), listOf(0,15,30,45,60), { store.sessionMinutes }, { store.sessionMinutes = it }) {
            if (it == 0) tr("Tắt", "Off") else minutesText(it)
        }
        choice(tr("Thời gian nghỉ mắt", "Eye break length"), listOf(1,3,5,10), { store.restMinutes }, { store.restMinutes = it }) { tr("$it phút", "$it min") }
        choice(tr("Nhắc trước", "Warn before the end"), listOf(0,3,5,10), { store.warningMinutes }, { store.warningMinutes = it }) {
            if (it == 0) tr("Tắt", "Off") else tr("$it phút", "$it min")
        }
        choice(tr("Tự ẩn lời nhắc", "Hide reminders after"), listOf(3,5,8,10), { store.popupSeconds }, { store.popupSeconds = it }) { tr("$it giây", "$it sec") }
    }

    private fun state(value: Boolean) = if (value) tr("Bật", "On") else tr("Tắt", "Off")

    private fun appearance() {
        step(tr("Đồng hồ góc", "Corner timer"), { if (store.showClock) tr("Bật", "On") else tr("Tắt", "Off") }) { store.showClock = !store.showClock }
        val corners = listOf(tr("Trên phải", "Top right"), tr("Dưới phải", "Bottom right"), tr("Dưới trái", "Bottom left"), tr("Trên trái", "Top left"))
        choice(tr("Vị trí", "Position"), corners.indices.toList(), { store.corner }, { store.corner = it }) { corners[it] }
        choice(tr("Cỡ chữ", "Text size"), listOf(15,19), { store.fontSize }, { store.fontSize = it }) { if (it == 15) tr("Nhỏ", "Small") else tr("Vừa", "Medium") }
        choice(tr("Độ mờ nền", "Background opacity"), listOf(30,60,90), { store.opacity }, { store.opacity = it }) { "$it%" }
        step(tr("Chỉ hiện khi còn dưới 10 phút", "Show only in the last 10 minutes"), { if (store.lastTenOnly) tr("Bật", "On") else tr("Tắt", "Off") }) {
            store.lastTenOnly = !store.lastTenOnly
        }
        val endings = listOf(tr("Màn hình khóa", "Lock screen"), tr("Khóa rồi tự về Home sau 10 giây", "Lock, then Home after 10 sec"), tr("Chỉ nhắc nhẹ", "Gentle reminder only"))
        choice(tr("Khi hết giờ", "When time is up"), endings.indices.toList(), { store.expiry }, { store.expiry = it }) { endings[it] }
        choice(tr("Tự tắt TV sau khi khóa", "Turn TV off after locking"), listOf(0, 30, 60), { store.sleepSeconds }, { store.sleepSeconds = it }) {
            if (it == 0) tr("Tắt", "Off") else tr("$it giây", "$it sec")
        }
        choice(tr("Lời nhắc", "Reminder"), Reminders.choices, { store.messageIndex }, { store.messageIndex = it }) {
            if (it == Reminders.RANDOM) tr("Ngẫu nhiên", "Random") else Reminders.messages[it]
        }
    }

    private fun applications() {
        val list = apps
        if (list == null || list.isEmpty()) {
            hint.text = if (list == null) tr("Đang đọc danh sách ứng dụng…", "Loading the app list…") else tr("Không có ứng dụng phù hợp.", "No suitable apps.")
            return
        }
        hint.text = tr("Tính giờ: trừ vào giờ xem của con.  Chặn: phải nhập mã bố mẹ.", "Timed: uses the child's watch time.  Blocked: needs the parents' PIN.")
        val names = mapOf(AppLevel.FREE to tr("Không giới hạn", "No limit"), AppLevel.LIMITED to tr("Tính giờ", "Timed"), AppLevel.BLOCKED to tr("Chặn", "Blocked"))
        fun levels(name: String, current: () -> AppLevel, save: (AppLevel) -> Unit) {
            choice(name, AppLevel.values().toList(), current, save) { names.getValue(it) }
            // Managed apps stand out from the rest of the list.
            rows.getChildAt(rows.childCount - 1).apply {
                isSelected = current() != AppLevel.FREE
                setOnFocusChangeListener { v, focused -> if (!focused) v.isSelected = current() != AppLevel.FREE }
            }
        }
        levels(tr("Ứng dụng mới cài", "Newly installed apps"), { store.newApps }, { store.newApps = it })
        for (app in list) levels(app.label, { store.level(app) }, { store.setLevel(app, it) })
    }

    private fun security() {
        hint.text = tr("Mã cố định có 6 số, mã theo giờ có 4 số. Bàn phím tạm khóa trong 30 giây nếu nhập sai liên tiếp.", "The fixed PIN has 6 digits, clock codes have 4. Repeated mistakes lock the keypad for 30 seconds.")
        clockRow = row(badge.text.toString(), tr("Chỉnh ngày & giờ TV   ›", "Set TV date & time   ›")) {
            try {
                SettingsPass.grant(SystemClock.elapsedRealtime())
                startActivity(Intent(Settings.ACTION_DATE_SETTINGS))
            } catch (_: RuntimeException) {
                Toast.makeText(this, tr("TV không cho mở trực tiếp phần Ngày và giờ.", "This TV does not allow opening Date & time directly."), Toast.LENGTH_LONG).show()
            }
        }.findViewById(R.id.key)
        choice(tr("Ân hạn chuyển phút", "Grace after a new minute"), listOf(0,10,20), { store.graceSeconds }, { store.graceSeconds = it }) { tr("$it giây", "$it sec") }
        choice(tr("Tạm khóa khi nhập sai", "Lock keypad after"), listOf(3,5), { store.maxFailures }, { store.maxFailures = it }) { tr("$it lần", "$it mistakes") }
        val rules = listOf(tr("Giờ thực tế (HHmm)", "Current time (HHmm)"), tr("Đảo ngược (mmHH)", "Reversed (mmHH)"), tr("Cộng thêm N phút", "Plus N minutes"), tr("Mã cố định", "Fixed PIN"))
        val modes = rules.indices.filter { it != Store.FIXED_PIN || store.hasPin }
        choice(tr("Mã mở khóa", "Unlock code"), modes, { store.mode }, { store.mode = it }) { rules[it] }
        row(if (store.hasPin) tr("Đổi mã cố định", "Change the fixed PIN") else tr("Đặt mã cố định", "Set a fixed PIN"), tr("${ParentPin.LENGTH} số   ›", "${ParentPin.LENGTH} digits   ›")) {
            val pin = PinPad(this, store, tr("Chọn ${ParentPin.LENGTH} số chỉ bố mẹ biết rồi nhấn OK. Mã này cũng dùng để mở Cài đặt TV và gỡ ứng dụng.", "Pick ${ParentPin.LENGTH} digits only parents know, then press OK. TV settings and uninstalling apps will need it too."), true) {
                uncover()
                Toast.makeText(this, tr("Đã lưu mã cố định.", "Fixed PIN saved."), Toast.LENGTH_SHORT).show()
            }
            cover(pin.page.root, pin)
        }
        if (store.mode == Store.FIXED_PIN) row(tr("Mã đổi liên tục trên điện thoại", "Changing codes on a phone"), state(store.phoneCodes) + "   ›") { phoneCodes() }
        row(tr("Điều khiển từ điện thoại", "Control from a phone"), state(store.remote) + "   ›") {
            store.remote = true
            GuardService.start(this)
            phonePage()
        }
        step(tr("Số phút cộng thêm (N)", "Minutes to add (N)"), { tr("${store.offsetMinutes} phút", "${store.offsetMinutes} min") }) {
            store.offsetMinutes = (store.offsetMinutes + it + 1440) % 1440
        }
        lateinit var iconRow: () -> Unit
        step(tr("Khóa Cài đặt TV và gỡ ứng dụng", "Lock TV settings & uninstalling"), { state(store.lockSettings) }) {
            store.lockSettings = !store.lockSettings
            iconRow()
            HomeIcon.update(this, GuardService.start(this))
        }
        iconRow = step(tr("Ẩn biểu tượng ở Home", "Hide the Home icon"), {
            if (store.lockSettings) state(store.hideIcon) else tr("Cần bật khóa ở trên", "Needs the lock above")
        }) {
            if (store.lockSettings) store.hideIcon = !store.hideIcon
            HomeIcon.update(this, GuardService.start(this))
        }
    }

    private fun phoneCodes() {
        val saved = store.phoneSecret
        val secret = saved ?: Totp.newSecret()
        val page = Page(this, tr("Bảo mật", "Security"))
        page.column(1.25f).apply {
            title(tr("Mã trên điện thoại", "Codes on your phone"))
            label(tr("Điện thoại hiện mã 6 số, đổi mỗi 30 giây. Mỗi mã chỉ mở được một lần, nên con có thấy cũng không dùng lại được.",
                "Your phone shows a 6-digit code that changes every 30 seconds. Each code works only once, so it is safe if a child sees it."), 16, top = 10)
            label(tr("1. Quét mã QR bằng Google Authenticator, hoặc bằng Camera của iPhone rồi lưu vào app Mật khẩu.\n2. Điện thoại của người còn lại cũng quét mã này.\n3. Đừng để con chụp lại mã QR.",
                "1. Scan the QR code with Google Authenticator, or with the iPhone Camera and save it in Passwords.\n2. Scan it with the other parent's phone too.\n3. Do not let children photograph the QR code."), 16, -1, 12)
            label(tr("Không quét được thì nhập khóa: ", "Cannot scan? Enter this key: ") + secret.chunked(4).joinToString(" "), 13, top = 12)
            button(if (saved == null) tr("Tiếp tục", "Continue") else tr("Xong", "Done"), true) {
                if (saved != null) return@button uncover()
                val pin = PinPad(this@SettingsActivity, store, tr("Nhập mã điện thoại đang hiện để kiểm tra.", "Enter the code now on your phone to check it."),
                    check = { Totp.match(secret, it, System.currentTimeMillis(), 0) != null }) {
                    store.phoneSecret = secret
                    uncover()
                    Toast.makeText(this@SettingsActivity, tr("Đã bật. Mã cố định vẫn dùng được khi không có điện thoại.", "Turned on. The fixed PIN still works without a phone."), Toast.LENGTH_LONG).show()
                }
                cover(pin.page.root, pin)
            }
            if (saved != null) button(tr("Tắt mã trên điện thoại", "Turn off phone codes")) {
                store.phoneSecret = null
                uncover()
            }
        }
        page.column(.75f).apply { gravity = Gravity.CENTER }.qr(Totp.uri(secret), 280)
        cover(page.root)
    }

    private fun phonePage() {
        val page = Page(this, tr("Bảo mật", "Security"))
        page.column(1.25f).apply {
            title(tr("Điều khiển từ điện thoại", "Control from a phone"))
            label(tr("Nhập mã bố mẹ và cho con thêm giờ ngay trên điện thoại.", "Enter the parents' PIN and add time from your phone."), 16, top = 10)
            label(tr("1. Cho điện thoại vào cùng Wi-Fi với TV.\n2. Quét mã QR bằng Camera.\n3. Trong Safari, chọn Chia sẻ → Thêm vào MH chính để mở nhanh lần sau.",
                "1. Connect the phone to the same Wi-Fi as the TV.\n2. Scan the QR code with the Camera.\n3. In Safari, choose Share → Add to Home Screen to open it quickly next time."), 16, -1, 12)
            button(tr("Xong", "Done"), true) { uncover() }
            button(tr("Tắt điều khiển từ điện thoại", "Turn off phone control")) {
                store.remote = false
                uncover()
            }
        }
        val side = page.column(.75f).apply { gravity = Gravity.CENTER }
        val note = side.label(tr("Đang mở…", "Starting…"), 17).apply { gravity = Gravity.CENTER }
        // The guard opens the page a moment after the switch, or later if the TV is still joining Wi-Fi.
        val wait = object : Runnable {
            var tries = 0
            override fun run() {
                val address = Remote.address
                if (address != null) {
                    side.removeAllViews()
                    side.qr(address, 250)
                    side.label(address, 17, GOLD, 12, true).gravity = Gravity.CENTER
                    return
                }
                if (++tries == 10) note.text = tr("TV chưa vào mạng Wi-Fi ở nhà.", "The TV is not on your home Wi-Fi yet.")
                if (covered && !isFinishing) handler.postDelayed(this, 500)
            }
        }
        cover(page.root)
        wait.run()
    }

    private fun cover(view: View, keys: PinPad? = null) {
        covered = true
        pad = keys
        setContentView(view)
    }

    private fun uncover() {
        // Showing the menu again can focus another tab first, so remember the current one.
        val index = group
        covered = false
        pad = null
        setContentView(content)
        menu[index].requestFocus()
        display(index)
    }

    private fun children() {
        val kids = store.kids
        hint.text = if (kids.isEmpty()) tr("Thêm từng bé để mỗi bé có hạn mức và mã riêng.", "Add each child to give them their own limit and code.")
            else tr("Mở ứng dụng đã chọn, TV sẽ hỏi ai đang xem.", "The TV asks who is watching when a selected app opens.")
        if (kids.size < Kid.MAX) row(tr("Thêm bé", "Add a child"), "+") {
            editName(store.newKid()) { editCode(it) }
        }
        if (kids.size > 1) {
            hint.append(tr(" Xem chung có thể trừ giờ từng bé hoặc có số phút riêng.", " Watching together can use each child's time or its own minutes."))
            for (dayOff in listOf(false, true)) choice(tr("Xem chung", "Together") + " · " + daysText(dayOff), listOf(Kid.OWN_TIME) + (Schedule.limits - 0) + 0,
                { store.kidLimit(Kid.TOGETHER, dayOff) }, { store.setKidLimit(Kid.TOGETHER, dayOff, it) }) {
                when (it) {
                    Kid.OWN_TIME -> tr("Trừ giờ từng bé", "Each child's time")
                    0 -> tr("Không giới hạn", "No limit")
                    else -> minutesText(it)
                }
            }
            store.budgets.find { it.id == Kid.TOGETHER }?.let { all ->
                row("${all.name} · " + tr("Đặt lại hôm nay", "Reset today"), watched(all.id)) { confirmReset(all) }
            }
        }
        for (kid in kids) {
            row(kid.name, tr("Đổi tên   ›", "Rename   ›")) { editName(kid) { store.saveKid(it); uncover() } }
            for (dayOff in listOf(false, true)) {
                choice("${kid.name} · ${daysText(dayOff)}", Schedule.limits, { store.kidLimit(kid.id, dayOff) }, { store.setKidLimit(kid.id, dayOff, it) }) {
                    if (it == 0) tr("Không giới hạn", "No limit") else minutesText(it)
                }
            }
            row("${kid.name} · " + tr("Mã riêng", "Own code"), tr("Đổi mã   ›", "Change   ›")) { editCode(kid) }
            row("${kid.name} · " + tr("Đặt lại hôm nay", "Reset today"), watched(kid.id)) { confirmReset(kid) }
            row("${kid.name} · " + tr("Xóa hồ sơ", "Delete profile"), "›") {
                confirm(tr("Xóa hồ sơ của ${kid.name}?", "Delete ${kid.name}'s profile?"),
                    tr("Hạn mức, mã và giờ đã xem của ${kid.name} sẽ mất.", "The limit, code and watch time of ${kid.name} will be lost."), tr("Xóa", "Delete")) {
                    store.removeKid(kid.id)
                    closeConfirmation()
                }
            }
        }
    }

    private fun editCode(kid: Kid) {
        val pin = PinPad(this, store, tr("Chọn ${Kid.CODE_LENGTH} số cho con. Dặn con không nói mã cho anh chị em.",
            "Pick ${Kid.CODE_LENGTH} digits for your child. Siblings should not know the code."), true, kid) {
            uncover()
            Toast.makeText(this, tr("Đã lưu mã của ${kid.name}.", "Code saved for ${kid.name}."), Toast.LENGTH_SHORT).show()
        }
        cover(pin.page.root, pin)
    }

    private fun editName(kid: Kid, next: (Kid) -> Unit) {
        val page = Page(this, tr("Các bé", "Children"))
        page.column().apply {
            title(tr("Tên của bé", "Child's name"))
            label(tr("Nhấn OK vào ô tên để mở bàn phím, hoặc giữ tên này rồi chọn Tiếp tục.",
                "Press OK on the name to open the keyboard, or keep it and choose Continue."), top = 10)
            val box = EditText(context).apply {
                setText(kid.name)
                setTextColor(-1)
                textSize = 24f
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
                filters = arrayOf(InputFilter.LengthFilter(Kid.NAME_LENGTH))
                imeOptions = EditorInfo.IME_ACTION_DONE
                setSelectAllOnFocus(true)
            }
            addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
            button(tr("Tiếp tục", "Continue"), true) {
                val name = box.text.toString().trim().replace(Regex("\\s+"), " ")
                next(kid.copy(name = name.ifEmpty { kid.name }))
            }
        }
        cover(page.root)
    }

    private fun daysText(dayOff: Boolean) = if (dayOff) tr("Cuối tuần, ngày lễ", "Weekends, holidays") else tr("Thứ 2 đến thứ 6", "Monday to Friday")
    private fun watched(id: Int?) = duration(store.usage(id).usedMs).let { tr("Đã xem $it　›", "Watched $it　›") }

    private fun confirmReset(kid: Kid?) {
        val day = store.usage(kid?.id)
        val title = tr("Đặt lại giờ xem hôm nay?", "Reset today's watch time?")
        confirm(if (kid == null) title else "${kid.name}: $title", duration(day.usedMs).let { tr("Đã xem $it. Đặt lại về 0 sẽ giữ nguyên giờ thưởng, lịch xem và các khung giờ cấm.", "Watched $it. Resetting to 0 keeps bonus time, the schedule and no-watching hours.") },
            tr("Đặt lại về 0", "Reset to 0")) {
            val done = store.resetToday(day.date, kid?.id)
            closeConfirmation()
            Toast.makeText(this, if (done) tr("Đã đặt lại giờ xem hôm nay về 0.", "Today's watch time is back to 0.") else tr("Đã sang ngày mới. Số giờ xem được giữ nguyên.", "A new day has started. Watch time was kept."), Toast.LENGTH_SHORT).show()
        }
    }

    private fun closeConfirmation() {
        val index = confirmationIndex ?: return
        confirmationIndex = null
        menu[group].requestFocus()
        display(group)
        (rows.getChildAt(index) ?: rows.getChildAt(0))?.requestFocus()
    }

    private fun confirm(title: String, detail: String, action: String, onConfirm: () -> Unit) {
        // Move focus before replacing rows so TV does not jump to the first tab.
        val index = rows.indexOfChild(rows.focusedChild).coerceAtLeast(0)
        menu[group].requestFocus()
        confirmationIndex = index
        rows.removeAllViews()
        scroller.scrollTo(0, 0)
        heading.text = title
        hint.text = detail
        row(tr("Hủy", "Cancel"), "‹") { closeConfirmation() }.requestFocus()
        row(action, "›") { onConfirm() }
    }

    private fun system() {
        hint.text = if (access.adminAvailable) tr("Quản lý quyền của ứng dụng.", "Manage the app's permissions.") else tr("TV này không hỗ trợ chống gỡ ứng dụng.", "This TV does not support Device admin.")
        step(tr("Thao tác nhanh · Ngày lễ", "Quick action · Holiday"), { Schedule.modes[store.holidayMode()] }) {
            store.setHoliday(if (store.holidayMode() == 0) 1 else 0)
        }
        step(tr("Thao tác nhanh · Tạm khóa hôm nay", "Quick action · Pause today"), { state(store.manual) }) {
            store.manual = !store.manual
        }
        if (store.kids.isEmpty()) row(tr("Đặt lại giờ xem hôm nay", "Reset today's watch time"), watched(null)) { confirmReset(null) }
        step("Ngôn ngữ / Language", { Lang.name }) {
            Lang.toggle(this)
            GuardService.start(this)
            startActivity(Intent(this, SettingsActivity::class.java).putExtra("group", SYSTEM))
            finish()
        }
        row(tr("Quyền hệ thống", "Permissions"), tr("Kiểm tra   ›", "Check   ›")) {
            SettingsPass.grant(SystemClock.elapsedRealtime())
            startActivity(Intent(this, MainActivity::class.java).putExtra("permissions", true))
        }
        row(tr("Gỡ ứng dụng an toàn", "Uninstall safely"), "›") {
            confirm(tr("Gỡ ứng dụng?", "Uninstall the app?"), tr("TV sẽ ngừng giới hạn thời gian nếu gỡ ứng dụng.", "The TV will stop limiting watch time."), tr("Tiếp tục gỡ", "Continue")) {
                runCatching {
                    SettingsPass.grant(SystemClock.elapsedRealtime())
                    if (access.active) access.policy.removeActiveAdmin(access.admin)
                    startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")))
                }.onFailure { Toast.makeText(this, tr("Hãy thử lại trong Cài đặt TV.", "Please try again in TV Settings."), Toast.LENGTH_LONG).show() }
            }
        }
        rows.card {
            label(tr("Tác giả · Tạ Lộc", "Author · Loc Ta"), 16, MINT, bold = true)
            label(BuildConfig.VERSION_NAME.let { tr("Tuýt Còi v$it　 ·　 Giấy phép MIT", "Tuýt Còi v$it　 ·　 MIT License") }, 14, SOFT, 5)
            label(tr("Phát triển từ Nhắc Con của Lê Kim Phi (@lekkmphi)", "Based on Nhắc Con by Lê Kim Phi (@lekkmphi)"), 13, SOFT, 4)
        }
    }
}
