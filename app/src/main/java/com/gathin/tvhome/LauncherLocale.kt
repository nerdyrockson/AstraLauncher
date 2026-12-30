package com.gathin.tvhome

import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import java.util.regex.Pattern

/**
 * locale: the language the launcher shows itself in, instead of the TV's. A China-market Xiaomi
 * offers Chinese and English only, so a Vietnamese owner saw the launcher in Chinese although it is
 * translated into Vietnamese. Each activity wraps its base context here; an empty or malformed tag
 * leaves the TV's language.
 */
final internal class LauncherLocale {

    private constructor() {}

    companion object {
        // Subtags after the language, so "sr-Latn" and "ar-EG-u-nu-latn" (Arabic with Western
        // digits) pass too.
        private val TAG: Pattern = Pattern.compile("[a-z]{2,3}(-[A-Za-z0-9]{1,8})*")

        /**
         * The Locale for a config tag such as "vi", "pt-BR" or "ar-EG-u-nu-latn", or null for "" or
         * anything that is not a plain tag.
         */
        @JvmStatic
        internal fun parse(tag: String?): Locale? {
            if (tag == null || !TAG.matcher(tag.trim()).matches()) return null
            return Locale.forLanguageTag(tag.trim())
        }

        /** base with the configured language, or base itself when locale is off. */
        @JvmStatic
        internal fun wrap(base: Context): Context {
            val locale: Locale? = parse(Config.load(base).locale)
            if (locale == null) return base
            // Formatters that take no Context (the clock's date, the lunar line) follow the default
            // locale.
            Locale.setDefault(locale)
            val c: Configuration = Configuration(base.getResources().getConfiguration())
            c.setLocale(locale)
            return base.createConfigurationContext(c)
        }
    }
}
