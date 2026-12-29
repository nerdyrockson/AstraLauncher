package com.gathin.tvhome

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle

/** Resolve the TV remote's market://launch?id= request using the TV entry point first. */
class AppLaunchActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        try {
            val uri = intent.data?.takeIf { it.isHierarchical } ?: return
            val pkg = uri.getQueryParameter("id")?.takeIf { it.isNotBlank() } ?: return
            val launch = OpenOnStart.intent(packageManager, pkg) ?: return
            startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // The app may have been removed since the remote selected it.
        } catch (_: SecurityException) {
            // The TV may restrict this launcher entry.
        } finally {
            finish()
        }
    }
}
