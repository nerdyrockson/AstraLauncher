package com.gathin.tvhome

import android.app.Activity
import android.content.SharedPreferences
import android.widget.TextView
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Scanner
import org.json.JSONObject

final internal class WeatherPill {

    companion object {
        @JvmStatic
        internal fun settings(ctx: android.content.Context): SharedPreferences {
            return ctx.getSharedPreferences(Config.SETTINGS_NAME, 0)
        }

        @JvmStatic
        internal fun city(ctx: android.content.Context): String {
            return settings(ctx).getString("weather_city", "").orEmpty()
        }

        @JvmStatic
        internal fun region(ctx: android.content.Context): String {
            return settings(ctx).getString("weather_region", "").orEmpty()
        }

        @JvmStatic
        internal fun cache(v: TextView): SharedPreferences {
            val coords: String? = settings(v.getContext()).getString("weather_coords", "")
            return v.getContext().getSharedPreferences("forecast_" + coords, 0)
        }

        @JvmStatic
        private fun forecast(coords: String?): String {
            return "https://api.open-meteo.com/v1/forecast?latitude=" +
                coords +
                "&current=temperature_2m,weather_code,is_day,wind_speed_10m,relative_humidity_2m,precipitation,precipitation_probability,surface_pressure&wind_speed_unit=ms&timezone=auto&temperature_unit=celsius"
        }

        private var generation: Int = 0

        private var busy: SharedPreferences? = null

        private val main: android.os.Handler = android.os.Handler(android.os.Looper.getMainLooper())

        private var current = java.lang.ref.WeakReference<TextView>(null)

        @JvmStatic
        private fun display(label: String) {
            val target: TextView? = current.get()
            if (target != null) bind(target, label)
        }

        @JvmStatic
        private fun bind(target: TextView, label: String) {
            var label = label
            val split: Int = label.indexOf(' ')
            val condition: String =
                if (split > 0) label.substring(0, split).replace("\uFE0E", "") else ""
            if (split > 0) label = label.substring(split + 1)
            WidgetIcons.pill(target, 0, condition)
            target.setCompoundDrawablePadding(
                Math.round(6 * target.getResources().getDisplayMetrics().density)
            )
            target.setText(label + " · " + city(target.getContext()))
        }

        private var modal: java.lang.ref.WeakReference<WeatherDetails> =
            java.lang.ref.WeakReference(null)

        @JvmStatic
        internal fun close(a: Activity) {
            val d: WeatherDetails? = modal.get()
            if (d != null && d.getOwnerActivity() === a) d.dismiss()
        }

        @JvmStatic
        private fun update(loading: Boolean, failed: Boolean) {
            val d: WeatherDetails? = modal.get()
            if (d != null && d.isShowing()) d.render(loading, failed)
        }

        @JvmStatic
        internal fun showSaver(v: TextView) {
            current = java.lang.ref.WeakReference(v)
            if (city(v.getContext()).isEmpty()) {
                v.setVisibility(android.view.View.GONE)
                return
            }
            v.setVisibility(android.view.View.VISIBLE)
            refresh(v, cache(v), false)
        }

        @JvmStatic
        internal fun show(a: Activity, v: TextView?) {
            if (v == null) return
            current = java.lang.ref.WeakReference(v)
            if (city(a).isEmpty()) {
                v.setText("Set weather city")
                v.setOnClickListener({ x ->
                    a.startActivity(android.content.Intent(a, LauncherSettingsActivity::class.java))
                })
                return
            }
            val p: SharedPreferences = cache(v)
            v.setOnClickListener({ x ->
                run {
                    val d: WeatherDetails = WeatherDetails(a, p, { refresh(v, p, true) })
                    modal = java.lang.ref.WeakReference(d)
                    d.show()
                    refresh(v, p, true)
                }
            })
            refresh(v, p, false)
        }

        @JvmStatic
        private fun refresh(v: TextView, p: SharedPreferences, force: Boolean) {
            val age: Long = System.currentTimeMillis() - p.getLong("when", 0)
            val cached: String? = if (age >= 0 && age < 7200000) p.getString("now", null) else null
            bind(v, if (cached == null) "—°" else cached)
            if (busy === p || (!force && cached != null && age < 1800000)) return
            if (!force && System.currentTimeMillis() - p.getLong("attempt", 0) < 60000) return
            p.edit().putLong("attempt", System.currentTimeMillis()).apply()
            val request: Int = ++generation
            val coords: String? = settings(v.getContext()).getString("weather_coords", "")
            busy = p
            update(true, false)
            Thread(
                    {
                        run {
                            var c: HttpURLConnection? = null
                            try {
                                c = URL(forecast(coords)).openConnection() as HttpURLConnection
                                c.setConnectTimeout(6000)
                                c.setReadTimeout(7000)
                                c.getInputStream().use { `in`: InputStream ->
                                    Scanner(`in`, "UTF-8").use { sc: Scanner ->
                                        val w: JSONObject =
                                            JSONObject(sc.useDelimiter("\\A").next())
                                                .getJSONObject("current")
                                        val code: Int = w.getInt("weather_code")
                                        val icon: String =
                                            if (code < 2)
                                                (if (w.getInt("is_day") == 1) "☀" else "☾")
                                            else if (code < 4) "☁"
                                            else if (code < 50) "≋"
                                            else if (code >= 95) "ϟ"
                                            else if ((code >= 71 && code <= 77) || code >= 85) "❄"
                                            else "☂"
                                        val temp: Long = Math.round(w.getDouble("temperature_2m"))
                                        val label: String = icon + "\uFE0E " + temp + "°"
                                        val now: Long = System.currentTimeMillis()
                                        p.edit()
                                            .putLong("when", now)
                                            .putString("now", label)
                                            .putString("details", w.toString())
                                            .putString(
                                                "detail",
                                                temp.toString() +
                                                    "°C · " +
                                                    java.text
                                                        .SimpleDateFormat(
                                                            "HH:mm",
                                                            java.util.Locale.ITALY,
                                                        )
                                                        .format(java.util.Date(now)),
                                            )
                                            .apply()
                                        main.post({
                                            run {
                                                if (
                                                    generation != request ||
                                                        current.get() == null ||
                                                        cache(current.get() ?: return@run) !== p
                                                )
                                                    return@run
                                                display(label)
                                                update(false, false)
                                            }
                                        })
                                    }
                                }
                            } catch (e: Exception) {
                                android.util.Log.w("WeatherPill", "Weather unavailable", e)
                                main.post({
                                    run { if (generation == request) update(false, true) }
                                })
                            } finally {
                                if (c != null) c.disconnect()
                                main.post({ run { if (generation == request) busy = null } })
                            }
                        }
                    },
                    "WeatherPill",
                )
                .start()
        }
    }
}
