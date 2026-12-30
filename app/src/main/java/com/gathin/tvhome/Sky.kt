package com.gathin.tvhome

/**
 * Time-of-day sky palette for the optional "sunset" backdrop (config.xml, sky_intensity).
 *
 * Pure maths, no Android types and no clock of its own: the caller passes minutes since midnight,
 * so the palette can be tested on the JVM. The colours are interpolated between a handful of anchor
 * points through the day, which is what makes the backdrop drift from night to dawn to sunset
 * instead of switching at fixed hours. Every colour stays dark enough for the white text, the hero
 * name and the dock band to keep their contrast.
 */
final internal class Sky {

    /** One anchor: a minute of the day and the values the palette takes exactly there. */
    final internal class Stop {
        @JvmField internal val minute: Int

        @JvmField internal val top: Int

        @JvmField internal val mid: Int

        @JvmField internal val bottom: Int

        /** Alpha of the sun/moon glow near the horizon, 0 to 255. */
        @JvmField internal val sun: Int

        /** Horizontal position of the glow, 0 = left edge, 1 = right edge. */
        @JvmField internal val sunX: Float

        internal constructor(minute: Int, top: Int, mid: Int, bottom: Int, sun: Int, sunX: Float) {
            this.minute = minute
            this.top = top
            this.mid = mid
            this.bottom = bottom
            this.sun = sun
            this.sunX = sunX
        }
    }

    /** The palette at one instant: the three gradient colours plus the glow. */
    final internal class Palette {
        @JvmField internal val top: Int

        @JvmField internal val mid: Int

        @JvmField internal val bottom: Int

        @JvmField internal val sun: Int

        @JvmField internal val sunX: Float

        internal constructor(top: Int, mid: Int, bottom: Int, sun: Int, sunX: Float) {
            this.top = top
            this.mid = mid
            this.bottom = bottom
            this.sun = sun
            this.sunX = sunX
        }
    }

    private constructor() {}

