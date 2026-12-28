package com.forkedlab.ev.core

/** A vision-free app recipe: label-based protocol lines or direct intents, never LOOK or screenshots. */
data class Skill(
    val app: String, val name: String, val guide: String,
    val patterns: List<Regex> = emptyList(),
    val build: ((MatchResult) -> Act?)? = null,
) {
    fun match(t: String): Commands.Hit? = build?.let { b ->
        patterns.firstNotNullOfOrNull { r ->
            r.matchEntire(t)?.let { m -> b(m)?.let { Commands.Hit(it, true) } }
        }
    }
}

/**
 * Shortcuts for the apps people use most: search bar, first result, label-based taps, or a direct
 * Android intent. None of these need a screenshot or LOOK. The same recipes are in the prompt for
 * the longer things that still go through Gemini.
 */
object Skills {
    private fun esc(s: String) = s.trim().replace('\\', '/').replace('\n', ' ').replace('\r', ' ')
    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val lead = rx("^(?:(?:please|can you|could you|would you|i want you to) )+")
    private val tail = rx(" (?:please|now|right now|for me|thanks|thank you)$")

    /** Like [Commands.plain], but keeps capitals, email addresses and apostrophes for names and message text. */
    private fun clean(raw: String): String {
        var t = raw.trim().trimEnd('.', '!', '?')
        while (true) {
            val n = lead.replace(tail.replace(t, ""), "")
            if (n == t) break
            t = n
        }
        return t.replace(Regex("[^\\p{L}\\p{N}@._:/+-]+"), " ").trim()
    }

    private val whatsapp = Skill(
        "WhatsApp", "send a message or open a chat",
        "To message someone: OPEN WhatsApp, TYPE \"Search\" | <name>, PICK <name> (first result), TYPE field 1 | <text>, TAP \"Send\". To open a chat, stop after PICK. To read chats use FIND with a name or key word. Never LOOK.",
        listOf(
            rx("^(?:send|text|message) (.+?)(?: a (?:message|text))? (?:on|via|in|over) whatsapp(?: saying|:|,) (.+)$"),
            rx("^(?:send|text|message) (?:a |an )?(?:whatsapp )?(?:message|text)(?: to)? (.+?)(?: saying|:|,) (.+)$"),
            rx("^(?:whatsapp|message|text) (.+?) saying (.+)$"),
            rx("^send (?:a )?whatsapp(?: message)? to (.+?)(?: saying|:|,) (.+)$"),
        ),
    ) { m ->
        val name = esc(m.groupValues[1]); val text = esc(m.groupValues[2])
        if (name.isEmpty() || text.isEmpty()) null
        else Act.Script(listOf("OPEN WhatsApp", "TYPE \"Search\" | $name", "PICK $name", "TYPE field 1 | $text", "TAP \"Send\""))
    }

    private val whatsappOpen = Skill(
        "WhatsApp", "open a chat", "",
        listOf(rx("^(?:open|go to) (?:whatsapp chat with |whatsapp )(.+)$"), rx("^whatsapp (.+)$")),
    ) { m ->
        val name = esc(m.groupValues[1])
        Act.Script(listOf("OPEN WhatsApp", "TYPE \"Search\" | $name", "PICK $name"))
    }

    private val mapsGuide = "Use MAPS <place> to start turn-by-turn navigation (MAPS d|w|b|r|<place> picks driving, walking, bicycling or transit). Use MAPS_SEARCH <place> to show a place or search nearby. Read an ETA or address with FIND. Never LOOK or tap through Maps."

