package com.forkedlab.ev

import com.forkedlab.ev.core.Macro
import com.forkedlab.ev.core.Macros
import com.forkedlab.ev.core.Schedule
import org.junit.Assert.*
import org.junit.Test

class MacrosTest {
    @Test fun parsesSpokenDefinitions() {
        assertEquals(Macro("morning routine", "check the weather"),
            Macros.parse("when I say morning routine do check the weather"))
        assertEquals(Macro("weather", "check the weather"),
            Macros.parse("macro weather to check the weather"))
        assertEquals(Macro("status", "take a screenshot and read the battery"),
            Macros.parse("please create a macro called status for take a screenshot and read the battery"))
        assertNull(Macros.parse("check the weather"))
        assertNull(Macros.parse("every day at 8 check the weather"))
    }

    @Test fun matchesOnlyExactKeywordsOrExplicitInvocation() {
        val all = listOf(Macro("morning routine", "check the weather"), Macro("weather", "check the weather"))
        assertEquals("morning routine", Macros.find("morning routine", all)?.keyword)
        assertEquals("morning routine", Macros.find("run morning routine", all)?.keyword)
        assertEquals("weather", Macros.find("weather macro", all)?.keyword)
        assertEquals("weather", Macros.find("please do weather", all)?.keyword)
        assertNull(Macros.find("check the weather", all))
        assertNull(Macros.find("how is the weather", all))
    }

    @Test fun roundTripsThroughStorageLine() {
        val m = Macro("good morning", "check the weather", "OPEN Weather ;; FIND temperature", "temperature", "22 degrees")
        assertEquals(m, Macro.of(m.line()))
        assertNull(Macro.of("bad line"))
        assertTrue(m.learned)
        assertFalse(Macro("weather", "check the weather").learned)
    }

    @Test fun learnedStepsStayPortableAndOutputUsesKeys() {
        val clean = Schedule.clean("OPEN Weather\nTAP 12\nTYPE | Paris\nFIND temperature\nDONE It is 22 degrees")
        assertNotNull(clean)
        assertFalse(clean!!.contains("TAP 12"))
        val keys = Schedule.keys("It is 22 degrees").joinToString(" ")
        assertEquals("It is 22 degrees", Schedule.output("It is 22 degrees", emptyList(), "", keys))
    }

    @Test fun macroKeepsAppOpeningAndStartsFromHomeScreen() {
        // Unlike schedules, macros must keep OPEN WhatsApp and TAP "Send".
        val steps = listOf("OPEN WhatsApp", "TAP 12", "TYPE \"Search\" | Anna", "PICK Anna", "TYPE field 1 | Hi", "TAP \"Send\"").joinToString("\n")
        assertEquals("OPEN WhatsApp ;; TYPE \"Search\" | Anna ;; PICK Anna ;; TYPE field 1 | Hi ;; TAP \"Send\"",
            Macros.clean(steps))

        // An OPEN written later still becomes the first line so the taps happen inside that app.
        val later = listOf("TYPE \"Search\" | Anna", "PICK Anna", "OPEN WhatsApp", "TAP \"Send\"").joinToString("\n")
        assertEquals("OPEN WhatsApp ;; TYPE \"Search\" | Anna ;; PICK Anna ;; TAP \"Send\"",
            Macros.clean(later))

        // Direct intents count as opening an app too.
        assertEquals("MAPS the airport ;; FIND duration", Macros.clean("FIND duration\nMAPS the airport"))
        assertEquals("OPEN WhatsApp ;; TAP \"Message yourself\"",
            Macros.clean("TAP \"Message yourself\"\nOPEN WhatsApp"))

        // Schedules still drop their own WhatsApp delivery lines.
        assertEquals("FIND temperature", Schedule.clean(listOf("OPEN WhatsApp", "TAP \"Message yourself\"", "FIND temperature").joinToString("\n")))
    }
}
