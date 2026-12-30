package com.gathin.tvhome

import android.app.Activity
import android.graphics.*
import android.graphics.drawable.*
import android.view.*
import android.widget.*
import androidx.core.graphics.PathParser

final internal class SettingsSidebar {

    @JvmField internal val host: Activity

    @JvmField internal val rail: LinearLayout

    @JvmField internal val scroll: ScrollView

    @JvmField
    internal val tabs: Array<TextView> = arrayOfNulls<TextView>(PAGES.size) as Array<TextView>

    @JvmField internal val density: Float

    @JvmField internal var page: Int = -1

    internal fun dp(n: Float): Int {
        return Math.round(n * density)
    }

    internal fun box(color: Int, radius: Float): GradientDrawable {
        val bg: GradientDrawable = GradientDrawable()
        bg.setColor(color)
        bg.setCornerRadius((dp(radius)).toFloat())
        return bg
    }

    internal fun badge(n: Int): Drawable {
        return badge(host, dp(26f), COLORS[n], MARKS[n])
    }

    internal fun text(title: String, size: Int): TextView {
        val v: TextView = TextView(host)
        v.setText(title)
        v.setTextSize((size).toFloat())
        v.setTextColor(Color.WHITE)
        v.setTypeface(host.getResources().getFont(R.font.outfit_medium))
        v.setGravity(Gravity.CENTER_VERTICAL)
        v.setPadding(dp(11f), 0, dp(8f), 0)
        return v
    }

