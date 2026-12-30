package com.gathin.tvhome

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.PowerManager
import android.os.UserManager
import android.provider.Settings
import java.util.ArrayList

/**
 * Keeps {@link HomeKeyService} on the accessibility list, the way a China-market TV needs it.
 *
 * TCL and Xiaomi start their own launcher at boot and force-stop a third-party one, which also
 * drops its accessibility service. {@link GuardRevival} is bound again by the system afterwards and
 * calls {@link #ensureHomeKey}. With {@code guard_off_in_standby} the service removes itself while
 * the screen is off: on a TCL tc8000 the power key never woke the set while an accessibility
 * service of this app stayed bound.
 */
final internal class GuardKeep {

    private constructor() {}

    companion object {
        @JvmField internal val ACTION: String = "com.gathin.tvhome.GUARD"

        private val PREFS: String = "guard"

        private val KEY_OFF: String = "off_in_standby"

        private var screenOn: BroadcastReceiver? = null

        @JvmStatic
        internal fun offInStandby(context: Context): Boolean {
            val users: UserManager? = context.getSystemService(UserManager::class.java)
            if (users != null && !users.isUserUnlocked()) return false
            return context
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_OFF, false)
        }

        @JvmStatic
        internal fun setOffInStandby(context: Context, off: Boolean) {
            context
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_OFF, off)
                .commit()
        }

        /**
         * Puts HomeKeyService back on the enabled list when standby exit is opted in. Other
         * services stay.
         */
        @JvmStatic
        internal fun ensureHomeKey(context: Context) {
            // The helper may already be bound. Arming only inside onServiceConnected misses an
            // opt-in
            // that arrives after that, so the first screen-off does nothing (Philips 65PUS8102).
            HomeKeyService.applyStandbyOptIn()
            if (!offInStandby(context)) return
            if (
                context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) !=
                    PackageManager.PERMISSION_GRANTED
            )
                return
            val power: PowerManager? = context.getSystemService(PowerManager::class.java)
            // Still off: binding the helper again would sit on the power key. Wait for the screen.
            if (power != null && !power.isInteractive()) {
                watchScreenOn(context.getApplicationContext())
                return
            }
            try {
                val mine: ComponentName = ComponentName(context, HomeKeyService::class.java)
                val list: String? =
                    Settings.Secure.getString(
                        context.getContentResolver(),
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    )
                val entries: MutableList<String> = ArrayList()
                var found: Boolean = false
                if (list != null && !list.equals("null")) {
                    for (entry: String in list.split(":")) {
                        if (entry.isEmpty()) continue
                        val name: ComponentName? = ComponentName.unflattenFromString(entry)
                        if (mine.equals(name)) found = true
                        entries.add(entry)
                    }
                }
                if (!found) {
                    entries.add(mine.flattenToShortString())
                    Settings.Secure.putString(
                        context.getContentResolver(),
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                        java.lang.String.join(":", entries),
                    )
                }
                Settings.Secure.putInt(
                    context.getContentResolver(),
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    1,
                )
            } catch (ignored: RuntimeException) {
                // The settings are the system's; a refusal leaves the helper as it was.
            }
        }

        /**
         * Drops the service from the list and puts it back on the next SCREEN_ON. The process has
         * to stay up.
         */
        @JvmStatic
        internal fun stepOut(service: AccessibilityService) {
            watchScreenOn(service.getApplicationContext())
            service.disableSelf()
        }

        @JvmStatic
        private fun watchScreenOn(app: Context) {
            if (screenOn != null) return
            val receiver: BroadcastReceiver =
                object : BroadcastReceiver() {

                    public override fun onReceive(context: Context, intent: Intent) {
                        if (screenOn !== this) return
                        screenOn = null
                        try {
                            app.unregisterReceiver(this)
                        } catch (ignored: RuntimeException) {}
                        ensureHomeKey(app)
                    }
                }
            screenOn = receiver
            app.registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_ON))
        }
    }
}
