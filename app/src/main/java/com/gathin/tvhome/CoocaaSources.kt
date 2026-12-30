package com.gathin.tvhome

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import java.util.ArrayList
import java.util.Collections

/**
 * Inputs on Coocaa OS (Skyworth) TVs, which register nothing with TvInputManager. com.skyworth.tv
 * lists the sources its own Source panel shows (HDMI 1, HDMI 2, RF, AV), and switches to one and
 * brings up its player, as picking it in that panel does.
 */
final internal class CoocaaSources {

    final internal class Source {
        /** HDMI, AV, VOD (the RF tuner), ... */
        @JvmField internal val name: String

        @JvmField internal val index: Int

        @JvmField internal val label: String

        internal constructor(name: String, index: Int, label: String) {
            this.name = name
            this.index = index
            this.label = label
        }
    }

    private constructor() {}

    companion object {
        // Parsed lazily (not as Uri constants) so the class can initialise in a plain JVM unit
        // test, where
        // Uri.parse is not mocked; the pure parseAndSort/firstNonEmpty helpers carry the tested
        // logic.
        private val LIST: String = "content://com.skyworth.tv.provider/system/source_list"

        // Some Coocaa builds answer nothing on the provider above but have the whole list on the
        // SDK
        // authority next to it (the one METHOD already uses), where a projection is mandatory
        // (#1351).
        private val LIST_SDK: String = "content://com.skyworth.tv.sdk.provider/system/source_list"

        private val METHOD: String = "content://com.skyworth.tv.sdk.provider/method"

        private val COLUMNS: Array<String> = arrayOf("sourceName", "sourceIndex", "displayName")

        /**
         * HDMI ports in port order, then AV, then the tuner; empty where the provider is missing.
         */
        @JvmStatic
        internal fun list(ctx: Context): MutableList<Source> {
            val primary: MutableList<Array<Any>>? = query(ctx, LIST)
            return parseAndSort(
                firstNonEmpty(
                    primary,
                    if (primary == null || primary.isEmpty()) query(ctx, LIST_SDK) else null,
                )
            )
        }

        /** The provider's rows, or null when that authority answers nothing or fails. */
        @JvmStatic
        private fun query(ctx: Context, uri: String): MutableList<Array<Any>>? {
            val rows: MutableList<Array<Any>> = ArrayList()
            try {
                ctx.getContentResolver().query(Uri.parse(uri), COLUMNS, null, null, null).use {
                    c: Cursor? ->
                    if (c == null) return null
                    while (c.moveToNext()) {
                        rows.add(arrayOf<Any>(c.getString(0), c.getInt(1), c.getString(2)))
                    }
                }
            } catch (e: RuntimeException) {
                return null
            }
            return rows
        }

        /**
         * The primary rows when it returned any, otherwise the fallback (which may itself be
         * empty/null).
         */
        @JvmStatic
        internal fun firstNonEmpty(
            primary: MutableList<Array<Any>>?,
            fallback: MutableList<Array<Any>>?,
        ): MutableList<Array<Any>> {
            if (primary != null && !primary.isEmpty()) return primary
            return if (fallback == null) Collections.emptyList() else fallback
        }

        /**
         * Drop nameless rows, default an empty label to the name, and order HDMI ports, then AV,
         * then tuner.
         */
        @JvmStatic
        internal fun parseAndSort(rows: MutableList<Array<Any>>): MutableList<Source> {
            val out: MutableList<Source> = ArrayList()
            if (rows != null) {
                for (row: Array<Any> in rows) {
                    val name: String? = row[0] as? String
                    val label: String? = row[2] as? String
                    if (name == null) continue
                    out.add(
                        Source(
                            name,
                            row[1] as Int,
                            if (label == null || label.isEmpty()) name else label,
                        )
                    )
                }
            }
            Collections.sort(
                out,
                { a, b ->
                    if (a.name.equals(b.name)) Integer.compare(a.index, b.index)
                    else Integer.compare(rank(a.name), rank(b.name))
                },
            )
            return out
        }

        @JvmStatic
        private fun rank(name: String): Int {
            when (name) {
                "HDMI" -> {
                    return 0
                }
                "AV" -> {
                    return 1
                }
                "VOD" -> {
                    return 3
                }
                else -> {
                    return 2
                }
            }
        }

        @JvmStatic
        internal fun open(ctx: Context, source: Source): Boolean {
            val extras: Bundle = Bundle()
            extras.putString("name", source.name)
            extras.putInt("index", source.index)
            try {
                val ret: Bundle? =
                    ctx.getContentResolver()
                        .call(Uri.parse(METHOD), "METHOD_GOTO_SOURCE", null, extras)
                return ret != null && ret.getBoolean("ret")
            } catch (e: RuntimeException) {
                return false
            }
        }
    }
}