    internal constructor(a: Activity, initial: Int) {
        host = a
        density = a.getResources().getDisplayMetrics().density
        rail = a.findViewById(R.id.sideRail)
        scroll = a.findViewById(R.id.paneScroll)
        val tint: GradientDrawable = box(0x4308172d, 0f)
        val r: Float = dp(24f).toFloat()
        tint.setCornerRadii(floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r))
        rail.setBackground(tint)
        val brand: TextView = text("Astra Launcher", 19)
        val icon: Drawable? = a.getDrawable(R.mipmap.astra_icon)
        icon!!.setBounds(0, 0, dp(34f), dp(34f))
        brand.setCompoundDrawables(icon, null, null, null)
        brand.setCompoundDrawablePadding(dp(11f))
        rail.addView(brand, -1, dp(45f))
        val title: TextView = text("SETTINGS", 12)
        title.setLetterSpacing(.15f)
        title.setTextColor(0xbeffffff.toInt())
        rail.addView(title, -1, dp(48f))
        run {
            var i: Int = 0
            while (i < tabs.size) {
                val index: Int = i
                val v: TextView = text(NAMES[i], 16).also { tabs[i] = it }
                v.setFocusable(true)
                v.setCompoundDrawables(badge(i), null, null, null)
                v.setCompoundDrawablePadding(dp(11f))
                val bg: StateListDrawable = StateListDrawable()
                bg.addState(intArrayOf(android.R.attr.state_focused), box(0xff1379eb.toInt(), 11f))
                bg.addState(intArrayOf(android.R.attr.state_selected), box(0x35ffffff, 11f))
                v.setBackground(bg)
                v.setOnFocusChangeListener({ view, focus -> run { if (focus) select(index) } })
                v.setOnClickListener({ view ->
                    run {
                        select(index)
                        enter()
                    }
                })
                val lp: LinearLayout.LayoutParams = LinearLayout.LayoutParams(-1, dp(46f))
                lp.bottomMargin = dp(5f)
                rail.addView(v, lp)
                i++
            }
        }
        val hint: TextView = text("OK   Open     /     Back   Close", 12)
        hint.setTextColor(0xcaffffff.toInt())
        rail.addView(View(host), LinearLayout.LayoutParams(-1, 0, 1f))
        rail.addView(hint, -1, dp(28f))
        select(initial)
        tabs[initial].requestFocus()
    }

    internal fun select(n: Int) {
        if (n == page) return
        page = n
        run {
            var i: Int = 0
            while (i < tabs.size) {
                tabs[i].setSelected(i == n)
                host
                    .findViewById<android.view.View>(PAGES[i])
                    .setVisibility(if (i == n) View.VISIBLE else View.GONE)
                i++
            }
        }
        (host.findViewById(R.id.paneTitle) as TextView).setText(NAMES[n])
        scroll.scrollTo(0, 0)
    }

    internal fun enter() {
        val pane: View = host.findViewById(PAGES[page])
        for (v: View in pane.getFocusables(View.FOCUS_FORWARD)) if (
            v.isEnabled() && v.requestFocus()
        )
            return
    }

    internal fun key(event: KeyEvent): Boolean {
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false
        val k: Int = event.getKeyCode()
        val rtl: Boolean = rail.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
        if (rail.hasFocus()) {
            if (k == (if (rtl) 21 else 22)) {
                enter()
                return true
            }
            if (k == 19 || k == 20) {
                tabs[Math.max(0, Math.min(tabs.size - 1, page + (if (k == 19) -1 else 1)))]
                    .requestFocus()
                return true
            }
        } else if (k == (if (rtl) 22 else 21)) {
            val v: View? = host.getCurrentFocus()
            val line = v?.parent as? LinearLayout
            if (v != null && line != null && line.getOrientation() == LinearLayout.HORIZONTAL) {
                if (line.indexOfChild(v) > 0) return false
            }
            tabs[page].requestFocus()
            return true
        }
        return false
    }

    companion object {
        private val NAMES: Array<String> =
            arrayOf("Appearance", "Personalization", "Dock & Apps", "Widgets", "Effects", "System")

        private val PAGES: IntArray =
            intArrayOf(
                R.id.appearancePage,
                R.id.personalPage,
                R.id.dockPage,
                R.id.widgetsPage,
                R.id.effectsPage,
                R.id.systemPage,
            )

        private val COLORS: IntArray =
            intArrayOf(
                0xffad6bfa.toInt(),
                0xff338efe.toInt(),
                0xffff8c39.toInt(),
                0xff25b8a4.toInt(),
                0xffef548c.toInt(),
                0xff818da3.toInt(),
            )

        private val MARKS: Array<String> =
            arrayOf(
                "M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3 M12 3 V21 M15 6 V18 M18 8 V16",
                "M12 4 A3.5 3.5 0 1 0 12 11 A3.5 3.5 0 1 0 12 4 M5 20 Q5 14 12 14 Q19 14 19 20 Z",
                "M3 6 H21 V18 H3 Z M7 11 V14 M12 11 V14 M17 11 V14",
                "M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H20 V20 H14 Z",
                "M10 5 Q10 13 3 14 Q10 14 10 21 Q11 14 17 14 Q10 13 10 5 Z M18 3 V9 M15 6 H21",
                "M3 6 H8 M12 6 H21 M3 12 H13 M17 12 H21 M3 18 H6 M10 18 H21 M10 4 A2 2 0 1 0 10 8 A2 2 0 1 0 10 4 M15 10 A2 2 0 1 0 15 14 A2 2 0 1 0 15 10 M8 16 A2 2 0 1 0 8 20 A2 2 0 1 0 8 16",
            )

        @JvmStatic
        internal fun badge(host: Activity, size: Int, color: Int, path: String): Drawable {
            return badge(host, size, color, path, 6)
        }

        @JvmStatic
        internal fun badge(
            host: Activity,
            size: Int,
            color: Int,
            path: String,
            radius: Int,
        ): Drawable {
            val b: Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c: Canvas = Canvas(b)
            c.scale(size / 24f, size / 24f)
            val p: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
            p.setShader(
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    24f,
                    color,
                    Color.rgb(
                        Color.red(color) * 3 / 4,
                        Color.green(color) * 3 / 4,
                        Color.blue(color) * 3 / 4,
                    ),
                    Shader.TileMode.CLAMP,
                )
            )
            c.drawRoundRect(0f, 0f, 24f, 24f, (radius).toFloat(), (radius).toFloat(), p)
            p.setShader(null)
            p.setColor(Color.WHITE)
            p.setStyle(Paint.Style.STROKE)
            p.setStrokeWidth(1.85f)
            p.setStrokeCap(Paint.Cap.ROUND)
            p.setStrokeJoin(Paint.Join.ROUND)
            c.scale(.83f, .83f, 12f, 12f)
            c.drawPath(PathParser.createPathFromPathData(path), p)
            val icon: Drawable = BitmapDrawable(host.getResources(), b)
            icon.setBounds(0, 0, size, size)
            return icon
        }
    }
}
