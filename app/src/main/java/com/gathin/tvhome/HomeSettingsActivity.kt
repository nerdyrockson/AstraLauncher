package com.gathin.tvhome

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/** Keep a dark backdrop behind the translucent Android Home picker until it closes. */
class HomeSettingsActivity : Activity() {
    private var left = false

    override fun attachBaseContext(base: Context) =
        super.attachBaseContext(LauncherLocale.wrap(base))

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state != null) {
            left = true
            return
        }
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            Toast.makeText(this, R.string.home_settings_help, Toast.LENGTH_LONG).show()
        } catch (_: ActivityNotFoundException) {
            unavailable()
        } catch (_: SecurityException) {
            unavailable()
        }
    }

    private fun unavailable() {
        Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onPause() {
        super.onPause()
        left = true
    }

    override fun onResume() {
        super.onResume()
        if (left) finish()
    }
}
