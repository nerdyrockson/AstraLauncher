package com.gathin.tvhome

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle

/** Stable HOME component. HomeScreenActivity owns the existing view hierarchy. */
class MainActivity : HomeScreenActivity() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LauncherLocale.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE)
        initializeSetup(prefs)
        Liquid.theme(this)
        setContentView(R.layout.activity_main)
        initializeHome(prefs)
        // A recreation retains the original Intent. Never replay a settings or input shortcut.
        if (savedInstanceState == null) routeShortcut(intent)
    }

    private fun initializeSetup(prefs: android.content.SharedPreferences) {
        if (prefs.contains(LauncherSettingsActivity.SETUP)) return
        val existing =
            prefs.contains(Config.SETTINGS_REVISION_KEY) ||
                try {
                    val info = packageManager.getPackageInfo(packageName, 0)
                    info.firstInstallTime < info.lastUpdateTime
                } catch (_: PackageManager.NameNotFoundException) {
                    false
                }
        val editor = prefs.edit().putBoolean(LauncherSettingsActivity.SETUP, existing)
        if (!existing) editor.putString("custom_greeting", "")
        editor.apply()
    }

    private fun routeShortcut(request: Intent?): Boolean =
        request != null &&
            (openLauncherSettingsIfAsked(request) ||
                openLibraryIfAsked(request) ||
                openInputsIfAsked(request))

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!routeShortcut(intent) && intent.hasCategory(Intent.CATEGORY_HOME)) returnToFirstTile()
    }
}
