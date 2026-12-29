package com.gathin.tvhome

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue

object UiFont {
    /** Font resources can resolve to a system family for locales outside Outfit's coverage. */
    @JvmStatic fun get(context: Context, fontString: Int): Typeface {
        val value = TypedValue()
        context.resources.getValue(fontString, value, true)
        val name = value.string.toString()
        return if (name.startsWith("res/")) context.resources.getFont(value.resourceId)
               else Typeface.create(name, Typeface.NORMAL)
    }
}
