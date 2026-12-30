package com.gathin.tvhome

import android.content.Context
import android.text.format.DateFormat
import android.view.View
import android.view.ViewGroup
import android.widget.TextClock

object ClockFormat {
    @JvmStatic
    fun apply(root: View, mode: String?) {
        if (mode != "12" && mode != "24") return
        when (root) {
            is TextClock ->
                if (mode == "12") root.format24Hour = root.format12Hour
                else root.format12Hour = root.format24Hour
            is ViewGroup -> for (i in 0 until root.childCount) apply(root.getChildAt(i), mode)
        }
    }

    @JvmStatic
    fun is24(ctx: Context?, mode: String?): Boolean =
        when (mode) {
            "24" -> true
            "12" -> false
            else -> DateFormat.is24HourFormat(requireNotNull(ctx))
        }
}
