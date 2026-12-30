package com.gathin.tvhome

import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.view.*
import android.widget.*
import java.util.Locale
import org.json.JSONObject

final internal class WeatherDetails : Dialog {
    private val cache: SharedPreferences

    private val temperature: TextView
    private val conditions: TextView
    private val footer: TextView

    private val values: Array<TextView> = arrayOfNulls<TextView>(4) as Array<TextView>

    private val scale: Float

    private val request: Runnable

    private fun dp(n: Int): Int {
        return Math.round(n * scale)
    }

    private fun group(axis: Int): LinearLayout {
        val l: LinearLayout = LinearLayout(getContext())
        l.setOrientation(axis)
        l.setGravity(Gravity.CENTER_VERTICAL)
        return l
    }

    private fun text(s: String, size: Int, font: Int, color: Int): TextView {
        val t: TextView = TextView(getContext())
        t.setText(s)
        t.setTextSize((size).toFloat())
        t.setTypeface(getContext().getResources().getFont(font))
        t.setTextColor(color)
        t.setSingleLine()
        t.setIncludeFontPadding(false)
        return t
    }

    private fun symbol(i: Int): View {
        val path: Path = androidx.core.graphics.PathParser.createPathFromPathData(paths[i])
        val p: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
        p.setStyle(Paint.Style.STROKE)
        p.setStrokeWidth(1.7f)
        p.setColor(0xeaffffff.toInt())
        p.setStrokeCap(Paint.Cap.ROUND)
        p.setStrokeJoin(Paint.Join.ROUND)
        return object : View(getContext()) {
            protected override fun onDraw(c: Canvas) {
                c.scale(getWidth() / 24f, getHeight() / 24f)
                c.drawPath(path, p)
            }
        }
    }

    internal constructor(
        a: Activity,
        prefs: SharedPreferences,
        refresh: Runnable,
    ) : super(a, android.R.style.Theme_Material_Dialog_NoActionBar) {

        setOwnerActivity(a)
        cache = prefs
        request = refresh
        scale = a.getResources().getDisplayMetrics().density
        val win: Window? = getWindow()
        win!!.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        win.setDimAmount(.41f)
        val body: LinearLayout = group(1)
        body.setBackground(Liquid.Panel())
        body.setPadding(dp(27), dp(20), dp(27), dp(19))
        val top: LinearLayout = group(0)
        val city: LinearLayout = group(1)
        city.addView(text(WeatherPill.city(a), 28, R.font.outfit_medium, Color.WHITE))
        conditions = text(WeatherPill.region(a), 16, R.font.outfit_regular, 0xddeaf3ff.toInt())
        city.addView(conditions)
        top.addView(city, LinearLayout.LayoutParams(0, -2, 1f))
        temperature = text("—°C", 52, R.font.outfit_light, Color.WHITE)
        top.addView(temperature)
        body.addView(top, -1, dp(77))
        run {
            var row: Int = 0
            while (row < 2) {
                val strip: LinearLayout = group(0)
                strip.setGravity(Gravity.TOP)
                run {
                    var col: Int = 0
                    while (col < 2) {
                        val i: Int = row * 2 + col
                        val card: LinearLayout = group(1)
                        val title: LinearLayout = group(0)
                        card.setBackground(
                            if (Liquid.active(a)) Liquid.Choice()
                            else a.getDrawable(R.drawable.settings_choice_bg)
                        )
                        card.setPadding(dp(18), 0, dp(12), 0)
                        title.addView(symbol(i), dp(20), dp(20))
                        val name: TextView =
                            text(names[i], 16, R.font.outfit_regular, 0xeaffffff.toInt())
                        name.setPadding(dp(9), 0, 0, 0)
                        title.addView(name)
                        card.addView(title, -1, dp(28))
                        values[i] = text("—", 27, R.font.outfit_regular, Color.WHITE)
                        card.addView(values[i], -1, dp(37))
                        val lp: LinearLayout.LayoutParams = LinearLayout.LayoutParams(0, dp(94), 1f)
                        lp.setMargins(col * dp(6), dp(12), (1 - col) * dp(6), 0)
                        strip.addView(card, lp)
                        col++
                    }
                }
                body.addView(strip, -1, -2)
                row++
            }
        }
        footer = text("", 13, R.font.outfit_regular, 0xddeaf3ff.toInt())
        footer.setGravity(Gravity.CENTER)
        footer.setPadding(0, dp(16), 0, 0)
        body.addView(footer, -1, dp(42))
        setContentView(body)
        win.setLayout(dp(524), -2)
        setOnKeyListener({ dialog, key, event ->
            run {
                if (key != KeyEvent.KEYCODE_DPAD_CENTER && key != KeyEvent.KEYCODE_ENTER)
                    return@run false
                if (event.getAction() == KeyEvent.ACTION_UP) request.run()
                return@run true
            }
        })
        val home: View = a.findViewById(R.id.root)
        val prior: android.graphics.drawable.Drawable = home.getForeground()
        setOnShowListener({ dialog -> home.setForeground(BlueWaves(a)) })
        setOnDismissListener({ dialog -> home.setForeground(prior) })
        render(true, false)
    }

