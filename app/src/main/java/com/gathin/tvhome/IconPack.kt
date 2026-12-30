package com.gathin.tvhome

import android.content.Context

enum class IconPack {
    ORIGINAL,
    AURORA,
    GLASS,
    SMOKED,
    FLUX,
    LABELED,
    CLEAR;

    fun includesName() = this == SMOKED || this == LABELED

    fun save(ctx: Context) {
        ctx.getSharedPreferences("appearance", Context.MODE_PRIVATE)
            .edit()
            .putString("icon_pack", name)
            .putBoolean("aurora", this == AURORA)
            .apply()
    }

    companion object {
        @JvmStatic
        fun read(ctx: Context): IconPack {
            val prefs = ctx.getSharedPreferences("appearance", Context.MODE_PRIVATE)
            return resolve(prefs.getString("icon_pack", null), prefs.getBoolean("aurora", false))
        }

        internal fun resolve(saved: String?, legacyAurora: Boolean): IconPack =
            if (saved == null && legacyAurora) AURORA
            else entries.find { it.name == saved } ?: ORIGINAL
    }
}
