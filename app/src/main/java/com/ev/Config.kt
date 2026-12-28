package com.ev

import android.content.Context

/** Settings. The Gemini API key is typed on the phone and stored encrypted with a key that can't leave the phone. */
class Config(ctx: Context) {
    private val p = ctx.getSharedPreferences("ev", Context.MODE_PRIVATE)
    private val vault = Vault()

    var model: String
        get() = p.getString("model", MODELS[0])!!.takeIf { it in MODELS } ?: MODELS[0]
        set(v) = p.edit().putString("model", v).apply()
    /** The old way, for the comparison: one screenshot, wait for the whole answer, one action, repeat. */
    var oldWay: Boolean
        get() = p.getBoolean("oldWay", false)
        set(v) = p.edit().putBoolean("oldWay", v).apply()
    var showClock: Boolean
        get() = p.getBoolean("clock", true)
        set(v) = p.edit().putBoolean("clock", v).apply()
    var speak: Boolean
        get() = p.getBoolean("speak", true)
        set(v) = p.edit().putBoolean("speak", v).apply()
    /** Vision-free app skills; turn off in Settings to send every phrase to Gemini instead. */
    var skills: Boolean
        get() = p.getBoolean("skills", true)
        set(v) = p.edit().putBoolean("skills", v).apply()

    /** Palette for the settings screen and the overlay; "system" follows light/dark mode. */
    var theme: String
        get() = p.getString("theme", "midnight")!!.takeIf { it == Themes.SYSTEM || Themes.ALL.any { t -> t.id == it } } ?: "midnight"
        set(v) = p.edit().putString("theme", v).apply()

    /** Keep listening with the screen off, so "unlock the phone" works. */
    var always: Boolean
        get() = p.getBoolean("always", false)
        set(v) = p.edit().putBoolean("always", v).apply()

    val hasKey get() = p.contains("key")
    var apiKey: String
        get() = p.getString("key", "")?.takeIf { it.isNotEmpty() }?.let { runCatching { vault.decrypt(it) }.getOrDefault("") } ?: ""
        set(v) {
            if (v.isBlank()) { p.edit().remove("key").apply(); return }
            p.edit().putString("key", vault.encrypt(v.trim())).apply()
        }

    companion object { val MODELS = listOf("gemini-3.5-flash-lite", "gemini-3.6-flash", "gemini-4-neon") }
}
