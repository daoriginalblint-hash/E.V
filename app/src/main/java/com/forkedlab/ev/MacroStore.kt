package com.forkedlab.ev

import android.content.Context
import com.forkedlab.ev.core.Macro
import com.forkedlab.ev.core.Macros
import com.forkedlab.ev.core.Screen
import java.io.File

/** Keyword macros in the app's private folder, encrypted with an Android Keystore AES/GCM key. */
class MacroStore(ctx: Context) {
    private val file = File(ctx.filesDir, "macros.enc")
    private val vault = Vault("ev_macros")
    @Volatile var all: List<Macro> = load(); private set

    private fun load(): List<Macro> =
        runCatching { vault.decrypt(file.readText()).lines().mapNotNull(Macro::of) }.getOrDefault(emptyList())

    @Synchronized private fun save(list: List<Macro>) {
        all = list
        runCatching { file.writeText(vault.encrypt(list.joinToString("\n") { it.line() })) }
    }

    /** Re-read before every change so the settings screen and the service never overwrite each other. */
    private fun sync() { all = load() }

    @Synchronized fun add(m: Macro) {
        sync()
        save(all.filter { Screen.norm(it.keyword) != Screen.norm(m.keyword) } + m)
    }

    @Synchronized fun learn(keyword: String, steps: String, keys: String, output: String) {
        sync()
        save(all.map {
            if (Screen.norm(it.keyword) == Screen.norm(keyword)) it.copy(steps = steps, keys = keys, lastOutput = output) else it
        })
    }

    @Synchronized fun record(keyword: String, output: String) {
        sync()
        save(all.map {
            if (Screen.norm(it.keyword) == Screen.norm(keyword)) it.copy(lastOutput = output) else it
        })
    }

    @Synchronized fun remove(keyword: String): Int {
        sync()
        val q = Screen.norm(keyword)
        val drop = all.filter { Screen.norm(it.keyword) == q }
        save(all - drop)
        return drop.size
    }

    @Synchronized fun clear(): Int { sync(); val n = all.size; save(emptyList()); return n }

    fun find(words: String) = Macros.find(words, all)
}
