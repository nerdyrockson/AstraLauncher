package com.gathin.tvhome

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.provider.Settings

/**
 * The standard settings intent, or, when nothing usable answers it, the first vendor settings entry
 * from settings_fallback_components whose activity is installed (Xiaomi China, TCL / FFALCON, Fire
 * OS), else the AOSP TV settings app's main screen where it is installed.
 */
final internal class SystemSettings {
    private constructor() {}

    companion object {
        @JvmStatic
        internal fun intent(context: Context, action: String): Intent {
            val pm: PackageManager = context.getPackageManager()
            val standard: Intent = Intent(action)
            val resolved: ResolveInfo? =
                pm.resolveActivity(standard, PackageManager.MATCH_DEFAULT_ONLY)
            // Fire OS resolves the standard actions to a CTS compliance stub that opens nothing;
            // treat it as missing so the vendor fallback runs.
            if (resolved != null && !resolved.activityInfo.name.contains("CTSDummy"))
                return standard
            val vendor: Intent? = vendorIntent(context)
            if (vendor != null) return vendor
            // Some firmware ships the AOSP TV settings app with no filter for the standard actions
            // (HY300 Pro+
            // projector, rk3566, Android 14): open its main screen directly. Not a vendor entry, so
            // the Settings
            // menu's "Native settings" row stays as it was.
            val aosp: Intent = Intent().setComponent(AOSP_TV_SETTINGS)
            try {
                pm.getPackageInfo(AOSP_TV_SETTINGS.getPackageName(), 0)
                return aosp
            } catch (e: PackageManager.NameNotFoundException) {
                return standard
            }
        }

        private val AOSP_TV_SETTINGS: ComponentName =
            ComponentName("com.android.tv.settings", "com.android.tv.settings.MainSettings")

        /**
         * The first vendor settings entry from settings_fallback_components whose activity is
         * installed, or null when none is. China-market firmware keeps pages the AOSP TV settings
         * has no row for - Xiaomi's Account & Security, where the ADB switch lives - in the
         * vendor's own settings app; MainActivity's Settings menu offers it as "Native settings"
         * while one is installed.
         */
        @JvmStatic
        internal fun vendorIntent(context: Context): Intent? {
            val pm: PackageManager = context.getPackageManager()
            for (value: String in
                context.getResources().getStringArray(R.array.settings_fallback_components)) {
                val component: ComponentName? = ComponentName.unflattenFromString(value)
                if (component == null) continue
                // Check the activity, not only its package: two TCL entries share com.tcl.settings.
                var info: ActivityInfo
                try {
                    info = pm.getActivityInfo(component, 0)
                } catch (e: PackageManager.NameNotFoundException) {
                    continue
                }
                if (!info.exported) continue
                return Intent().setComponent(component)
            }
            return null
        }

        /**
         * The TV's App info page for pkg, or null where the firmware has none (CVTE's settings
         * app, #1202).
         */
        @JvmStatic
        internal fun appInfo(context: Context, pkg: String): Intent? {
            val info: Intent =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg))
            return if (
                context
                    .getPackageManager()
                    .resolveActivity(info, PackageManager.MATCH_DEFAULT_ONLY) != null
            )
                info
            else null
        }

        /**
         * The TV's display or picture settings. On Xiaomi sets, the AOSP DISPLAY_SETTINGS action
         * resolves to an empty stub in DroidTvSettings; prefer Xiaomi's own PictureActivity where
         * installed.
         */
        @JvmStatic
        internal fun displayIntent(context: Context): Intent {
            val xiaomi: ComponentName =
                ComponentName(
                    "com.android.tv.settings",
                    "com.xiaomi.mitv.settings.picture.PictureActivity",
                )
            if (
                context.getPackageManager().resolveActivity(Intent().setComponent(xiaomi), 0) !=
                    null
            ) {
                return Intent().setComponent(xiaomi)
            }
            return intent(context, Settings.ACTION_DISPLAY_SETTINGS)
        }
    }
}
