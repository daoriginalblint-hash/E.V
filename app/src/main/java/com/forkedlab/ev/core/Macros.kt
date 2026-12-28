package com.forkedlab.ev.core

import com.forkedlab.ev.core.Act
import com.forkedlab.ev.core.Protocol
import com.forkedlab.ev.core.Schedule

/** A keyword that triggers a learned macro: Gemini once to learn portable steps, no LLM on repeats. */
data class Macro(
    val keyword: String, val words: String,
    val steps: String = "", val keys: String = "", val lastOutput: String = "",
) {
    val learned get() = steps.isNotEmpty()

    fun line() = listOf(keyword, words, steps, keys, lastOutput)
        .joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') }

    companion object {
        fun of(line: String): Macro? {
            val p = line.split('\t')
            if (p.size != 5 || p[0].isBlank() || p[1].isBlank()) return null
            return Macro(p[0], p[1], p[2], p[3], p[4])
        }
    }
}

/** Parses spoken macro definitions and matches exact keyword invocations. */
object Macros {
    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val lead = rx("^(?:(?:please|can you|could you|would you) )+")
    private val tail = rx(" (?:please|now|for me|thanks|thank you)$")

    private fun tidy(raw: String): String {
        var t = raw.trim().trimEnd('.', '!', '?')
        while (true) {
            val n = lead.replace(tail.replace(t, ""), "")
            if (n == t) break
            t = n
        }
        return t.replace(Regex("[^\\p{L}\\p{N}@._:/+-]+"), " ").trim()
    }

    private val leadNorm = rx("^(?:(?:please|can you|could you|would you) )+")
    private val create = listOf(
        rx("^(?:when|whenever|every time) i say (.+?)(?: then | to | do | please )(.+)$"),
        rx("^(?:make|create|set|add|save) (?:a |my )?macro(?: called| named| for)? (.+?)(?: to | for | that |: )(.+)$"),
        rx("^macro (.+?)(?: to | for |: )(.+)$"),
    )

    /** "when I say morning routine do check the weather", "macro weather to check the weather". */
    fun parse(raw: String): Macro? {
        val t = tidy(raw)
        for (r in create) {
            val m = r.matchEntire(t) ?: continue
            val keyword = m.groupValues[1].trim()
            val words = m.groupValues[2].trim()
            if (keyword.isNotEmpty() && words.length > 1) return Macro(Screen.norm(keyword), words)
        }
        return null
    }

    /** True for a line that starts an app from any screen. */
    private fun opens(l: String): Boolean {
        val word = l.substringBefore(' ').uppercase()
        return when (Protocol.parse(l)) {
            is Act.Open, is Act.Url -> true
            is Act.Phone -> word in Protocol.OPENS
            else -> false
        }
    }

    /**
     * Learns a portable recipe that works from the home screen (or any other app):
     * keeps app opening and Send taps (unlike scheduled delivery), drops screen numbers,
     * and moves the first app-opening line to the front so label taps run inside the app.
     */
    fun clean(reply: String): String? {
        val lines = Schedule.clean(reply, dropDelivery = false)?.split(" ;; ") ?: return null
        val start = lines.indexOfFirst(::opens)
        val ordered = if (start > 0) listOf(lines[start]) + lines.filterIndexed { i, _ -> i != start } else lines
        return ordered.joinToString(" ;; ")
    }

    /** Matches a keyword only when said on its own or with an explicit invocation word, never inside a sentence. */
    fun find(words: String, all: List<Macro>): Macro? {
        val t = leadNorm.replace(Screen.norm(words), "")
        if (t.isEmpty()) return null
        all.firstOrNull { Screen.norm(it.keyword) == t }?.let { return it }
        val bare = rx("^(?:run|do|start|trigger|fire|say) (.+)$").matchEntire(t)?.groupValues?.get(1) ?: t.removeSuffix(" macro")
        if (bare == t && !t.endsWith(" macro")) return null
        return all.firstOrNull { Screen.norm(it.keyword) == bare.trim() }
    }
}