    internal fun render(loading: Boolean, failed: Boolean) {
        var failed = failed
        var time: String = ""
        try {
            if (System.currentTimeMillis() - cache.getLong("when", 0) > 7200000) throw Exception()
            val w: JSONObject = JSONObject(cache.getString("details", null) ?: "{}")
            temperature.setText(Math.round(w.getDouble("temperature_2m")).toString() + "°C")
            conditions.setText(
                WeatherPill.region(getContext()) + "  ·  " + description(w.getInt("weather_code"))
            )
            values[0].setText(String.format(Locale.US, "%.1f m/s", w.getDouble("wind_speed_10m")))
            values[1].setText(w.getInt("relative_humidity_2m").toString() + "%")
            values[2].setText(
                if (w.isNull("precipitation_probability")) w.getString("precipitation") + " mm"
                else w.getInt("precipitation_probability").toString() + "% chance"
            )
            values[3].setText(
                Math.round(w.getDouble("surface_pressure") * 0.75006168).toString() + " mmHg"
            )
            time = w.getString("time").substring(11, 16)
        } catch (e: Exception) {
            if (!loading) failed = true
        }
        val status: String =
            if (loading) "Updating…"
            else if (failed) (if (time.isEmpty()) "Unavailable" else "Cached " + time)
            else time + " local"
        footer.setText("Open-Meteo   ·   " + status + "   ·   OK to refresh   ·   Back to close")
    }

    companion object {
        private val names: Array<String> = arrayOf("Wind", "Humidity", "Precipitation", "Pressure")

        private val paths: Array<String> =
            arrayOf(
                "M2 8H12A3 3 0 1 0 9 5 M2 12H19A3 3 0 1 0 16 9 M4 16H13A3 3 0 1 1 10 19",
                "M2 7 Q4.5 4 7 7 T12 7 T17 7 T22 7 M2 12 Q4.5 9 7 12 T12 12 T17 12 T22 12 M2 17 Q4.5 14 7 17 T12 17 T17 17 T22 17",
                "M12 2 C10 6 5 10 5 15 A7 7 0 0 0 19 15 C19 10 14 6 12 2 Z M15.5 15 Q15.5 17 13 18",
                "M12 2 A10 10 0 1 0 12.01 2 M6 13 L7 13 M12 6 V7 M18 13 H17 M12 13 L16 8 M10.5 13 A1.5 1.5 0 1 0 13.5 13 A1.5 1.5 0 1 0 10.5 13",
            )

        @JvmStatic
        internal fun description(n: Int): String {
            if (n == 0) return "Clear"
            if (n == 1) return "Mostly clear"
            if (n == 2) return "Partly cloudy"
            if (n == 3) return "Overcast"
            if (n < 50) return "Fog"
            if (n < 60) return "Drizzle"
            if (n >= 95) return "Thunderstorms"
            if (n >= 85 || n >= 71 && n <= 77) return "Snow"
            return if (n >= 80) "Showers" else "Rain"
        }
    }
}
