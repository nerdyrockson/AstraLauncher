package com.gathin.tvhome

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sunrise/sunset maths and the sky's stretch onto a real day. */
public open class SunTest {

    @Test
    public open fun vilniusWinterDayIsShortAndLate() {
        val t: IntArray = Sun.riseAndSet(LocalDate.of(2026, 12, 21), 54.69, 25.28, VILNIUS)!!
        assertTrue("sunrise " + t[0], t[0] > 8 * 60 + 30 && t[0] < 9 * 60)
        // about 08:40
        assertTrue("sunset " + t[1], t[1] > 15 * 60 + 40 && t[1] < 16 * 60 + 5)
        // about 15:55
    }

    @Test
    public open fun vilniusSummerDayIsLongInLocalSummerTime() {
        val t: IntArray = Sun.riseAndSet(LocalDate.of(2026, 6, 21), 54.69, 25.28, VILNIUS)!!
        assertTrue("sunrise " + t[0], t[0] > 4 * 60 + 30 && t[0] < 4 * 60 + 55)
        // about 04:42
        assertTrue("sunset " + t[1], t[1] > 21 * 60 + 50 && t[1] < 22 * 60 + 10)
        // about 22:00
    }

    @Test
    public open fun noSunriseOrSunsetAtThePoles() {
        assertNull(
            Sun.riseAndSet(LocalDate.of(2026, 12, 21), 78.2, 15.6, ZoneId.of("Arctic/Longyearbyen"))
        )
        assertNull(
            Sun.riseAndSet(LocalDate.of(2026, 6, 21), 78.2, 15.6, ZoneId.of("Arctic/Longyearbyen"))
        )
    }

    @Test
    public open fun skyGlowsLandOnTheRealSunriseAndSunset() {
        val sunrise: Int = 8 * 60 + 40
        val sunset: Int = 15 * 60 + 55
        assertEquals(Sky.at(Sky.REF_SUNRISE).sun, Sky.at(sunrise, sunrise, sunset).sun)
        assertEquals(Sky.at(Sky.REF_SUNSET).bottom, Sky.at(sunset, sunrise, sunset).bottom)
        assertEquals(Sky.at(0).top, Sky.at(0, sunrise, sunset).top)
        assertEquals(Sky.at(1440).top, Sky.at(1440, sunrise, sunset).top)
        // Five o'clock on that winter day is past sunset: the glow has gone down on the right,
        // where the reference day still has the sun in the afternoon sky.
        assertTrue(Sky.at(17 * 60, sunrise, sunset).sunX > Sky.at(17 * 60).sunX + 0.1f)
    }

    @Test
    public open fun theReferenceDayMapsOntoItself() {
        run {
            var m: Int = 0
            while (m <= 1440) {
                assertEquals(Sky.at(m).bottom, Sky.at(m, Sky.REF_SUNRISE, Sky.REF_SUNSET).bottom)
                m += 30
            }
        }
    }

    @Test
    public open fun nonsenseSunTimesFallBackToTheReferenceDay() {
        assertEquals(Sky.at(600).bottom, Sky.at(600, 900, 800).bottom)
        assertEquals(Sky.at(600).bottom, Sky.at(600, 0, 1440).bottom)
    }

    companion object {
        private val VILNIUS: ZoneId = ZoneId.of("Europe/Vilnius")
    }
}