    companion object {
        private val NIGHT_TOP: Int = 0xFF04060E.toInt()

        private val NIGHT_MID: Int = 0xFF070C1A.toInt()

        private val NIGHT_BOTTOM: Int = 0xFF0B1326.toInt()

        // Anchors were picked around a temperate evening: full night until half past five, dawn
        // before
        // seven, the warmest glow between seven in the evening and a quarter to eight. With a
        // location
        // set, at(minute, sunrise, sunset) stretches this reference day onto the real one.
        @JvmField internal val REF_SUNRISE: Int = 450

        @JvmField internal val REF_SUNSET: Int = 1140

        private val STOPS: Array<Stop> =
            arrayOf(
                Stop(0, NIGHT_TOP, NIGHT_MID, NIGHT_BOTTOM, 0, 0.30f),
                Stop(320, NIGHT_TOP, NIGHT_MID, NIGHT_BOTTOM, 0, 0.30f),
                Stop(390, 0xFF160F2E.toInt(), 0xFF3B2352.toInt(), 0xFF8A4A6B.toInt(), 100, 0.24f),
                Stop(450, 0xFF12203F.toInt(), 0xFF5C3A63.toInt(), 0xFFD3674F.toInt(), 160, 0.30f),
                Stop(570, 0xFF0E1A33.toInt(), 0xFF1F3557.toInt(), 0xFF43648B.toInt(), 90, 0.38f),
                Stop(780, 0xFF0B1524.toInt(), 0xFF17304F.toInt(), 0xFF31587F.toInt(), 60, 0.50f),
                Stop(1020, 0xFF0D1526.toInt(), 0xFF20395C.toInt(), 0xFF4C5470.toInt(), 90, 0.62f),
                Stop(1140, 0xFF1B1030.toInt(), 0xFF6C2E52.toInt(), 0xFFE2704A.toInt(), 190, 0.76f),
                Stop(1185, 0xFF140C27.toInt(), 0xFF4A2049.toInt(), 0xFFA54A5C.toInt(), 130, 0.82f),
                Stop(1260, 0xFF0A0A1C.toInt(), 0xFF191230.toInt(), 0xFF3A1F49.toInt(), 60, 0.86f),
                Stop(1350, NIGHT_TOP, NIGHT_MID, NIGHT_BOTTOM, 0, 0.30f),
                Stop(1440, NIGHT_TOP, NIGHT_MID, NIGHT_BOTTOM, 0, 0.30f),
            )

        /**
         * The palette at {@code minuteOfDay} on a day whose sun rises at {@code sunrise} and sets
         * at {@code sunset} (minutes of the day): night, day and evening are each stretched
         * piecewise so the reference sunrise and sunset glows land on the real ones.
         */
        @JvmStatic
        internal fun at(minuteOfDay: Int, sunrise: Int, sunset: Int): Palette {
            if (sunrise <= 0 || sunset >= 1440 || sunrise >= sunset) return at(minuteOfDay)
            val m: Int = Math.max(0, Math.min(1440, minuteOfDay))
            var ref: Float
            if (m < sunrise) ref = m * REF_SUNRISE / sunrise.toFloat()
            else if (m < sunset)
                ref =
                    REF_SUNRISE +
                        (m - sunrise) * (REF_SUNSET - REF_SUNRISE) / (sunset - sunrise).toFloat()
            else ref = REF_SUNSET + (m - sunset) * (1440 - REF_SUNSET) / (1440 - sunset).toFloat()
            return at(Math.round(ref))
        }

        /** The palette at {@code minuteOfDay}, clamped to a day. */
        @JvmStatic
        internal fun at(minuteOfDay: Int): Palette {
            val m: Int = Math.max(0, Math.min(1440, minuteOfDay))
            var a: Stop = STOPS[0]
            var b: Stop = STOPS[STOPS.size - 1]
            run {
                var i: Int = 0
                while (i < STOPS.size - 1) {
                    if (m >= STOPS[i].minute && m <= STOPS[i + 1].minute) {
                        a = STOPS[i]
                        b = STOPS[i + 1]
                        break
                    }
                    i++
                }
            }
            val t: Float =
                if (b.minute == a.minute) 0f else (m - a.minute) / (b.minute - a.minute).toFloat()
            return Palette(
                lerpColor(a.top, b.top, t),
                lerpColor(a.mid, b.mid, t),
                lerpColor(a.bottom, b.bottom, t),
                lerp(a.sun, b.sun, t),
                lerp(a.sunX, b.sunX, t),
            )
        }

        /** Minute of day, 0 to 1439, of a wall clock time. */
        @JvmStatic
        internal fun minuteOfDay(hour: Int, minute: Int): Int {
            return Math.max(0, Math.min(23, hour)) * 60 + Math.max(0, Math.min(59, minute))
        }

        /** Blends two opaque ARGB colours channel by channel; {@code t} is 0 to 1. */
        @JvmStatic
        internal fun lerpColor(from: Int, to: Int, t: Float): Int {
            val f: Float = Math.max(0f, Math.min(1f, t))
            val a: Int =
                Math.round(
                    ((from ushr 24) and 0xFF) +
                        (((to ushr 24) and 0xFF) - ((from ushr 24) and 0xFF)) * f
                )
            val r: Int =
                Math.round(
                    ((from shr 16) and 0xFF) +
                        (((to shr 16) and 0xFF) - ((from shr 16) and 0xFF)) * f
                )
            val g: Int =
                Math.round(
                    ((from shr 8) and 0xFF) + (((to shr 8) and 0xFF) - ((from shr 8) and 0xFF)) * f
                )
            val b: Int = Math.round((from and 0xFF) + ((to and 0xFF) - (from and 0xFF)) * f)
            return (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        @JvmStatic
        private fun lerp(from: Int, to: Int, t: Float): Int {
            return Math.round(from + (to - from) * Math.max(0f, Math.min(1f, t)))
        }

        @JvmStatic
        private fun lerp(from: Float, to: Float, t: Float): Float {
            return from + (to - from) * Math.max(0f, Math.min(1f, t))
        }
    }
}