    private val mapsDirections = Skill(
        "Google Maps", "directions and navigation", mapsGuide,
        listOf(rx("^(navigate|directions|drive|walk|cycle|bike|take me)(?: (?:by|on|using|with) (car|driving|walking|bike|bicycling|cycling|transit|train|public transport|bus))? (?:to|towards) (.+)$")),
    ) { m ->
        val verb = m.groupValues[1].lowercase(); val via = m.groupValues[2].lowercase()
        val mode = when {
            via == "walking" || verb == "walk" -> "w"
            via in setOf("bike", "bicycling", "cycling") || verb in setOf("bike", "cycle") -> "b"
            via in setOf("transit", "train", "public transport", "bus") -> "r"
            else -> "d"
        }
        val dest = when (m.groupValues[3].lowercase().trim()) {
            "home", "my home", "house" -> "Home"
            "work", "my work", "office" -> "Work"
            else -> esc(m.groupValues[3])
        }
        val explicit = via.isNotEmpty() || verb in setOf("walk", "bike", "cycle")
        if (dest.isEmpty()) null else Act.Phone("MAPS", if (explicit) "$mode|$dest" else dest)
    }

    private val mapsHome = Skill(
        "Google Maps", "navigation home or to work", "",
        listOf(rx("^(?:navigate|take me|go)(?: me)? (home|work)$")),
    ) { m -> Act.Phone("MAPS", m.groupValues[1].replaceFirstChar { it.uppercase() }) }

    private val mapsPlace = Skill(
        "Google Maps", "place search", "",
        listOf(rx("^(?:find|search (?:for)?|where is|look up|show me) (.+?) (?:on|in) (?:google )?maps$")),
    ) { m -> Act.Phone("MAPS_SEARCH", esc(m.groupValues[1])) }

    private val mapsNearby = Skill(
        "Google Maps", "nearby search", "",
        listOf(rx("^(?:find|show me|where (?:is|are)|look for) (?:the )?(?:nearest|nearby|closest) (.+?)(?: (?:near me|around me))?$")),
    ) { m -> Act.Phone("MAPS_SEARCH", esc(m.groupValues[1]) + " near me") }

    private val gmail = Skill(
        "Gmail", "send and read email",
        "Use MAIL to|<subject>|<body> for an email address (it opens a filled compose). For a named person: OPEN Gmail, TAP \"Compose\", TYPE \"To\" | <name>, PICK <name>, TYPE \"Subject\" | <subject>, TYPE field 3 | <text>. To find mail use TAP \"Search in mail\" and TYPE | <words>, then FIND. Never LOOK.",
        listOf(rx("^(?:send|write|compose) (?:an? )?e ?mail(?: to (\\S+@\\S+\\.\\S+))?(?: saying|:| about) (.+)$")),
    ) { m ->
        val to = m.groupValues[1]; val body = esc(m.groupValues[2])
        if (body.isEmpty()) null else Act.Phone("MAIL", "$to |  | $body")
    }

    private val sms = Skill(
        "Messages", "send an SMS / text message",
        "To text someone: OPEN Messages, TYPE \"Search\" | <name>, PICK <name>, TYPE field 1 | <text>, TAP \"Send\". Never LOOK.",
        listOf(rx("^(?:send|text|message) (.+?)(?: a (?:message|text))? (?:by|via|on|over) (?:sms|text message|messages)(?: saying|:|,) (.+)$")),
    ) { m ->
        val name = esc(m.groupValues[1]); val text = esc(m.groupValues[2])
        if (name.isEmpty() || text.isEmpty()) null
        else Act.Script(listOf("OPEN Messages", "TYPE \"Search\" | $name", "PICK $name", "TYPE field 1 | $text", "TAP \"Send\""))
    }

    private val notes = Skill(
        "Samsung Notes", "write and find notes",
        "To write a note: OPEN Samsung Notes, TAP \"New note\", TYPE | <text>. To find one: OPEN Samsung Notes, FIND <words>. Never LOOK.",
        listOf(
            rx("^(?:write down|note down|save a note(?: saying|:)?|take a note(?: saying|:)?|write(?! an? (?:e ?mail|message|text|sms|letter|note|review|post)\\b)) (.+ .+)$"),
            rx("^(?:find|search) (.+?) in (?:my )?(?:samsung )?notes$"),
        ),
    ) { m ->
        if (m.groupValues[0].startsWith("find ", true) || m.groupValues[0].startsWith("search ", true))
            Act.Script(listOf("OPEN Samsung Notes", "FIND " + esc(m.groupValues[1])))
        else Act.Script(listOf("OPEN Samsung Notes", "TAP \"New note\"", "TYPE | " + esc(m.groupValues[1])))
    }

