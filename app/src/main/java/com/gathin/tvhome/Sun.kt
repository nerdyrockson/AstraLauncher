package com.gathin.tvhome

import java.time.LocalDate
import java.time.ZoneId

/**
 * Sunrise and sunset for a place, computed offline with NOAA's general solar position equations
 * (accurate to a few minutes, which is plenty for a backdrop). Pure maths, no Android types, so it
 * runs in JVM tests; no network and no location permission, the place comes from config.xml.
 */
final internal class Sun {

    private constructor() {}

    companion object {
        /**
         * Local minutes of the day of sunrise and sunset, as {@code {sunrise, sunset}}, or null
         * when the sun does not rise or does not set that day (polar night or midnight sun).
         */
        @JvmStatic
        internal fun riseAndSet(
            date: LocalDate,
            latitude: Double,
            longitude: Double,
            zone: ZoneId,
        ): IntArray? {
            val g: Double = 2 * Math.PI / 365 * (date.getDayOfYear() - 1)
            val eqTime: Double =
                229.18 *
                    (0.000075 + 0.001868 * Math.cos(g) -
                        0.032077 * Math.sin(g) -
                        0.014615 * Math.cos(2 * g) -
                        0.040849 * Math.sin(2 * g))
            val decl: Double =
                0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) -
                    0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g) -
                    0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g)
            val lat: Double = Math.toRadians(latitude)
            // 90.833 degrees: the sun's upper edge on the horizon, with refraction.
            val cosHa: Double =
                Math.cos(Math.toRadians(90.833)) / (Math.cos(lat) * Math.cos(decl)) -
                    Math.tan(lat) * Math.tan(decl)
            if (cosHa > 1 || cosHa < -1) return null
            val ha: Double = Math.toDegrees(Math.acos(cosHa))
            val offset: Int = zone.getRules().getOffset(date.atTime(12, 0)).getTotalSeconds() / 60
            return intArrayOf(
                Math.round(720 - 4 * (longitude + ha) - eqTime + offset).toInt(),
                Math.round(720 - 4 * (longitude - ha) - eqTime + offset).toInt(),
            )
        }
    }
}
