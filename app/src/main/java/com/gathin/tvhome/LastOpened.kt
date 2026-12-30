package com.gathin.tvhome

import android.content.Context
import android.text.format.DateUtils
import java.util.Locale

/** Records only launches from Astra, without requesting device-wide usage history. */
object LastOpened {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("last_opened", Context.MODE_PRIVATE)

    @JvmStatic
    fun record(ctx: Context, pkg: String?) {
        if (pkg != null) prefs(ctx).edit().putLong(pkg, System.currentTimeMillis()).apply()
    }

    @JvmStatic
    fun get(ctx: Context, pkg: String?) = if (pkg == null) 0L else prefs(ctx).getLong(pkg, 0L)

    @JvmStatic
    fun describe(ctx: Context, timestamp: Long): String {
        val now = System.currentTimeMillis()
        val time = minOf(timestamp, now - DateUtils.MINUTE_IN_MILLIS)
        if (now - time < DateUtils.HOUR_IN_MILLIS) {
            return DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS)
                .toString()
        }
        val day = DateUtils.getRelativeTimeSpanString(time, now, DateUtils.DAY_IN_MILLIS).toString()
        val label = dayLabel(day, Locale.getDefault().language)
        return "$label, " + DateUtils.formatDateTime(ctx, time, DateUtils.FORMAT_SHOW_TIME)
    }

    internal fun dayLabel(day: String, language: String) =
        if (language == "en" && (day.startsWith("Yesterday") || day.startsWith("Today")))
            day.replaceFirstChar { it.lowercaseChar() }
        else day
}
