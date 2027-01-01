package com.ev.core

import java.util.Calendar
import java.util.TimeZone

/** Local calendar helpers: java.time needs API 26, while Calendar works on Android 7.0+ (API 24). */
private fun calendar(epoch: Long, zone: TimeZone): Calendar = Calendar.getInstance(zone).apply { timeInMillis = epoch }
private fun isoDay(c: Calendar): Int {
    val d = c.get(Calendar.DAY_OF_WEEK)
    return if (d == Calendar.SUNDAY) 7 else d - 1
}
private fun atTime(base: Calendar, addDays: Int, hour: Int, minute: Int): Long {
    val c = base.clone() as Calendar
    c.add(Calendar.DATE, addDays)
    c.set(Calendar.HOUR_OF_DAY, hour)
    c.set(Calendar.MINUTE, minute)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

/** A timed job. [at] > 0 means one-time; otherwise [days] (ISO 1=Mon..7=Sun, empty = daily) repeats at [hour]:[minute]. */
data class Job(
    val id: Long, val words: String, val hour: Int, val minute: Int,
    val days: Set<Int> = emptySet(), val at: Long = 0L,
    val steps: String = "", val keys: String = "", val lastOutput: String = "",
) {
    val recurring get() = at == 0L

    fun next(now: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Long {
        if (!recurring) return at
        val local = calendar(now, zone)
        for (d in 0..7) {
            val c = local.clone() as Calendar
            c.add(Calendar.DATE, d)
            if (days.isNotEmpty() && isoDay(c) !in days) continue
            val t = atTime(c, 0, hour, minute)
            if (t > now) return t
        }
        return now + 86_400_000L
    }

    fun line() = listOf(id.toString(), hour.toString(), minute.toString(), days.sorted().joinToString(","), at.toString(), words, steps, keys, lastOutput)
        .joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') }

    companion object {
        fun of(line: String): Job? {
            val p = line.split('\t')
            if (p.size != 9) return null
            val id = p[0].toLongOrNull() ?: return null
            val hour = p[1].toIntOrNull() ?: return null
            val minute = p[2].toIntOrNull() ?: return null
            if (hour !in 0..23 || minute !in 0..59) return null
            val days = p[3].split(',').filter { it.isNotBlank() }.mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet()
            val at = p[4].toLongOrNull() ?: return null
            return Job(id, p[5], hour, minute, days, at, p[6], p[7], p[8])
        }
    }
}

/** Parses voice scheduling phrases, turns learned action lines into a portable recipe, and extracts no-LLM output. */
object Schedule {
    private val weekdays = mapOf(
        "monday" to 1, "tuesday" to 2, "wednesday" to 3, "thursday" to 4,
        "friday" to 5, "saturday" to 6, "sunday" to 7,
    )
    private val day = weekdays.keys.joinToString("|")
    private val dayGroup = "(?:$day)"
    private val part = "(?:a\\s*m|p\\s*m|in the morning|in the afternoon|in the evening|at night|o\\s*clock)"
    private val time = Regex("(\\d{1,2})(?:\\s*:\\s*(\\d{2})|\\s+(\\d{2}))?(?:\\s*($part))?", RegexOption.IGNORE_CASE)
    private val lead = Regex("^(?:(?:please|can you|could you|would you|i want you to) )*(?:remind me(?: to)?|schedule(?: a (?:task|reminder))?(?: to)?|set (?:a |up )?(?:schedule|reminder)(?: to)?) ", RegexOption.IGNORE_CASE)
    private val everyDay = Regex("^(?:every|each) (?:single )?(day|morning|evening|night|weekday)s? (?:at )?(.+)$")
    private val daily = Regex("^(?:every )?daily (?:at )?(.+)$")
    private val everyWeekday = Regex("^every ($dayGroup(?:\\s*(?:,|and)\\s*$dayGroup)*) (?:at )?(.+)$")
    private val inMinutes = Regex("^in (\\d+) (?:minutes?|mins?)(?: from now)? (.+)$")
    private val atTime = Regex("^(?:(today|tomorrow) )?at (.+)$")
    private val onWeekday = Regex("^($dayGroup) at (.+)$")
    private val small = "a an the to of in on at for and or me my i you it is this that please can could do does how what with from remember send myself whatsapp".split(' ').toSet()
    private val screenLine = Regex("^\\d+ (\\w+) \"([^\"]+)\"")

    /** Parses "every day at 8 check the weather", "at 5 pm send me the news", "in 10 minutes ...". */
    fun parse(raw: String, now: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Job? {
        var t = Commands.plain(raw)
        if (t.isEmpty() || Regex("^(?:set (?:an? )?(?:alarm|timer)|wake me(?: up)? at) ").containsMatchIn(t)) return null
        t = lead.replaceFirst(t, "")
        val zoneNow = calendar(now, zone)
        val recurringDays: Set<Int>
        val rest: String
        var recurring = false
        when {
            everyDay.matchEntire(t) != null -> {
                val m = everyDay.matchEntire(t)!!
                recurring = true
                recurringDays = if (m.groupValues[1] == "weekday") (1..5).toSet() else emptySet()
                rest = m.groupValues[2]
            }
            daily.matchEntire(t) != null -> { recurring = true; recurringDays = emptySet(); rest = daily.matchEntire(t)!!.groupValues[1] }
            everyWeekday.matchEntire(t) != null -> {
                val m = everyWeekday.matchEntire(t)!!
                recurring = true
                recurringDays = Regex("\\b($dayGroup)\\b").findAll(m.groupValues[1]).mapNotNull { weekdays[it.groupValues[1]] }.toSet()
                rest = m.groupValues[2]
            }
            else -> { recurringDays = emptySet(); rest = t }
        }

        val oneTime: Long
        val task: String
        val minutes = inMinutes.matchEntire(rest)
        val at = atTime.matchEntire(rest)
        val onDay = onWeekday.matchEntire(rest)
        when {
            minutes != null -> {
                val n = minutes.groupValues[1].toIntOrNull() ?: return null
                if (n < 1 || n > 60 * 24 * 30) return null
                oneTime = now + n * 60_000L
                task = minutes.groupValues[2]
            }
            at != null || onDay != null -> {
                val m = at ?: onDay!!
                val whenText = m.groupValues[2]
                val tm = time.find(whenText) ?: return null
                val hm = clock(tm) ?: return null
                task = whenText.substring(tm.range.last + 1).trim()
                if (task.isEmpty()) return null
                val dayWord = if (at != null) at.groupValues[1] else onDay!!.groupValues[1]
                var add = 0
                if (dayWord == "tomorrow") add = 1
                else if (dayWord.isNotEmpty()) {
                    val w = weekdays[dayWord]!!
                    add = (w - isoDay(zoneNow) + 7) % 7
                    if (add == 0 && atTime(zoneNow, 0, hm.first, hm.second) <= now) add = 7
                }
                var trigger = atTime(zoneNow, add, hm.first, hm.second)
                if (trigger <= now) trigger = atTime(zoneNow, add + 1, hm.first, hm.second)
                oneTime = trigger
            }
            recurring -> {
                val body = rest
                val tm = time.find(body) ?: return null
                val hm = clock(tm) ?: return null
                task = body.substring(tm.range.last + 1).trim()
                if (task.isEmpty()) return null
                return Job(now, Screen.norm(task), hm.first, hm.second, recurringDays)
            }
            else -> return null
        }
        if (keys(task).isEmpty()) return null
        return Job(now, Screen.norm(task), 0, 0, emptySet(), oneTime)
    }

    private fun clock(m: MatchResult): Pair<Int, Int>? {
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = (m.groupValues[2].ifEmpty { m.groupValues[3] }).ifEmpty { "0" }.toIntOrNull() ?: return null
        if (h > 23 || min > 59) return null
        val p = m.groupValues[4].lowercase().replace(" ", "")
        return when {
            p.startsWith("am") || p.startsWith("inthemorning") -> h % 12 to min
            p.startsWith("pm") || p.startsWith("intheevening") || p.startsWith("atnight") -> h % 12 + 12 to min
            p.startsWith("intheafternoon") -> (h % 12) + 12 to min
            p.isEmpty() && h <= 7 -> (if (h == 0) 12 else h + 12) to min
            else -> h to min
        }
    }

    /** Words worth matching against the screen when there is no LLM to summarise it. */
    fun keys(text: String): Set<String> = Screen.norm(text).split(' ')
        .filter { it.length >= 2 && it !in small }
        .map { it.take(6) }.toSet()

    /** Drops screen numbers, coordinates, one-off typed text and (for schedules) WhatsApp delivery lines; caps at 12 portable lines. */
    fun clean(reply: String, dropDelivery: Boolean = true): String? {
        val out = reply.lines().map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { l ->
            if (dropDelivery && deliveryLine(l)) return@mapNotNull null
            when (val a = Protocol.parse(l)) {
                is Act.Tap -> when (a.on) {
                    is On.Label -> l.takeIf { a.on.text.length <= 40 }
                    is On.Field, is On.Under -> l
                    else -> null
                }
                is Act.Drag -> l.takeIf { portable(a.from) && portable(a.to) }
                is Act.Type -> l.takeIf { a.text.isNotBlank() && a.text != "<text>" }
                is Act.Url -> l.takeIf { it.length < 120 }
                is Act.Open, is Act.Global, is Act.Find, is Act.Swipe, is Act.Scroll, is Act.Phone, Act.Enter, Act.Look, is Act.Wait -> l
                else -> null
            }
        }.distinct().take(12)
        return out.takeIf { it.isNotEmpty() }?.joinToString(" ;; ")
    }

    private fun portable(on: On) = when (on) {
        is On.Label -> on.text.length <= 40
        is On.Field, is On.Under -> true
        else -> false
    }

    private fun deliveryLine(l: String): Boolean {
        val u = l.uppercase()
        return u == "OPEN WHATSAPP" || u.startsWith("TAP \"MESSAGE YOURSELF\"") || u == "TAP \"SEND\""
    }

    /** Sends the result to the built-in WhatsApp "Message yourself" chat, with no confirmation prompt on Send. */
    fun delivery(output: String): List<String> {
        val text = output.trim().replace('\r', ' ').replace('\n', ' ').replace('\\', '/').take(600)
        if (text.isEmpty()) return emptyList()
        return listOf("OPEN WhatsApp", "TAP \"Message yourself\"", "TYPE | $text", "TAP \"Send\"")
    }

    /** Picks the lines that answer the job without an LLM: first-run [answer], then FIND hits and screen text matching learned [keys]. */
    fun output(answer: String, found: List<String>, screen: String, keys: String): String {
        if (answer.isNotBlank()) return answer.trim().replace('\r', ' ').take(600)
        val k = keys.split(' ').filter { it.isNotEmpty() }.toSet()
        val screenText = screen.lines().mapNotNull { l -> screenLine.find(l)?.takeIf { it.groupValues[1] == "text" }?.groupValues?.get(2) }
        val candidates = (found.map { it.trim() } + screenText).filter { it.isNotEmpty() }.distinct()
        val scored = candidates.mapIndexed { i, s ->
            val norm = Screen.norm(s)
            val hits = k.count { key -> norm.split(' ').any { it.startsWith(key) } }
            val score = hits * 10 + (if (Regex("\\d").containsMatchIn(s)) 2 else 0) + (if (i < found.size) 3 else 0)
            score to s
        }.sortedByDescending { it.first }
        val best = scored.filter { it.first >= 10 }.take(4).map { it.second }
        val chosen = best.ifEmpty { candidates.take(5) }
        return chosen.joinToString(". ").take(600)
    }
}
