package com.gathin.tvhome

import android.graphics.Color
import android.graphics.drawable.*
import android.view.*
import android.widget.*
import java.util.function.IntConsumer

/** Step navigation stays separate from the form, so browsing never saves a setting. */
final internal class SetupRail {

    private val host: LauncherSettingsActivity

    private val tabs: Array<TextView> = arrayOfNulls<TextView>(LABELS.size) as Array<TextView>

    private val rail: LinearLayout

    private val action: View

    private var current: Int = -1

    private fun dp(n: Int): Int {
        return Math.round(n * host.getResources().getDisplayMetrics().density)
    }

    private fun box(color: Int): GradientDrawable {
        val bg: GradientDrawable = GradientDrawable()
        bg.setColor(color)
        bg.setCornerRadius((dp(11)).toFloat())
        return bg
    }

    private fun label(name: String, size: Int): TextView {
        val t: TextView = TextView(host)
        t.setText(name)
        t.setTextSize((size).toFloat())
        t.setTextColor(Color.WHITE)
        t.setTypeface(host.getResources().getFont(R.font.outfit_medium))
        t.setGravity(Gravity.CENTER_VERTICAL)
        t.setPaddingRelative(dp(11), 0, dp(9), 0)
        t.setCompoundDrawablePadding(dp(11))
        return t
    }

    internal constructor(host: LauncherSettingsActivity, select: IntConsumer) {
        this.host = host
        rail = host.findViewById(R.id.setupRail)
        action = host.findViewById(R.id.stepAction)
        val tint: GradientDrawable = box(0x4308172d)
        val r: Float = dp(24).toFloat()
        tint.setCornerRadii(floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r))
        rail.setBackground(tint)
        val title: TextView = label("Astra Launcher", 19)
        val logo: Drawable? = host.getDrawable(R.mipmap.astra_icon)
        logo!!.setBounds(0, 0, dp(34), dp(34))
        title.setCompoundDrawablesRelative(logo, null, null, null)
        rail.addView(title, -1, dp(45))
        val caption: TextView = label("SETUP", 12)
        caption.setLetterSpacing(.15f)
        caption.setTextColor(0xbeffffff.toInt())
        rail.addView(caption, -1, dp(48))
        run {
            var i: Int = 0
            while (i < tabs.size) {
                val index: Int = i
                val t: TextView = label(LABELS[i], 16).also { tabs[i] = it }
                t.setCompoundDrawablesRelative(
                    SettingsSidebar.badge(host, dp(26), COLORS[i], ICONS[i]),
                    null,
                    null,
                    null,
                )
                val bg: StateListDrawable = StateListDrawable()
                bg.addState(intArrayOf(android.R.attr.state_focused), box(0xff1379eb.toInt()))
                bg.addState(intArrayOf(android.R.attr.state_selected), box(0x35ffffff))
                t.setBackground(bg)
                t.setFocusable(true)
                t.setOnFocusChangeListener({ v, focused ->
                    run { if (focused && current != index) select.accept(index) }
                })
                t.setOnClickListener({ v ->
                    run {
                        select.accept(index)
                        action.requestFocus()
                    }
                })
                val lp: LinearLayout.LayoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
                lp.bottomMargin = dp(4)
                rail.addView(t, lp)
                i++
            }
        }
        val next: StateListDrawable = StateListDrawable()
        val focused: GradientDrawable = box(0xff0871df.toInt())
        focused.setStroke(dp(2), Color.WHITE)
        next.addState(intArrayOf(android.R.attr.state_focused), focused)
        next.addState(intArrayOf(), box(0xff1266ca.toInt()))
        host.findViewById<android.view.View>(R.id.stepNext).setBackground(next)
    }

    internal fun update(step: Int) {
        if (step == current) return
        current = step
        run {
            var i: Int = 0
            while (i < tabs.size) {
                tabs[i].setSelected(i == step)
                i++
            }
        }
        val progress = host.findViewById<LinearLayout>(R.id.setupProgress)
        if (progress.childCount == 0) {
            for (i in tabs.indices) {
                val params = LinearLayout.LayoutParams(0, -1, 1f)
                if (i > 0) params.marginStart = dp(5)
                progress.addView(View(host), params)
            }
        }
        for (i in tabs.indices) {
            progress.getChildAt(i).background = box(
                when {
                    i == step -> Color.WHITE
                    i < step -> 0xff54acff.toInt()
                    else -> 0x35ffffff
                }
            )
        }
        host.findViewById<TextView>(R.id.setupSection).text = when (step) {
            0, 1 -> "Personalization"
            2, 3, 4 -> "Appearance"
            else -> "System"
        }
        val logo: ImageView = host.findViewById(R.id.stepLogo)
        logo.setImageDrawable(
            if (step == 0) host.getDrawable(R.mipmap.astra_icon)
            else SettingsSidebar.badge(host, dp(60), COLORS[step], ICONS[step])
        )
    }

    internal fun key(event: KeyEvent): Boolean {
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false
        val code: Int = event.getKeyCode()
        val rtl: Boolean = rail.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
        if (rail.hasFocus()) {
            if (code == (if (rtl) 21 else 22)) return action.requestFocus()
            if (code == 19 || code == 20) {
                tabs[Math.max(0, Math.min(tabs.size - 1, current + (if (code == 19) -1 else 1)))]
                    .requestFocus()
                return true
            }
        } else if (
            code == (if (rtl) 22 else 21) &&
                !host.findViewById<android.view.View>(R.id.stepNext).isFocused()
        ) {
            return tabs[current].requestFocus()
        }
        return false
    }

    companion object {
        private val LABELS: Array<String> =
            arrayOf(
                "Greeting",
                "Weather",
                "Wallpaper",
                "Glass style",
                "Icon pack",
                "Permissions",
                "Default Home",
            )

        private val COLORS: IntArray =
            intArrayOf(
                0xff318fff.toInt(),
                0xff38bfff.toInt(),
                0xff3ac985.toInt(),
                0xffa777ff.toInt(),
                0xffff9950.toInt(),
                0xff70849f.toInt(),
                0xfff55887.toInt(),
            )

        private val ICONS: Array<String> =
            arrayOf(
                "M12 3 A4 4 0 1 0 12 11 A4 4 0 1 0 12 3 M4 21 Q4 14 12 14 Q20 14 20 21 Z",
                "M6 19 A4 4 0 0 1 6 11 A6 6 0 0 1 18 11 A4 4 0 0 1 18 19 Z",
                "M3 5 H21 V19 H3 Z M3 16 L9 10 L14 15 L17 12 L21 16 M16 8 H17",
                "M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3 M12 3 V21 M16 7 V17",
                "M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H20 V20 H14 Z",
                "M12 2 L20 5 V11 Q20 18 12 22 Q4 18 4 11 V5 Z M8 12 L11 15 L16 9",
                "M2 11 L12 3 L22 11 M5 9 V21 H10 V14 H14 V21 H19 V9",
            )
    }
}
