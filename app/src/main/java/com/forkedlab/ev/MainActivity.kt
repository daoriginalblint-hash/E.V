package com.forkedlab.ev

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*
import com.forkedlab.ev.core.Macro
import com.forkedlab.ev.core.Macros
import com.forkedlab.ev.core.Screen
import com.forkedlab.ev.core.Skills
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@SuppressLint("SetTextI18n")
class MainActivity : Activity() {
    private lateinit var config: Config
    private lateinit var page: LinearLayout
    private val dp get() = resources.displayMetrics.density

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        // The key field is on this screen, so keep it out of screenshots and recordings.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        config = Config(this)
        page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(22), px(28), px(22), px(140)) }
        setContentView(ScrollView(this).apply { setBackgroundColor(BG); fitsSystemWindows = true; addView(page) })
    }

    override fun onResume() { super.onResume(); Skills.on = config.skills; build() }
    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) = build()

    private fun build() {
        page.removeAllViews()
        add(label("E.V", 34f, Color.WHITE, true))
        add(label("Talk to your phone and it does the tapping.", 16f, GREY))

        val mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val service = AgentService.me != null
        head("Setup")
        row("Microphone", if (mic) "Ready" else "Allow", mic) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) }
        row("Screen control", if (service) "Ready" else "Turn on", service) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        val inbox = Inbox.me != null
        row("Read notifications", if (inbox) "Ready" else "Turn on", inbox) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        add(label("For \"who is it from\", \"read the message\" and \"reply\". The phone reads messages out by itself.", 14f, GREY))
        row("Gemini API key", if (config.hasKey) "Saved" else "Missing", config.hasKey) {}
        val key = field(if (config.hasKey) "Type a new key to replace it" else "Your Gemini API key", true)
        add(key)
        add(button("Save key") { if (key.text.isNotBlank()) { config.apiKey = key.text.toString(); build() } })

        head("Try a command")
        val cmd = field("Open Chrome and find a pizza dough recipe", false)
        add(cmd)
        add(button("Run") {
            val s = AgentService.me
            if (s == null) Toast.makeText(this, "Turn on screen control first", Toast.LENGTH_SHORT).show()
            else if (cmd.text.isNotBlank()) { val t = cmd.text.toString(); moveTaskToBack(true); page.postDelayed({ s.typed(t) }, 500) }
        })

        head("App skills")
        add(label("Fixed recipes for common apps, with no Gemini call and no screenshots. Try: \"send Anna a message on WhatsApp saying Hi\" or \"walk to the station\".", 14f, GREY))
        toggle("Use app skills", config.skills) { config.skills = it; Skills.on = it }
        add(label(Skills.ALL.filter { it.guide.isNotEmpty() }.groupBy { it.app }.entries.joinToString("\n") { (app, list) ->
            "$app: ${list.distinctBy { it.name }.joinToString(", ") { it.name }}"
        }, 14f, GREY))

        head("Keyword macros")
        add(label("Say \"when I say morning routine do check the weather\", or add one below. The first run learns the steps with Gemini; later you just say the keyword, with no model, and it speaks the result.", 14f, GREY))
        val macros = AgentService.me?.macros ?: MacroStore(this)
        val def = field("keyword | what it should do", false)
        add(def)
        add(button("Save macro") {
            val raw = def.text.toString()
            val m = Macros.parse(raw) ?: raw.split('|', limit = 2).takeIf { it.size == 2 }?.let {
                val k = it[0].trim(); val w = it[1].trim()
                if (k.isNotEmpty() && w.isNotEmpty()) Macro(Screen.norm(k), w) else null
            }
            if (m == null) Toast.makeText(this, "Write: keyword | what it should do", Toast.LENGTH_SHORT).show()
            else { macros.add(m); def.text.clear(); Toast.makeText(this, "Macro saved", Toast.LENGTH_SHORT).show() }
        })
        val run = field("Run a keyword", false)
        add(run)
        add(button("Run macro") {
            val s = AgentService.me
            val k = run.text.toString().trim()
            if (s == null) Toast.makeText(this, "Turn on screen control first", Toast.LENGTH_SHORT).show()
            else if (k.isNotEmpty()) { moveTaskToBack(true); page.postDelayed({ s.typed("run $k") }, 500) }
        })

        head("Scheduled tasks")
        add(label("Say \"every day at 8 check the weather\". The first run learns the steps with Gemini; repeats run with no model and send the result to your WhatsApp.", 14f, GREY))
        val scheduler = AgentService.me?.scheduler ?: Scheduler(this)
        val jobs = scheduler.all.sortedBy { it.next() }
        if (jobs.isEmpty()) add(label("Nothing scheduled.", 14f, GREY))
        else {
            jobs.forEach { j ->
                val at = SimpleDateFormat(if (j.recurring) "EEE HH:mm" else "EEE d MMM HH:mm", Locale.US).format(Date(j.next()))
                row("${j.words} · $at", if (j.steps.isEmpty()) "new" else "learned", false) {
                    android.app.AlertDialog.Builder(this).setTitle("Cancel \"${j.words}\"?")
                        .setPositiveButton("Cancel") { _, _ -> scheduler.cancel(j.id); build() }
                        .setNegativeButton("Keep", null).show()
                }
            }
            add(button("Cancel all schedules") {
                android.app.AlertDialog.Builder(this).setTitle("Cancel all schedules?")
                    .setPositiveButton("Cancel all") { _, _ -> scheduler.cancelAll(); build() }
                    .setNegativeButton("Keep", null).show()
            })
        }

        head("Blocked apps")
        add(label("E.V will not open, read, tap, type in or answer notifications from these apps, even if you open them yourself.", 14f, GREY))
        val bl = Blocklist(this).also { Blocklist.me = it; Guard.blocklist = it }
        val blocked = bl.all.sortedBy { bl.label(it).lowercase() }
        if (blocked.isEmpty()) add(label("None yet.", 14f, GREY))
        else blocked.forEach { pkg ->
            row(bl.label(pkg), "Unblock", false) {
                android.app.AlertDialog.Builder(this).setTitle("Unblock ${bl.label(pkg)}?").setMessage(pkg)
                    .setPositiveButton("Unblock") { _, _ -> bl.remove(pkg); build() }.setNegativeButton("Keep blocked", null).show()
            }
        }
        val choices = bl.installed().filter { it.second !in blocked }
        if (choices.isNotEmpty()) {
            val pick = Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, choices.map { it.first })
            }
            add(pick)
            add(button("Block selected app") { bl.add(choices[pick.selectedItemPosition].second); build() })
        }
        val pkg = field("Or type a package name, e.g. com.example.app", false)
        add(pkg)
        add(button("Block package") { if (pkg.text.isNotBlank()) { bl.add(pkg.text.toString()); build() } })

        head("From the lock screen")
        add(label("Phone settings, Advanced features, Side button, Double press, Open app: choose \"Talk to E.V\". Two presses then wake the phone, skip the swipe and start listening. There is also a E.V button for the quick settings.", 14f, GREY))
        toggle("Listen while the screen is off, for \"unlock the phone\" (uses more battery)", config.always) { config.always = it }

        head("Memory")
        val memory = AgentService.me?.memory
        if (memory == null || memory.all.isEmpty()) add(label("Nothing yet. Say \"remember this\" after something worked, or \"remember: my bank is the blue app\".", 14f, GREY))
        else { add(label("Tap a note to read or delete it.", 14f, GREY)); memory.all.reversed().forEach { n -> row(if (n.taught) n.steps else n.words, if (n.taught) "told" else "learned", false) {
            android.app.AlertDialog.Builder(this).setMessage(if (n.taught) n.steps else n.words + "\n\n" + n.steps.replace(" ;; ", "\n")).setPositiveButton("Delete") { _, _ -> memory.drop(n); build() }.setNegativeButton("Keep", null).show() } } }

        head("Games")
        add(label("Teach it left, right, up, down and stop in your voice, then say \"game mode\". The sound stays on this phone.", 14f, GREY))
        add(button("Learn my voice") { val s = AgentService.me; if (s != null) { moveTaskToBack(true); page.postDelayed(s::teach, 500) } })

        head("How it works")
        add(Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, Config.MODELS)
            setSelection(Config.MODELS.indexOf(config.model).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) { config.model = Config.MODELS[i] }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        })
        toggle("Talk back", config.speak) { config.speak = it }
        toggle("Show the stopwatch", config.showClock) { config.showClock = it }
        toggle("Old way: one screenshot, one action", config.oldWay) { config.oldWay = it }
    }

    private fun px(v: Int) = (v * dp).toInt()
    private fun add(v: View) = page.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(8) })
    private fun head(t: String) = page.addView(label(t, 18f, Overlay.CYAN, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(28) })
    private fun label(t: String, size: Float, c: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(c); if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun box(c: Int) = GradientDrawable().apply { cornerRadius = 14 * dp; setColor(c) }
    private fun field(hintText: String, secret: Boolean) = EditText(this).apply {
        hint = hintText; setHintTextColor(0xFF64748B.toInt()); setTextColor(Color.WHITE)
        background = box(CARD); setPadding(px(14), px(14), px(14), px(14))
        inputType = InputType.TYPE_CLASS_TEXT or if (secret) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        if (secret) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }
    private fun button(t: String, go: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; textSize = 16f; setTextColor(BG); background = box(Overlay.CYAN); setOnClickListener { go() }
    }
    private fun row(t: String, state: String, ok: Boolean, go: () -> Unit) = add(LinearLayout(this).apply {
        background = box(CARD); setPadding(px(14), px(14), px(14), px(14))
        addView(label(t, 16f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f))
        addView(label(state, 16f, if (ok) Overlay.LIME else 0xFFFACC15.toInt(), true), ViewGroup.LayoutParams(-2, -2))
        if (!ok) setOnClickListener { go() }
    })
    private fun toggle(t: String, v: Boolean, set: (Boolean) -> Unit) = add(Switch(this).apply {
        text = t; textSize = 16f; setTextColor(Color.WHITE); isChecked = v; minHeight = px(48); setOnCheckedChangeListener { _, c -> set(c) }
    })

    private companion object { const val BG = 0xFF0B0F14.toInt(); const val CARD = 0xFF151C25.toInt(); const val GREY = 0xFF94A3B8.toInt() }
}