    private val spotify = Skill(
        "Spotify", "play or search music",
        "Use SPOTIFY <words> to open search results; never LOOK.",
        listOf(rx("^(?:play|search (?:for)?) (.+?) on spotify$")),
    ) { m -> Act.Phone("SPOTIFY", m.groupValues[1].trim()) }

    private val dialer = Skill(
        "Phone", "dial a number or call someone",
        "Use DIAL <number> to fill the dialer (never calls by itself); add TAP \"Call\" when they asked to call, and let the on-phone check confirm it. Never LOOK.",
        listOf(rx("^dial ([\\d+*# -]{3,})$"), rx("^call ([\\d+*# -]{3,})$")),
    ) { m -> if (m.groupValues[0].startsWith("call ", true)) Act.Script(listOf("DIAL ${m.groupValues[1]}", "TAP \"Call\"")) else Act.Phone("DIAL", m.groupValues[1]) }

    private val contacts = Skill(
        "Contacts", "open a contact",
        "Use CONTACTS <name> to open a contact card directly. Never LOOK.",
        listOf(rx("^(?:open|show|find|look up) (?:the )?(?:contact(?: card)?(?: for| of)?|card for) (.+)$")),
    ) { m -> Act.Phone("CONTACTS", m.groupValues[1].trim()) }

    private val calendar = Skill(
        "Calendar", "check the calendar",
        "Use CALENDAR to open events directly, then FIND <words> to read them. Never LOOK.",
        listOf(rx("^(?:open|show|check) (?:my )?(?:calendar|schedule)(?: for (today|tomorrow))?$")),
    ) { m -> Act.Phone("CALENDAR", m.groupValues[1]) }

    private val settings = Skill(
        "Settings", "Wi-Fi and Bluetooth panels",
        "Use WIFI or BLUETOOTH to open those Settings panels directly; never LOOK.",
        listOf(rx("^(?:open|go to|show) (?:the )?(wi ?fi|bluetooth) settings$")),
    ) { m -> Act.Phone(if (m.groupValues[1].startsWith("b", true)) "BLUETOOTH" else "WIFI") }

    /** Apps handled by [Commands] or by prompt guidance only. */
    private val guides = listOf(
        Skill("Chrome", "web search", "Use URL https://www.google.com/search?q=... or the address directly; never LOOK on a web page."),
        Skill("Camera", "take a photo", "Use OPEN Camera then TAP \"Take picture\"; never LOOK."),
        Skill("Clock", "timer and alarm", "Use TIMER or ALARM; never LOOK."),
        Skill("YouTube", "find a video", "Use YOUTUBE <words>; never LOOK."),
        Skill("Google Translate", "translate text", "Use OPEN Translate, TYPE field 1 | <text>, then read the result from the screen list or FIND; never LOOK."),
        Skill("Google Drive", "find a file", "Use OPEN Drive, TYPE \"Search\" | <name>, ENTER, then FIND; never LOOK."),
        Skill("Photos", "find a picture", "Use OPEN Photos, then FIND <words> or TAP a labelled album; never LOOK."),
    )

    val ALL = listOf(sms, whatsapp, whatsappOpen, mapsDirections, mapsHome, mapsPlace, mapsNearby, gmail, notes, spotify, dialer, contacts, calendar, settings) + guides

    /** Configurable in Settings: when off, phrases go to Gemini as before. */
    @Volatile var on = true

    /** Matches a spoken phrase to a deterministic, vision-free action. */
    fun parse(words: String): Commands.Hit? {
        if (!on) return null
        val t = clean(words)
        return ALL.firstNotNullOfOrNull { it.match(t) }
    }

    fun prompt() = ALL.filter { it.guide.isNotEmpty() }.joinToString("\n") { "- ${it.app} (${it.name}): ${it.guide}" }
}
