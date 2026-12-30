package com.gathin.tvhome

import android.content.SharedPreferences

enum class WidgetStyle(@JvmField val label: String) {
    STUDIO("Studio"),
    ORIGINAL("Original"),
    SPOTLIGHT("Spotlight"),
    SPLIT("Split");

    internal fun next(continueWatching: Boolean): WidgetStyle =
        when (this) {
            STUDIO -> ORIGINAL
            ORIGINAL -> SPOTLIGHT
            SPOTLIGHT -> if (continueWatching) SPLIT else STUDIO
            SPLIT -> STUDIO
        }

    companion object {
        @JvmStatic
        fun read(prefs: SharedPreferences, key: String): WidgetStyle {
            val saved = prefs.getString(key + "_style", null)
            entries
                .find { it.name == saved }
                ?.let {
                    return it
                }
            if (!prefs.contains(key)) return STUDIO
            return if (prefs.getBoolean(key, true)) SPOTLIGHT else ORIGINAL
        }

        @JvmStatic
        fun cycle(prefs: SharedPreferences, key: String) {
            val next = read(prefs, key).next(key == Dashboard.SPOTLIGHT)
            prefs.edit().remove(key).putString(key + "_style", next.name).apply()
        }
    }
}
