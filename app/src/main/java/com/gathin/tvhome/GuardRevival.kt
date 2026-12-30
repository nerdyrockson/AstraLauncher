package com.gathin.tvhome

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager
import android.service.notification.NotificationListenerService

/**
 * Starts this launcher's process after the firmware has killed it.
 *
 * A notification listener keeps its approval across a force stop, and the system binds it again
 * once the process is gone. That rebind is what brings Home back on TCL and Xiaomi. No notification
 * is read. Enable with {@code cmd notification allow_listener com.gathin.tvhome/.GuardRevival}.
 */
public open class GuardRevival : NotificationListenerService() {
    private var unlocked: BroadcastReceiver? = null

    public open override fun onListenerConnected() {
        val users: UserManager? = getSystemService(UserManager::class.java)
        if (users != null && !users.isUserUnlocked()) {
            if (unlocked != null) return
            unlocked =
                object : BroadcastReceiver() {

                    public override fun onReceive(context: Context, intent: Intent) {
                        stopWaiting()
                        GuardKeep.ensureHomeKey(this@GuardRevival)
                    }
                }
            registerReceiver(unlocked, IntentFilter(Intent.ACTION_USER_UNLOCKED))
            if (users.isUserUnlocked()) {
                stopWaiting()
                GuardKeep.ensureHomeKey(this)
            }
            return
        }
        GuardKeep.ensureHomeKey(this)
    }

    private fun stopWaiting() {
        if (unlocked == null) return
        try {
            unregisterReceiver(unlocked)
        } catch (ignored: RuntimeException) {}
        unlocked = null
    }

    public open override fun onDestroy() {
        stopWaiting()
        super.onDestroy()
    }
}
