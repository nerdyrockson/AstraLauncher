package com.gathin.tvhome

import android.content.res.Resources
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * A festive skin set by a theme's config.json: {@code festival} (or {@code seasonal_skin}), {@code
 * festival_until}, {@code greeting} and {@code accent_color}. While it is active the pills get
 * festive icons (a diya for the network, a bell for Inputs, a marigold for Settings; for {@code
 * halloween} a jack-o'-lantern, a bat and a ghost; for {@code christmas} fairy lights, the bell and
 * a tree; for {@code new-year} gold fairy lights, the bell and a star), the greeting is replaced
 * and the focus glow takes the accent colour. It switches itself off after {@code festival_until},
 * so nobody has to remember to undo it.
 */
final internal class Festival {

    /** Lower-case festival name, or "" for none. */
    @JvmField internal val name: String

    /** Last day the skin shows, inclusive; null for no end date. */
    @JvmField internal val until: LocalDate?

    /** Text that replaces the time-of-day greeting; "" uses the festival's own default. */
    @JvmField internal val greeting: String

    /** Focus glow colour as 0xAARRGGBB, or 0 for {@link #DEFAULT_ACCENT}. */
    @JvmField internal val accent: Int

    private constructor(name: String, until: LocalDate?, greeting: String, accent: Int) {
        this.name = name
        this.until = until
        this.greeting = greeting
        this.accent = accent
    }

    /** Whether the skin shows today. */
    internal fun active(today: LocalDate): Boolean {
        return !name.isEmpty() && (until == null || !today.isAfter(until))
    }

    /** The greeting to show while active, or "" to keep the normal time-of-day greeting. */
    internal fun greetingText(res: Resources?): String {
        if (!greeting.isEmpty()) return greeting
        when (name) {
            "dussehra" -> {
                return res!!.getString(R.string.festival_dussehra_greeting)
            }
            "diwali" -> {
                return res!!.getString(R.string.festival_diwali_greeting)
            }
            HALLOWEEN -> {
                return res!!.getString(R.string.festival_halloween_greeting)
            }
            CHRISTMAS -> {
                return res!!.getString(R.string.festival_christmas_greeting)
            }
            NEW_YEAR -> {
                return res!!.getString(R.string.festival_new_year_greeting)
            }
            else -> {
                return ""
            }
        }
    }

    internal fun accentColor(): Int {
        if (accent != 0) return accent
        return if (isHalloween()) PUMPKIN else DEFAULT_ACCENT
    }

    /** Whether this is the Halloween skin rather than the diya, bell and marigold. */
    internal fun isHalloween(): Boolean {
        return HALLOWEEN.equals(name)
    }

    /**
     * Whether this is a winter skin (Christmas or New Year) rather than the diya, bell and
     * marigold.
     */
    internal fun isWinter(): Boolean {
        return CHRISTMAS.equals(name) || NEW_YEAR.equals(name)
    }

    /** Whether this is the New Year skin: gold lights, a star and confetti. */
    internal fun isNewYear(): Boolean {
        return NEW_YEAR.equals(name)
    }

    companion object {
        @JvmField internal val NONE: Festival = Festival("", null, "", 0)

        /** Warm diya gold, the accent when a theme names a festival but no colour. */
        @JvmField internal val DEFAULT_ACCENT: Int = 0xFFFFB23C.toInt()

        /**
         * The festival with its own skin (jack-o'-lantern, bat, ghost, bats on the first Home)
         * instead of the diya's.
         */
        @JvmField internal val HALLOWEEN: String = "halloween"

        /**
         * The winter skins: fairy lights, the bell, and a tree (Christmas) or a star (New Year),
         * with snow or confetti.
         */
        @JvmField internal val CHRISTMAS: String = "christmas"
        @JvmField internal val NEW_YEAR: String = "new-year"

        /** Pumpkin orange, Halloween's accent when the theme names no colour. */
        @JvmField internal val PUMPKIN: Int = 0xFFFF7A1A.toInt()

        /**
         * Builds the skin from raw config values. Anything malformed turns the skin off rather than
         * leaving a festival on the screen forever: an unreadable end date or an empty name gives
         * {@link #NONE}.
         */
        @JvmStatic
        internal fun parse(
            name: String?,
            until: String?,
            greeting: String,
            accent: String,
        ): Festival {
            val n: String = if (name == null) "" else name.trim().toLowerCase(Locale.ROOT)
            if (n.isEmpty() || n.length > 40) return NONE
            var end: LocalDate? = null
            if (until != null && !until.trim().isEmpty()) {
                try {
                    end = LocalDate.parse(until.trim())
                } catch (e: DateTimeParseException) {
                    return NONE
                }
            }
            val g: String = if (greeting == null) "" else Cards.cleanLabel(greeting, "")
            return Festival(n, end, g, parseColor(accent))
        }

        /** {@code #RRGGBB} to an opaque colour, anything else to 0. */
        @JvmStatic
        internal fun parseColor(s: String?): Int {
            if (s == null) return 0
            val t: String = s.trim()
            if (!t.matches(Regex("#[0-9A-Fa-f]{6}"))) return 0
            return 0xFF000000.toInt() or Integer.parseInt(t.substring(1), 16)
        }
    }
}
