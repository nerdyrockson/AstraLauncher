package com.gathin.tvhome

import android.content.Intent
import android.net.Uri
import java.util.function.BiFunction

object LaunchActions {
    const val VIEW_PREFIX = "view:"

    @JvmStatic
    fun <T> select(
        pkg: String,
        actions: Map<String, String>,
        fallback: T,
        resolver: BiFunction<String, String, T?>,
    ): T {
        val action = actions[pkg] ?: return fallback
        return resolver.apply(pkg, action) ?: fallback
    }

    private fun argument(value: String?, prefix: String): String? =
        value?.takeIf { it.startsWith(prefix) }?.drop(prefix.length)?.trim()?.ifEmpty { null }

    @JvmStatic fun inputId(action: String?) = argument(action, "input:")

    @JvmStatic fun viewUri(value: String?) = argument(value, VIEW_PREFIX)

    @JvmStatic
    fun intent(pkg: String, value: String): Intent {
        val uri = viewUri(value)
        val launch = if (uri != null) Intent(Intent.ACTION_VIEW, Uri.parse(uri)) else Intent(value)
        return launch.setPackage(pkg)
    }
}
