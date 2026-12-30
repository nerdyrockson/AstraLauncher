package com.gathin.tvhome

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings

object OpenOnStart {
    const val KEY = "open_on_start"
    const val BOOT_PREFS = "boot"
    const val BOOT_KEY = "live_tv_boot"

    @JvmStatic
    fun due(boot: Int, handledBoot: Int, pkg: String?, self: String?) =
        boot >= 0 && boot != handledBoot && !pkg.isNullOrEmpty() && pkg != self

    @JvmStatic fun onWake(choice: Boolean, onWake: Boolean) = choice && onWake

    @JvmStatic
    fun boot(ctx: Context) =
        Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, -1)

    /** Changes take effect next boot, even if the process exits immediately. */
    @JvmStatic
    fun skipThisBoot(ctx: Context) {
        ctx.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(BOOT_KEY, boot(ctx))
            .commit()
    }

    @JvmStatic fun opensNow(online: Boolean, now: Long, deadline: Long) = online || now >= deadline

    @JvmStatic
    fun online(ctx: Context): Boolean {
        val manager =
            ctx.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        return manager
            .getNetworkCapabilities(network)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }

    @JvmStatic
    fun intent(pm: PackageManager, pkg: String) =
        pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
}
