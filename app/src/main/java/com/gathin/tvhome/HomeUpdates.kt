package com.gathin.tvhome

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.atomic.AtomicBoolean

/** Only Home schedules checks. Never downloads an APK or takes remote focus. */
final internal class HomeUpdates {

    private val home: HomeScreenActivity

    private val ui: Handler = Handler(Looper.getMainLooper())

    private val tick: Runnable = Runnable { refresh() }

    private val dot: GradientDrawable = GradientDrawable()

    private var request: AtomicBoolean? = null

    @JvmField internal var available: String? = null

    internal constructor(home: HomeScreenActivity) {
        this.home = home
        dot.setShape(GradientDrawable.OVAL)
        dot.setColor(0xffff4848.toInt())
    }

    internal fun pause() {
        ui.removeCallbacks(tick)
        if (request != null) request!!.set(true)
        request = null
    }

    internal fun resume() {
        pause()
        available = null
        val gear: View? = home.findViewById(R.id.btnSettings)
        if (gear == null) return
        gear.getOverlay().remove(dot)
        if (prefs(home).getBoolean(ENABLED, false)) ui.postDelayed(tick, 1600)
    }

    private fun refresh() {
        val p: SharedPreferences = prefs(home)
        if (!p.getBoolean(ENABLED, false)) return
        var installed: PackageInfo
        try {
            installed =
                home
                    .getPackageManager()
                    .getPackageInfo(home.getPackageName(), PackageManager.GET_SIGNATURES)
            if (!LauncherUpdater.official(installed)) return
        } catch (unavailable: Exception) {
            return
        }
        val wait: Long = p.getLong("next", 0) - System.currentTimeMillis()
        if (wait > 0 && wait <= DAY) {
            show(p, installed.versionName)
            ui.postDelayed(tick, wait)
            return
        }
        val token: AtomicBoolean = AtomicBoolean()
        request = token
        Thread(
                {
                    run {
                        try {
                            val release: LauncherUpdater.Release = LauncherUpdater.latest(token)
                            val newer: Boolean =
                                ReleaseVersion.newer(release.version, installed.versionName)
                            if (newer && !release.ready()) throw IllegalStateException()
                            finish(token, p, if (newer) release.version else "", DAY)
                        } catch (offline: Exception) {
                            finish(token, p, null, HOUR)
                        }
                    }
                },
                "AstraReleaseCheck",
            )
            .start()
    }

    private fun finish(token: AtomicBoolean, p: SharedPreferences, version: String?, delay: Long) {
        ui.post({
            run {
                if (token.get() || !p.getBoolean(ENABLED, false)) return@run
                val change: SharedPreferences.Editor =
                    p.edit().putLong("next", System.currentTimeMillis() + delay)
                if (version != null) change.putString("candidate", version)
                change.apply()
                refresh()
            }
        })
    }

    private fun show(p: SharedPreferences, installed: String) {
        val gear: View = home.findViewById(R.id.btnSettings)
        gear.getOverlay().remove(dot)
        available = null
        val version: String? = p.getString("candidate", "")
        if (version!!.isEmpty() || !ReleaseVersion.newer(version, installed)) return
        available = version
        val density: Float = home.getResources().getDisplayMetrics().density
        val r: Int = Math.round(6 * density)
        val x: Int = gear.getWidth() - 2 * r
        dot.setStroke(Math.max(1, Math.round(density)), 0xffffffff.toInt())
        dot.setBounds(x - r, r, x + r, 3 * r)
        gear.getOverlay().add(dot)
        if (!version.equals(p.getString("announced", ""))) {
            Toast.makeText(
                    home,
                    "Astra v" + version + " is available. Open Control Center to update.",
                    Toast.LENGTH_LONG,
                )
                .show()
            p.edit().putString("announced", version).apply()
        }
    }

    companion object {
        @JvmField internal val REVIEW: String = "review_release"

        private val ENABLED: String = "daily"

        private val HOUR: Long = 3600000L

        private val DAY: Long = 24 * HOUR

        @JvmStatic
        private fun prefs(context: Context): SharedPreferences {
            return context.getSharedPreferences("release_checks", Context.MODE_PRIVATE)
        }

        @JvmStatic
        internal fun bind(context: Context, row: TextView) {
            val p: SharedPreferences = prefs(context)
            val enabled: Boolean = p.getBoolean(ENABLED, false)
            row.setText("Daily update checks · " + (if (enabled) "On" else "Off"))
            row.setOnClickListener({ v ->
                run {
                    p.edit().clear().putBoolean(ENABLED, !enabled).apply()
                    bind(context, row)
                    Toast.makeText(
                            context,
                            if (enabled) "Update checks off"
                            else "Home will check GitHub daily and notify you of new releases.",
                            Toast.LENGTH_SHORT,
                        )
                        .show()
                }
            })
        }
    }
}
