package com.gathin.tvhome

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

public open class FestivalTest {

    @Test
    public open fun activeThroughTheLastDayInclusive() {
        val f: Festival = Festival.parse("Dussehra", "2026-10-21", "", "")
        assertTrue(f.active(DAY))
        assertTrue(f.active(DAY.plusDays(1)))
        assertFalse(f.active(DAY.plusDays(2)))
    }

    @Test
    public open fun noEndDateStaysOn() {
        assertTrue(Festival.parse("diwali", "", "", "").active(DAY.plusYears(1)))
    }

    @Test
    public open fun malformedValuesTurnTheSkinOff() {
        assertSame(Festival.NONE, Festival.parse("", "2026-10-21", "", ""))
        assertSame(Festival.NONE, Festival.parse("dussehra", "21/10/2026", "", ""))
        assertFalse(Festival.NONE.active(DAY))
    }

    @Test
    public open fun customGreetingIsSanitizedAndOverridesTheFestivalDefault() {
        assertEquals(
            "Shubho Bijoya",
            Festival.parse("dussehra", "", "  Shubho\u202E Bijoya ", "").greetingText(null),
        )
    }

    @Test
    public open fun unknownFestivalKeepsTheTimeOfDayGreeting() {
        assertEquals("", Festival.parse("onam", "", "", "").greetingText(null))
    }

    @Test
    public open fun accentFallsBackToDiyaGold() {
        assertEquals(Festival.DEFAULT_ACCENT, Festival.parse("dussehra", "", "", "").accentColor())
        assertEquals(
            0xFF102030.toInt(),
            Festival.parse("dussehra", "", "", "#102030").accentColor(),
        )
        assertEquals(
            Festival.DEFAULT_ACCENT,
            Festival.parse("dussehra", "", "", "gold").accentColor(),
        )
    }

    @Test
    public open fun halloweenHasItsOwnSkinAndPumpkinAccent() {
        val f: Festival = Festival.parse("Halloween", "2026-11-01", "", "")
        assertTrue(f.isHalloween())
        assertTrue(f.active(LocalDate.of(2026, 10, 31)))
        assertTrue(f.active(LocalDate.of(2026, 11, 1)))
        assertFalse(f.active(LocalDate.of(2026, 11, 2)))
        assertEquals(Festival.PUMPKIN, f.accentColor())
        assertEquals(
            0xFFAA5500.toInt(),
            Festival.parse("halloween", "", "", "#AA5500").accentColor(),
        )
    }

    @Test
    public open fun otherFestivalsKeepTheDiyaSkin() {
        assertFalse(Festival.parse("dussehra", "", "", "").isHalloween())
        assertFalse(Festival.parse("onam", "", "", "").isHalloween())
        assertFalse(Festival.NONE.isHalloween())
        assertFalse(Festival.parse("dussehra", "", "", "").isWinter())
        assertFalse(Festival.parse("halloween", "", "", "").isWinter())
        assertFalse(Festival.NONE.isWinter())
    }

    @Test
    public open fun christmasAndNewYearAreTheWinterSkins() {
        val xmas: Festival = Festival.parse(" Christmas ", "2027-01-07", "", "")
        assertTrue(xmas.isWinter())
        assertFalse(xmas.isNewYear())
        assertFalse(xmas.isHalloween())
        assertTrue(xmas.active(LocalDate.of(2027, 1, 7)))
        // Orthodox Christmas still has it
        assertFalse(xmas.active(LocalDate.of(2027, 1, 8)))
        assertEquals(Festival.DEFAULT_ACCENT, xmas.accentColor())

        val ny: Festival = Festival.parse("NEW-YEAR", "2027-01-03", "", "")
        assertTrue(ny.isWinter())
        assertTrue(ny.isNewYear())
        assertFalse(Festival.parse("new year", "", "", "").isWinter())
        // the name has a hyphen
    }

    companion object {
        private val DAY: LocalDate = LocalDate.of(2026, 10, 20)
    }
}
