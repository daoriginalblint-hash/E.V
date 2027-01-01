package com.ev

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.*
import com.ev.core.Macro
import com.ev.core.Macros
import com.ev.core.Screen
import com.ev.core.Skills
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Settings screen: a short setup checklist, automations, privacy controls, and appearance. */
@SuppressLint("SetTextI18n")
class MainActivity : Activity() {
    private lateinit var config: Config
    private lateinit var body: LinearLayout
    private lateinit var tabs: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var headerStatus: TextView
    private lateinit var themePill: TextView
    private var keyField: EditText? = null
    private var tab = 0
    private val dp get() = resources.displayMetrics.density
    private val t get() = Themes.current()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        // The key field is on this screen, so keep it out of screenshots and recordings.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        Themes.load(this)
        config = Config(this)
        applyWindowTheme()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(t.bg)
            fitsSystemWindows = true
        }

        val header = makeCard().apply {
            val top = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val titles = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            titles.addView(label("E.V", 30f, t.text, true))
            titles.addView(label("Talk to your phone and it does the tapping.", 14f, t.muted))
            top.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
            themePill = pill("Theme") { showThemeDialog() }
            top.addView(themePill)
            addView(top)
            headerStatus = label("", 14f, t.success, true).apply {
                setPadding(0, px(10), 0, 0)
                setOnClickListener { selectTab(0) }
            }
            addView(headerStatus)
        }
        root.addView(header, LinearLayout.LayoutParams(-1, -2).apply { leftMargin = px(16); rightMargin = px(16); topMargin = px(16) })

        tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(px(16), px(12), px(16), px(12)) }
        root.addView(tabs)
        root.addView(View(this).apply { setBackgroundColor(t.outline) }, LinearLayout.LayoutParams(-1, px(1)))

        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(100)) }
        scroll = ScrollView(this).apply { setBackgroundColor(t.bg); addView(body) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    override fun onResume() { super.onResume(); Skills.on = config.skills; Themes.load(this); applyWindowTheme(); build() }
    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) = build()

    @Suppress("DEPRECATION")
    private fun applyWindowTheme() {
        val c = Themes.current()
        window.statusBarColor = c.bg
        window.navigationBarColor = c.bg
        window.decorView.setBackgroundColor(c.bg)
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (c.dark) 0 else mask, mask)
        } else {
            var flags = 0
            if (!c.dark) {
                flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                if (android.os.Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
            window.decorView.systemUiVisibility = flags
        }
    }

    private fun build() {
        val c = Themes.current()
        window.decorView.setBackgroundColor(c.bg)
        body.setBackgroundColor(c.bg)
        scroll.setBackgroundColor(c.bg)
        tabs.removeAllViews()
        TABS.forEachIndexed { i, name ->
            val on = i == tab
            tabs.addView(TextView(this).apply {
                text = name; gravity = Gravity.CENTER; textSize = 15f
                typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (on) c.onAccent else c.muted)
                setPadding(px(8), px(10), px(8), px(10))
                background = rounded(if (on) c.accent else Color.TRANSPARENT, 12 * dp)
                setOnClickListener { selectTab(i) }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) leftMargin = px(6) })
        }
        body.removeAllViews()
        headerStatus.text = statusLine()
        headerStatus.setTextColor(if (readyCount() == 4) c.success else c.warn)
        themePill.text = Themes.NAMES.firstOrNull { it.first == config.theme }?.second ?: "Theme"
        themePill.setTextColor(c.accent)
        themePill.background = rounded(c.field, 10 * dp, px(1), c.outline)

        when (tab) {
            0 -> setupTab()
            1 -> automationsTab()
            2 -> privacyTab()
            3 -> settingsTab()
        }
    }

    private fun selectTab(i: Int) { tab = i; scroll.scrollTo(0, 0); build() }

    private fun micReady() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    private fun readyCount() = listOf(micReady(), AgentService.me != null, Inbox.me != null, config.hasKey).count { it }
    private fun statusLine(): String {
        val n = readyCount()
        return if (n == 4) "✓ All set — tap the E.V dot to talk" else "Setup: $n of 4 ready · tap to finish"
    }

    private fun showThemeDialog() {
        val ids = Themes.NAMES.map { it.first }.toTypedArray()
        val names = Themes.NAMES.map { it.second }.toTypedArray()
        dialog("Choose a theme")
            .setSingleChoiceItems(names, ids.indexOf(config.theme).coerceAtLeast(0)) { d, i -> pickTheme(ids[i]); d.dismiss() }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun pickTheme(id: String) {
        Themes.select(this, id)
        AgentService.me?.refreshTheme()
        applyWindowTheme()
        build()
    }

    // ---------------------------------------------------------------- tabs

    private fun setupTab() {
        card("Getting started", "E.V needs these to listen, read the screen, and talk back.") {
            statusRow("Microphone", "For voice commands", if (micReady()) "Ready" else "Allow", micReady()) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            }
            val service = AgentService.me != null
            statusRow("Screen control", "Accessibility service", if (service) "Ready" else "Turn on", service) {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            val inbox = Inbox.me != null
            statusRow("Read notifications", "For \"who is it from\", \"read the message\" and \"reply\"", if (inbox) "Ready" else "Turn on", inbox) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            statusRow("Gemini API key", "For longer tasks and first-time learning", if (config.hasKey) "Saved" else "Missing", config.hasKey) {
                keyField?.let { focusField(it) }
            }
        }

        card("Gemini API key", "Your key is encrypted on this phone with the Android Keystore and never sent anywhere except Google Gemini.") {
            val key = field(if (config.hasKey) "Type a new key to replace it" else "Your Gemini API key", true).also { keyField = it }
            val actions = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(makeActionButton("Save key") {
                if (key.text.isNotBlank()) { config.apiKey = key.text.toString(); key.text.clear(); Toast.makeText(this@MainActivity, "Key saved", Toast.LENGTH_SHORT).show(); build() }
                else Toast.makeText(this@MainActivity, "Paste a key first", Toast.LENGTH_SHORT).show()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            if (config.hasKey) {
                actions.addView(makeActionButton("Clear key", false) {
                    dialog("Remove the saved API key?").setPositiveButton("Remove") { _, _ ->
                        config.apiKey = ""; build()
                    }.setNegativeButton("Keep", null).show()
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = px(8) })
            }
            item(actions)
        }

        card("Try a command", "Type anything you could say out loud. E.V moves to the background and runs it.") {
            val cmd = field("Open Chrome and find a pizza dough recipe", false)
            actionButton("Run command") {
                val s = AgentService.me
                if (s == null) Toast.makeText(this@MainActivity, "Turn on screen control first", Toast.LENGTH_SHORT).show()
                else if (cmd.text.isNotBlank()) {
                    val text = cmd.text.toString(); moveTaskToBack(true); pageDelayed { s.typed(text) }
                } else Toast.makeText(this@MainActivity, "Type a command first", Toast.LENGTH_SHORT).show()
            }
        }

        card("From the lock screen", "Phone settings → Advanced features → Side button → Double press → Open app: choose \"Talk to E.V\". There is also an E.V button in Quick Settings.") {
            switchRow("Listen while the screen is off (for \"unlock the phone\", uses more battery)", config.always) { config.always = it }
        }
    }

    private fun automationsTab() {
        card("Keyword macros", "Say \"when I say morning routine do check the weather\", or add one below. The first run learns the steps with Gemini; later runs need no model and speak the result.") {
            val def = field("keyword | what it should do", false)
            actionButton("Add macro") {
                val raw = def.text.toString()
                val m = Macros.parse(raw) ?: raw.split('|', limit = 2).takeIf { it.size == 2 }?.let {
                    val k = it[0].trim(); val w = it[1].trim()
                    if (k.isNotEmpty() && w.isNotEmpty()) Macro(Screen.norm(k), w) else null
                }
                if (m == null) Toast.makeText(this@MainActivity, "Write: keyword | what it should do", Toast.LENGTH_SHORT).show()
                else {
                    (AgentService.me?.macros ?: MacroStore(this@MainActivity)).add(m)
                    def.text.clear(); Toast.makeText(this@MainActivity, "Macro saved", Toast.LENGTH_SHORT).show(); build()
                }
            }
            val macros = AgentService.me?.macros ?: MacroStore(this@MainActivity)
            if (macros.all.isEmpty()) hint("No macros yet.")
            else macros.all.forEach { m ->
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(px(14), px(12), px(14), px(12))
                    background = rounded(Themes.current().field, 12 * dp)
                    val info = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                    info.addView(label(m.keyword, 16f, Themes.current().text, true))
                    info.addView(label(m.words, 13f, Themes.current().muted))
                    addView(info, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(pill("Run", true) {
                        val s = AgentService.me
                        if (s == null) Toast.makeText(this@MainActivity, "Turn on screen control first", Toast.LENGTH_SHORT).show()
                        else { moveTaskToBack(true); pageDelayed { s.typed("run ${m.keyword}") } }
                    })
                    addView(pill("Delete") {
                        dialog("Delete macro \"${m.keyword}\"?").setPositiveButton("Delete") { _, _ ->
                            macros.remove(m.keyword); build()
                        }.setNegativeButton("Keep", null).show()
                    }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = px(6) })
                }
                item(row)
            }
        }

        card("Scheduled tasks", "Say \"every day at 8 check the weather\". The first run learns the steps with Gemini; repeats run with no model and send the result to your WhatsApp.") {
            val scheduler = AgentService.me?.scheduler ?: Scheduler(this@MainActivity)
            val jobs = scheduler.all.sortedBy { it.next() }
            if (jobs.isEmpty()) hint("Nothing scheduled.")
            else {
                jobs.forEach { j ->
                    val at = SimpleDateFormat(if (j.recurring) "EEE HH:mm" else "EEE d MMM HH:mm", Locale.US).format(Date(j.next()))
                    statusRow(j.words, at, if (j.steps.isEmpty()) "new" else "learned", j.steps.isNotEmpty()) {
                        dialog("Cancel \"${j.words}\"?").setPositiveButton("Cancel job") { _, _ -> scheduler.cancel(j.id); build() }
                            .setNegativeButton("Keep", null).show()
                    }
                }
                actionButton("Cancel all schedules", false) {
                    dialog("Cancel all schedules?").setPositiveButton("Cancel all") { _, _ -> scheduler.cancelAll(); build() }
                        .setNegativeButton("Keep", null).show()
                }
            }
        }

        card("Memory", "Say \"remember this\" after something worked, or \"remember: my bank is the blue app\". Tap a note to read or delete it.") {
            val memory = AgentService.me?.memory
            if (memory == null || memory.all.isEmpty()) hint("Nothing remembered yet.")
            else memory.all.reversed().forEach { n ->
                statusRow(if (n.taught) n.steps else n.words, if (n.taught) "Told by you" else "Learned", "View", false) {
                    dialog(if (n.taught) "Remembered" else "Learned task")
                        .setMessage(if (n.taught) n.steps else n.words + "\n\n" + n.steps.replace(" ;; ", "\n"))
                        .setPositiveButton("Delete") { _, _ -> memory.drop(n); build() }
                        .setNegativeButton("Keep", null).show()
                }
            }
        }
    }

    private fun privacyTab() {
        card("Blocked apps", "E.V will not open, read, tap, type in or answer notifications from these apps, even if you open them yourself.") {
            val bl = Blocklist(this@MainActivity).also { Blocklist.me = it; Guard.blocklist = it }
            val blocked = bl.all.sortedBy { bl.label(it).lowercase() }
            if (blocked.isEmpty()) hint("None blocked yet.")
            else blocked.forEach { pkg ->
                statusRow(bl.label(pkg), pkg, "Unblock", false) {
                    dialog("Unblock ${bl.label(pkg)}?").setMessage(pkg)
                        .setPositiveButton("Unblock") { _, _ -> bl.remove(pkg); build() }
                        .setNegativeButton("Keep blocked", null).show()
                }
            }
            val choices = bl.installed().filter { it.second !in blocked }
            if (choices.isNotEmpty()) {
                spinner(choices.map { it.first }, 0) {}
                actionButton("Block selected app") { bl.add(choices[spinnerPos()].second); build() }
            }
            val pkg = field("Or type a package name, e.g. com.example.app", false)
            actionButton("Block package") {
                if (pkg.text.isNotBlank()) { bl.add(pkg.text.toString().trim()); pkg.text.clear(); build() }
                else Toast.makeText(this@MainActivity, "Type a package name first", Toast.LENGTH_SHORT).show()
            }
        }

        card("App skills", "Fixed recipes for common apps, with no Gemini call and no screenshots. Try \"send Anna a message on WhatsApp saying Hi\" or \"walk to the station\".") {
            switchRow("Use app skills", config.skills) { config.skills = it; Skills.on = it }
            hint(Skills.ALL.filter { it.guide.isNotEmpty() }.groupBy { it.app }.entries.joinToString("\n") { (app, list) ->
                "$app: ${list.distinctBy { it.name }.joinToString(", ") { it.name }}"
            })
        }

        card("What leaves the phone", "While a Gemini command runs, the app sends your words, the visible screen's labels and text, an optional screenshot when labels are not enough, and relevant saved notes to the Google Gemini API with your key. Password-field contents are left out. Speech recognition is handled by Android; there is no analytics.") {
            hint("The API key, macros, and blocklist are encrypted with an Android Keystore key that cannot leave the phone.")
        }
    }

    private var lastSpinner: Spinner? = null
    private fun spinnerPos() = lastSpinner?.selectedItemPosition ?: 0

    private fun settingsTab() {
        card("Appearance", "Pick a theme for this screen and the on-screen status strip, pointer trail, and Yes/No buttons. Changes apply right away.") {
            val c = Themes.current()
            val tiles = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            Themes.NAMES.chunked(2).forEach { row ->
                val line = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.forEach { (id, name) ->
                    line.addView(themeTile(id, name), LinearLayout.LayoutParams(0, -2, 1f).apply {
                        if (line.childCount > 0) leftMargin = px(8)
                    })
                }
                tiles.addView(line, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(8) })
            }
            item(tiles)
            hint("Current cursor: small red dot. \"System (auto)\" follows your phone's light/dark setting.")
        }

        card("How it works") {
            spinner(Config.MODELS, Config.MODELS.indexOf(config.model).coerceAtLeast(0)) { config.model = Config.MODELS[it] }
            switchRow("Talk back", config.speak) { config.speak = it }
            switchRow("Show the stopwatch", config.showClock) { config.showClock = it }
            switchRow("Old way: one screenshot, one action", config.oldWay) { config.oldWay = it }
        }

        card("Games", "Teach it left, right, up, down and stop in your voice, then say \"game mode\". The sound stays on this phone.") {
            actionButton("Learn my voice") {
                val s = AgentService.me
                if (s == null) Toast.makeText(this@MainActivity, "Turn on screen control first", Toast.LENGTH_SHORT).show()
                else { moveTaskToBack(true); pageDelayed(s::teach) }
            }
        }
    }

    // ---------------------------------------------------------------- widgets

    private fun px(v: Int) = (v * dp).toInt()
    private fun tint(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    private fun rounded(color: Int, radius: Float, stroke: Int = 0, strokeColor: Int = 0) = GradientDrawable().apply {
        cornerRadius = radius; setColor(color)
        if (stroke > 0) setStroke(stroke, strokeColor)
    }
    private fun label(text: String, size: Float, c: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(c)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun makeCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(t.card, 18 * dp)
        setPadding(px(18), px(18), px(18), px(18))
    }
    private fun card(title: String, help: String? = null, block: LinearLayout.() -> Unit) {
        val c = makeCard().apply {
            addView(label(title, 17f, t.accent, true))
            if (help != null) addView(label(help, 14f, t.muted).apply { setPadding(0, px(6), 0, 0) })
        }
        c.block()
        body.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(12) })
    }
    private fun LinearLayout.item(v: View, top: Int = 10) = addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(top) })
    private fun LinearLayout.hint(text: String) = item(label(text, 14f, t.muted).apply { setPadding(px(2), px(4), px(2), px(2)) }, 8)
    private fun LinearLayout.field(hintText: String, secret: Boolean) = EditText(this@MainActivity).apply {
        val c = Themes.current()
        hint = hintText; setHintTextColor(c.muted); setTextColor(c.text)
        background = rounded(c.field, 12 * dp, px(1), c.outline)
        setPadding(px(14), px(12), px(14), px(12))
        inputType = InputType.TYPE_CLASS_TEXT or if (secret) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        if (secret && android.os.Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        item(this)
    }
    private fun makeActionButton(text: String, primary: Boolean = true, go: () -> Unit) = Button(this).apply {
        val c = Themes.current()
        this.text = text; isAllCaps = false; textSize = 15f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (primary) c.onAccent else c.accent)
        background = rounded(if (primary) c.accent else Color.TRANSPARENT, 12 * dp, px(1), if (primary) c.accent else c.outline)
        setPadding(px(14), px(10), px(14), px(10))
        setOnClickListener { go() }
    }
    private fun LinearLayout.actionButton(text: String, primary: Boolean = true, go: () -> Unit) = item(makeActionButton(text, primary, go))
    private fun pill(text: String, primary: Boolean = false, go: () -> Unit) = TextView(this).apply {
        val c = Themes.current()
        this.text = text; textSize = 13f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (primary) c.onAccent else c.accent)
        setPadding(px(10), px(7), px(10), px(7))
        background = rounded(if (primary) c.accent else c.field, 10 * dp, px(1), if (primary) c.accent else c.outline)
        setOnClickListener { go() }
    }
    private fun LinearLayout.statusRow(title: String, subtitle: String? = null, state: String, ok: Boolean, go: () -> Unit) {
        val c = Themes.current()
        val row = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(px(14), px(12), px(14), px(12))
            background = rounded(c.field, 12 * dp)
            isClickable = true
            val texts = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(label(title, 16f, c.text, true))
            if (subtitle != null) texts.addView(label(subtitle, 13f, c.muted).apply { setPadding(0, px(2), 0, 0) })
            addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            addView(label(state, 14f, if (ok) c.success else c.warn, true))
            setOnClickListener { go() }
        }
        item(row, 8)
    }
    private fun LinearLayout.switchRow(text: String, checked: Boolean, set: (Boolean) -> Unit) {
        val c = Themes.current()
        val s = Switch(this@MainActivity).apply {
            this.text = text; textSize = 15f; setTextColor(c.text); isChecked = checked; minHeight = px(48)
            thumbDrawable?.setTintList(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), IntArray(0)), intArrayOf(c.onAccent, c.card)))
            trackDrawable?.setTintList(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), IntArray(0)), intArrayOf(c.accent, c.outline)))
            setOnCheckedChangeListener { _, v -> set(v) }
        }
        item(s, 6)
    }
    private fun LinearLayout.spinner(items: List<String>, selected: Int, onPick: (Int) -> Unit) = Spinner(this@MainActivity).apply {
        val c = Themes.current()
        adapter = object : ArrayAdapter<String>(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items) {
            override fun getView(pos: Int, v: View?, parent: ViewGroup): View = (super.getView(pos, v, parent) as TextView).apply {
                setTextColor(c.text); textSize = 15f
            }
            override fun getDropDownView(pos: Int, v: View?, parent: ViewGroup): View = (super.getDropDownView(pos, v, parent) as TextView).apply {
                setTextColor(c.text); setBackgroundColor(c.card); setPadding(px(14), px(12), px(14), px(12))
            }
        }
        setSelection(selected)
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) { onPick(i) }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        item(this)
    }.also { lastSpinner = it }

    private fun themeTile(id: String, name: String): View {
        val c = Themes.current()
        val chosen = config.theme == id
        val th = Themes.byId(id)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(10), px(10), px(10), px(10))
            background = rounded(if (chosen) tint(c.accent, 0x20) else c.field, 12 * dp, px(1), if (chosen) c.accent else c.outline)
            setOnClickListener { pickTheme(id) }
            val preview = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(Color.TRANSPARENT)
            }
            val bg = View(this@MainActivity).apply {
                background = if (id == Themes.SYSTEM) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Themes.byId("midnight").bg, Themes.byId("daylight").bg)).apply {
                    cornerRadii = floatArrayOf(6 * dp, 6 * dp, 0f, 0f, 0f, 0f, 6 * dp, 6 * dp)
                } else rounded(th.bg, 6 * dp)
            }
            val card = View(this@MainActivity).apply { background = rounded(if (id == Themes.SYSTEM) Themes.byId("daylight").card else th.card, 6 * dp) }
            val accent = FrameLayout(this@MainActivity).apply {
                background = rounded(th.accent, 6 * dp)
                addView(View(this@MainActivity).apply {
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Overlay.CURSOR); setStroke(px(1), Color.WHITE) }
                }, FrameLayout.LayoutParams(px(10), px(10), Gravity.CENTER))
            }
            listOf(bg, card, accent).forEach { v ->
                preview.addView(v, LinearLayout.LayoutParams(0, px(38), 1f).apply { if (preview.childCount > 0) leftMargin = px(4) })
            }
            addView(preview)
            addView(label(if (chosen) "$name  ✓" else name, 13f, if (chosen) c.accent else c.text, chosen).apply {
                setPadding(0, px(8), 0, 0)
            })
        }
    }

    private fun dialog(title: String) = AlertDialog.Builder(this, if (t.dark) android.R.style.Theme_Material_Dialog else android.R.style.Theme_Material_Light_Dialog).setTitle(title)

    private fun focusField(v: View) {
        val pos = IntArray(2); val base = IntArray(2)
        v.getLocationOnScreen(pos); body.getLocationOnScreen(base)
        scroll.smoothScrollTo(0, (scroll.scrollY + pos[1] - base[1] - px(60)).coerceAtLeast(0))
        v.requestFocus()
    }
    private fun pageDelayed(go: () -> Unit) = body.postDelayed(go, 500)

    private companion object {
        val TABS = arrayOf("Setup", "Automations", "Privacy", "Settings")
    }
}
