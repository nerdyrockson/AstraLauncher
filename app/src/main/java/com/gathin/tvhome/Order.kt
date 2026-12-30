package com.gathin.tvhome

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import java.util.Collections
import java.util.HashMap

/**
 * The owner's own tile order, set with the reorder button and kept in the launcher's private files
 * (order.txt).
 *
 * Saved tiles come first in this order; apps not in it (new installs) follow by the usual rule
 * (dock_apps, cards, alphabetical) and uninstalled ones simply drop out. The file also records the
 * dock_apps it was made under: when dock_apps changes (a rebuild or a pushed theme), the saved
 * order is ignored, so the new dock takes effect until the owner reorders again.
 *
 * Format, UTF-8 text: {@code tvhome-order 1}, then {@code dock <comma-separated dock_apps>}, then
 * optionally {@code docked <n>}, then one tile key (component, flattened short) per line. {@code
 * docked} says how many of the first keys are in the dock, for fill_dock false, where an app the
 * owner moved into the dock is not in dock_apps (#499). Files without it (older launchers) leave
 * the dock to dock_apps; an older launcher reads the line as a key that matches no tile.
 */
final internal class Order {

    /** dock_apps the order was saved under, comma-joined (package names cannot contain commas). */
    @JvmField internal val dock: String

    @JvmField internal val keys: MutableList<String>

    /** How many of the first keys are in the dock, or -1 when not recorded (dock_apps decides). */
    @JvmField internal val docked: Int

    internal constructor(dock: String, keys: MutableList<String>) : this(dock, keys, -1) {}

    internal constructor(dock: String, keys: MutableList<String>, docked: Int) {
        this.dock = dock
        this.keys = Collections.unmodifiableList(ArrayList(keys))
        this.docked = docked
    }

    // ---- file
    // ------------------------------------------------------------------------------------

    companion object {
        private val TAG: String = "TvHome.Order"

        @JvmField internal val FILE_NAME: String = "order.txt"

        private val MAGIC: String = "tvhome-order 1"

        private val DOCK: String = "dock "

        private val DOCKED: String = "docked "

        @JvmStatic
        internal fun dockKey(dockApps: MutableList<String>): String {
            return java.lang.String.join(",", dockApps)
        }

        @JvmStatic
        internal fun encode(order: Order): String {
            val sb: StringBuilder =
                StringBuilder(MAGIC).append('\n').append(DOCK).append(order.dock).append('\n')
            if (order.docked >= 0) sb.append(DOCKED).append(order.docked).append('\n')
            for (k: String in order.keys) sb.append(k).append('\n')
            return sb.toString()
        }

        /**
         * The order in this text, or null when it is not one (wrong header, a blank or duplicate
         * key).
         */
        @JvmStatic
        internal fun decode(text: String?): Order? {
            if (text == null) return null
            val lines: Array<String> = text.split("\n").toTypedArray()
            if (lines.size < 2 || !lines[0].equals(MAGIC) || !lines[1].startsWith(DOCK)) return null
            var docked: Int = -1
            var first: Int = 2
            if (lines.size > 2 && lines[2].startsWith(DOCKED)) {
                try {
                    docked = Integer.parseInt(lines[2].substring(DOCKED.length))
                } catch (e: NumberFormatException) {
                    return null
                }
                if (docked < 0) return null
                first = 3
            }
            val keys: MutableList<String> = ArrayList()
            run {
                var i: Int = first
                while (i < lines.size) {
                    val k: String = lines[i]
                    if (k.isEmpty()) {
                        if (i == lines.size - 1) break
                        // the trailing newline
                        return null
                    }
                    if (keys.contains(k)) return null
                    keys.add(k)
                    i++
                }
            }
            if (docked > keys.size) return null
            return Order(lines[1].substring(DOCK.length), keys, docked)
        }

        /**
         * Rank of each saved key (0 = first) when the order still applies to these dock_apps, else
         * an empty map. Tiles without a rank sort after every ranked one.
         */
        @JvmStatic
        internal fun ranks(order: Order?, dockApps: MutableList<String>): MutableMap<String, Int> {
            val r: MutableMap<String, Int> = HashMap()
            if (order == null || !order.dock.equals(dockKey(dockApps))) return r
            run {
                var i: Int = 0
                while (i < order.keys.size) {
                    r.put(order.keys.get(i), i)
                    i++
                }
            }
            return r
        }

        /**
         * The saved dock size when the order still applies to these dock_apps and recorded one,
         * else -1.
         */
        @JvmStatic
        internal fun docked(order: Order?, dockApps: MutableList<String>): Int {
            return if (order == null || !order.dock.equals(dockKey(dockApps))) -1 else order.docked
        }

        /**
         * Sort step for two tiles: saved ones first in saved order, then 0 to fall through to the
         * usual rule.
         */
        @JvmStatic
        internal fun compare(ranks: MutableMap<String, Int>, keyA: String, keyB: String): Int {
            val a: Int? = ranks.get(keyA)
            val b: Int? = ranks.get(keyB)
            if (a == null && b == null) return 0
            if (a == null) return 1
            if (b == null) return -1
            return Integer.compare(a, b)
        }

        @JvmStatic
        internal fun file(ctx: Context): File {
            return File(ctx.getFilesDir(), FILE_NAME)
        }

        /**
         * The saved order, or null when there is none or it does not decode (then it is ignored,
         * not deleted).
         */
        @JvmStatic
        internal fun load(file: File): Order? {
            if (!file.exists()) return null
            try {
                val o: Order? = decode(String(AtomicFile(file).readFully(), StandardCharsets.UTF_8))
                if (o == null) Log.w(TAG, file.getName() + " is not valid; ignored")
                return o
            } catch (e: IOException) {
                Log.w(TAG, "cannot read " + file.getName() + ": " + e)
                return null
            }
        }

        /** Writes the order atomically. False (and a log line) when the write failed. */
        @JvmStatic
        internal fun save(file: File, order: Order): Boolean {
            val af: AtomicFile = AtomicFile(file)
            var out: FileOutputStream? = null
            try {
                out = af.startWrite()
                out.write(encode(order).toByteArray(StandardCharsets.UTF_8))
                af.finishWrite(out)
                return true
            } catch (e: IOException) {
                Log.w(TAG, "cannot write " + file.getName() + ": " + e)
                if (out != null) af.failWrite(out)
                return false
            }
        }
    }
}
