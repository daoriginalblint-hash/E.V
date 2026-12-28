package com.forkedlab.ev

import com.forkedlab.ev.core.Act
import com.forkedlab.ev.core.Commands
import com.forkedlab.ev.core.Protocol
import com.forkedlab.ev.core.Skills
import org.junit.Assert.*
import org.junit.Test

class SkillsTest {
    private fun act(s: String) = Commands.parse(s)?.act

    @Test fun whatsappUsesSearchBarAndFirstResultWithoutVision() {
        assertEquals(Act.Script(listOf(
            "OPEN WhatsApp", "TYPE \"Search\" | Anna", "PICK Anna", "TYPE field 1 | I am running late", "TAP \"Send\"",
        )), act("send Anna a message on WhatsApp saying I am running late"))

        assertEquals(Act.Script(listOf(
            "OPEN WhatsApp", "TYPE \"Search\" | Mom", "PICK Mom",
        )), act("open whatsapp chat with Mom"))

        val lines = (act("message Anna on whatsapp saying Hi") as Act.Script).lines
        assertFalse(lines.any { "LOOK" in it })
        lines.forEach { assertNotNull("$it should be a valid protocol line", Protocol.parse(it)) }
    }

    @Test fun mapsSkillCoversTravelAndPlaces() {
        assertEquals(Act.Phone("MAPS", "the airport"), act("take me to the airport"))
        assertEquals(Act.Phone("MAPS", "w|the station"), act("walk to the station"))
        assertEquals(Act.Phone("MAPS", "b|Central Park"), act("cycle to Central Park"))
        assertEquals(Act.Phone("MAPS", "r|downtown"), act("navigate by train to downtown"))
        assertEquals(Act.Phone("MAPS", "Home"), act("navigate home"))
        assertEquals(Act.Phone("MAPS_SEARCH", "the Eiffel Tower"), act("show me the Eiffel Tower on maps"))
        assertEquals(Act.Phone("MAPS_SEARCH", "pharmacy near me"), act("find the nearest pharmacy"))
    }

    @Test fun commonAppSkills() {
        assertEquals(Act.Phone("MAIL", "anna@example.com |  | See you soon"), act("send an email to anna@example.com saying See you soon"))
        assertEquals(Act.Script(listOf(
            "OPEN Messages", "TYPE \"Search\" | Anna", "PICK Anna", "TYPE field 1 | On my way", "TAP \"Send\"",
        )), act("text Anna by sms saying On my way"))
        assertEquals(Act.Script(listOf("OPEN Samsung Notes", "TAP \"New note\"", "TYPE | Buy milk")), act("write down Buy milk"))
        assertEquals(Act.Phone("SPOTIFY", "lofi beats"), act("play lofi beats on spotify"))
        assertEquals(Act.Phone("DIAL", "555 0100"), act("dial 555 0100"))
        assertEquals(Act.Script(listOf("DIAL 555 0100", "TAP \"Call\"")), act("call 555 0100"))
        assertEquals(Act.Phone("CONTACTS", "Anna"), act("open the contact card for Anna"))
        assertEquals(Act.Phone("CALENDAR", "today"), act("check my calendar for today"))
        assertEquals(Act.Phone("WIFI"), act("open the wifi settings"))
        assertEquals(Act.Phone("BLUETOOTH"), act("open bluetooth settings"))
    }

    @Test fun generatedLinesAndPromptStayVisionFree() {
        val phrases = listOf(
            "send Anna a message on WhatsApp saying Hi", "text Anna by sms saying Hi",
            "write down Buy milk", "find shopping in my notes", "call 555 0100",
        )
        phrases.forEach { p ->
            val a = (act(p) ?: org.junit.Assert.fail("no skill for $p")) as Act.Script
            a.lines.forEach { assertNotNull("$p: $it", Protocol.parse(it)) }
        }
        val prompt = Skills.prompt() + Prompts.SYSTEM
        assertTrue(prompt.contains("WhatsApp"))
        assertTrue(prompt.contains("Google Maps"))
        assertTrue(prompt.contains("PICK"))
        assertTrue(prompt.contains("Never LOOK"))
    }
}
