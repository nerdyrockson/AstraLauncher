package com.gathin.tvhome

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

/** A bounded TV menu. Focus previews a choice, only OK commits it. */
internal class SettingsMenu(private val host: LauncherSettingsActivity) {
    private var window: PopupWindow? = null

    private fun dp(value: Int) = (value * host.resources.displayMetrics.density).roundToInt()

    private fun surface(color: Int, radius: Int) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    fun dismiss() {
        window?.dismiss()
    }

    fun show(
        anchor: View,
        names: List<String>,
        selected: Int,
        preview: ((Int) -> android.graphics.drawable.Drawable?)? = null,
        choose: (Int) -> Unit,
    ) {
        if (names.isEmpty() || !anchor.isShown || host.isFinishing || window != null) return
        val content = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        val scroll =
            ScrollView(host).apply {
                isVerticalScrollBarEnabled = true
                overScrollMode = View.OVER_SCROLL_NEVER
                isFocusable = false
                addView(
                    content,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
            }
        val start = selected.coerceIn(names.indices)
        val position = IntArray(2)
        anchor.getLocationOnScreen(position)
        val screen = anchor.rootView
        val above = position[1] - dp(16)
        val below = screen.height - position[1] - anchor.height - dp(16)
        val rowHeight = dp(45)
        val visible = ((maxOf(above, below) - dp(16)) / rowHeight).coerceIn(1, 6)
        val height = minOf(visible, names.size) * rowHeight + dp(16)
        val width = minOf(anchor.width, dp(354))
        val menu =
            PopupWindow(scroll, width, height, true).apply {
                setBackgroundDrawable(
                    LayerDrawable(arrayOf(surface(0xf21a2233.toInt(), 18), Liquid.Panel()))
                )
                elevation = dp(12).toFloat()
                isOutsideTouchable = true
                inputMethodMode = PopupWindow.INPUT_METHOD_NOT_NEEDED
                setOnDismissListener {
                    window = null
                    if (anchor.isShown && !host.isFinishing) anchor.requestFocus()
                }
            }
        scroll.setPadding(dp(8), dp(8), dp(8), dp(8))
        names.forEachIndexed { index, label ->
            val option =
                TextView(host).apply {
                    id = View.generateViewId()
                    text = label.replace('\n', ' ')
                    isFocusable = true
                    isSingleLine = true
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER_VERTICAL or Gravity.START
                    typeface = resources.getFont(R.font.outfit_medium)
                    textSize = 15f
                    setTextColor(Color.WHITE)
                    setPaddingRelative(dp(12), 0, dp(12), 0)
                    background =
                        StateListDrawable().apply {
                            addState(
                                intArrayOf(android.R.attr.state_focused),
                                surface(0xff196bca.toInt(), 11),
                            )
                            addState(
                                intArrayOf(),
                                surface(
                                    if (index == selected) 0x24ffffff else Color.TRANSPARENT,
                                    11,
                                ),
                            )
                        }
                    isSelected = index == selected
                    compoundDrawablePadding = dp(9)
                    val check =
                        if (isSelected) host.getDrawable(R.drawable.settings_check)?.mutate()
                        else null
                    check?.setTint(Color.WHITE)
                    check?.setBounds(0, 0, dp(18), dp(18))
                    setCompoundDrawablesRelative(preview?.invoke(index), null, check, null)
                    setOnClickListener {
                        menu.dismiss()
                        if (index != selected) choose(index)
                    }
                    setOnKeyListener { _, key, _ ->
                        when (key) {
                            KeyEvent.KEYCODE_DPAD_LEFT,
                            KeyEvent.KEYCODE_DPAD_RIGHT -> true
                            KeyEvent.KEYCODE_DPAD_UP -> index == 0
                            KeyEvent.KEYCODE_DPAD_DOWN -> index == names.lastIndex
                            else -> false
                        }
                    }
                }
            content.addView(option, -1, rowHeight)
        }
        window = menu
        val left =
            if (anchor.layoutDirection == View.LAYOUT_DIRECTION_RTL) position[0]
            else position[0] + anchor.width - width
        val top =
            if (height <= below) position[1] + anchor.height + dp(5)
            else position[1] - height - dp(5)
        @Suppress("RtlHardcoded")
        menu.showAtLocation(anchor, Gravity.TOP or Gravity.LEFT, left, top.coerceAtLeast(dp(6)))
        content.getChildAt(start).requestFocus()
        scroll.post { scroll.scrollTo(0, maxOf(0, start - visible / 2) * rowHeight) }
    }
}
