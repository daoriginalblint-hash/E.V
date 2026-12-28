package com.forkedlab.ev

import com.forkedlab.ev.core.Job
import com.forkedlab.ev.core.Schedule
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleTest {
    private val utc = ZoneId.of("UTC")
    private val now = ZonedDateTime.of(2026, 12, 26, 10, 0, 0, 0, utc).toInstant().toEpochMilli() // Saturday

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, utc).toInstant().toEpochMilli()

    @Test fun parsesRecurringPhrases() {
        val daily = Schedule.parse("every day at 8 check the weather", now, utc)!!
        assertTrue(daily.recurring); assertEquals(8 to 0, daily.hour to daily.minute)
        assertTrue(daily.days.isEmpty()); assertEquals("check the weather", daily.words)

        val weekly = Schedule.parse("remind me every Monday and Thursday at 5:30 take a screenshot", now, utc)!!
        assertEquals(setOf(1, 4), weekly.days); assertEquals(17 to 30, weekly.hour to weekly.minute)
        assertEquals("take a screenshot", weekly.words)

        val weekdays = Schedule.parse("every weekday at 7 am read my notifications", now, utc)!!
        assertEquals((1..5).toSet(), weekdays.days); assertEquals(7 to 0, weekdays.hour to weekdays.minute)
    }

    @Test fun parsesOneTimePhrases() {
        val today = Schedule.parse("at 5 pm check the weather", now, utc)!!
        assertFalse(today.recurring); assertEquals(at(2026, 12, 26, 17, 0), today.at)
        assertEquals("check the weather", today.words)

        val tomorrow = Schedule.parse("tomorrow at 8 30 take a screenshot", now, utc)!!
        assertEquals(at(2026, 12, 27, 8, 30), tomorrow.at)

        val soon = Schedule.parse("in 10 minutes check the weather", now, utc)!!
        assertEquals(now + 600_000L, soon.at)

        // Without am/pm, 1-7 mean pm; 8+ stay as said.
        assertEquals(at(2026, 12, 26, 18, 0), Schedule.parse("at 6 check the weather", now, utc)!!.at)
        assertEquals(at(2026, 12, 27, 8, 0), Schedule.parse("at 8 check the weather", now, utc)!!.at)
        assertEquals(at(2026, 12, 27, 10, 0), Schedule.parse("at 10 am check the weather", now, utc)!!.at)
        assertEquals(at(2026, 12, 28, 9, 0), Schedule.parse("Monday at 9 am check the weather", now, utc)!!.at)
    }

    @Test fun ignoresOrdinaryCommands() {
        for (s in listOf(
            "set an alarm for 7:30", "wake me up at 7:30", "set a timer for 10 minutes",
            "what time is it", "open Chrome and find a flight at 8", "every day at 8",
            "check the weather", "remind me to buy milk",
        )) assertNull(s, Schedule.parse(s, now, utc))
    }

    @Test fun nextOccurrencesAndStorage() {
        val daily = Schedule.parse("every day at 8 check the weather", now, utc)!!
        assertEquals(at(2026, 12, 27, 8, 0), daily.next(now, utc))
        val monday = Schedule.parse("every Monday at 9 take a screenshot", now, utc)!!
        assertEquals(at(2026, 12, 28, 9, 0), monday.next(now, utc))
        assertEquals(at(2027, 1, 4, 9, 0), monday.next(at(2026, 12, 28, 9, 0), utc))
        val one = Schedule.parse("at 5 pm check the weather", now, utc)!!
        assertEquals(one.at, one.next(now, utc))
        for (j in listOf(daily, monday, one)) assertEquals(j, Job.of(j.line()))
    }

    @Test fun cleansLearnedStepsAndBuildsDelivery() {
        val learned = Schedule.clean(listOf(
            "OPEN Chrome", "TAP 12", "TAP 300,812", "TAP \"Weather\"",
            "TYPE 4 | Berlin", "FIND temperature", "DONE It is 22 degrees",
            "OPEN WhatsApp", "TAP \"Message yourself\"", "TAP \"Send\"",
        ).joinToString("\n"))!!
        assertEquals("OPEN Chrome ;; TAP \"Weather\" ;; TYPE 4 | Berlin ;; FIND temperature", learned)

        val lines = Schedule.delivery("It's 22°C\nand sunny")
        assertEquals(listOf("OPEN WhatsApp", "TAP \"Message yourself\"", "TYPE | It's 22°C and sunny", "TAP \"Send\""), lines)
    }

    @Test fun extractsOutputWithoutAnLlm() {
        val keys = Schedule.keys("It is 22 degrees in Berlin").joinToString(" ")
        val screen = "app com.android.chrome, 620x1344\n1 button \"Back\" @20,20\n2 text \"Berlin: 22 degrees, sunny\" @100,200\n3 text \"Humidity 40 percent\" @100,300"
        assertEquals("It is 22 degrees in Berlin", Schedule.output("It is 22 degrees in Berlin", emptyList(), screen, keys))
        assertEquals("Berlin: 22 degrees, sunny", Schedule.output("", listOf("Berlin: 22 degrees, sunny"), screen, keys))
        assertEquals("Berlin: 22 degrees, sunny. 22 degrees outside", Schedule.output("", listOf("22 degrees outside"), screen, keys))
        assertEquals("Berlin: 22 degrees, sunny. Humidity 40 percent", Schedule.output("", emptyList(), screen, ""))
    }
}
