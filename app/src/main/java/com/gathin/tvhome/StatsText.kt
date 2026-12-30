package com.gathin.tvhome

import java.util.Locale
import java.util.regex.Matcher
import java.util.regex.Pattern

/** Isolate complete measurements, not individual digits, in the Hebrew stats paragraph. */
final internal class StatsText {

    companion object {
        private val MEASUREMENT: Pattern =
            Pattern.compile(
                "[0-9]+(?:[.,][0-9]+)?(?:\\s*/\\s*[0-9]+(?:[.,][0-9]+)?)?(?:\\s+(?:MB|GB)|%)"
            )

        @JvmStatic
        internal fun forLocale(text: String, locale: Locale): String {
            val language: String = locale.getLanguage()
            if (!language.equals("he") && !language.equals("iw")) return text
            val matcher: Matcher = MEASUREMENT.matcher(text)
            val isolated: StringBuffer = StringBuffer()
            while (matcher.find()) matcher.appendReplacement(
                isolated,
                Matcher.quoteReplacement("\u200E\u202A" + matcher.group() + "\u202C\u200E"),
            )
            matcher.appendTail(isolated)
            // Embeddings plus directional marks also work on TV text renderers that mishandle
            // isolates.
            return "\u200F" + isolated.toString().replace("  ·  ", "\u200F  ·  \u200F")
        }
    }
}
