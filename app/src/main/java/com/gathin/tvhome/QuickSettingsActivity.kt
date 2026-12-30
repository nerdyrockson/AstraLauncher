package com.gathin.tvhome

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * The panel the remote's Settings button opens when {@code settings_key_panel} is on
 * (HomeKeyService): a few glass rows under the Settings pill, over Home or whatever app is playing.
 * Translucent and in a task of its own, so the app behind keeps running and Back returns to it.
 * Pressing Settings again closes the panel.
 */
public final class QuickSettingsActivity : Activity() {

    protected override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(LauncherLocale.wrap(base))
        // locale
    }

    protected override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Liquid.theme(this)
        setContentView(R.layout.activity_quick_settings)
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            val panel: View = findViewById(R.id.panel)
            val position: android.widget.FrameLayout.LayoutParams =
                panel.getLayoutParams() as android.widget.FrameLayout.LayoutParams
            position.gravity = android.view.Gravity.TOP or android.view.Gravity.LEFT
            val inset: Int = position.getMarginEnd()
            position.setMarginEnd(0)
            position.setMargins(inset, position.topMargin, 0, position.bottomMargin)
            panel.setLayoutParams(position)
        }
        findViewById<android.view.View>(R.id.scrim).setOnClickListener({ v -> finish() })
        val rows: LinearLayout = findViewById(R.id.rows)
        addRow(
            rows,
            R.drawable.ic_settings,
            R.string.tv_settings,
            0,
            SystemSettings.intent(this, Settings.ACTION_SETTINGS),
        )
        addRow(
            rows,
            R.drawable.ic_picture,
            R.string.quick_picture,
            0,
            SystemSettings.displayIntent(this),
        )
        addRow(
            rows,
            R.drawable.ic_wifi,
            R.string.quick_network,
            0,
            SystemSettings.intent(this, Settings.ACTION_WIFI_SETTINGS),
        )
        addRow(
            rows,
            R.drawable.ic_apps,
            R.string.quick_apps,
            R.string.quick_apps_hint,
            SystemSettings.intent(this, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
        )
        // Through Home, so it rebuilds with the new choices when Launcher settings closes.
        addRow(
            rows,
            R.drawable.ic_home_settings,
            R.string.launcher_settings,
            0,
            Intent(this, MainActivity::class.java)
                .setAction(HomeScreenActivity.ACTION_LAUNCHER_SETTINGS),
        )
        rows.getChildAt(0).requestFocus()
    }

    /** Settings pressed again while the panel is up. */
    protected override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        finish()
    }

    /** Anything else taking the screen (Home, an app, a screensaver) closes the panel. */
    @SuppressWarnings("deprecation")
    protected override fun onPause() {
        super.onPause()
        finish()
        overridePendingTransition(0, 0)
    }

    private fun addRow(rows: LinearLayout, icon: Int, title: Int, status: Int, target: Intent) {
        val row: View = getLayoutInflater().inflate(R.layout.item_input, rows, false)
        (row.findViewById(R.id.icon) as ImageView).setImageResource(icon)
        (row.findViewById(R.id.title) as TextView).setText(title)
        row.findViewById<android.view.View>(R.id.dot).setVisibility(View.GONE)
        val hint: TextView = row.findViewById(R.id.status)
        if (status != 0) hint.setText(status) else hint.setVisibility(View.GONE)

        row.setOnClickListener({ v ->
            run {
                try {
                    startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show()
                } catch (e: SecurityException) {
                    Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show()
                }
                finish()
            }
        })
        rows.addView(row)
    }
}
