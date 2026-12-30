package com.gathin.tvhome

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.text.Collator
import java.util.Collections
import java.util.HashSet
import java.util.TreeSet
import java.util.function.IntPredicate

/** Home shortcut choices made from the library, separate from theme defaults and tile ordering. */
final internal class LibraryApps {

    private constructor() {}

    companion object {
        @JvmField internal val MAX_ADDED: Int = 128

        private val RECENT_MS: Long = 7L * 24 * 60 * 60 * 1000

        private val MAX_BYTES: Int = MAX_ADDED * 256

        @JvmStatic
        private fun store(context: Context, removed: Boolean): AtomicFile {
            return AtomicFile(
                File(
                    context.getFilesDir(),
                    if (removed) "library_home_removed.txt" else "library_apps.txt",
                )
            )
        }

        @JvmStatic
        internal fun load(context: Context): MutableSet<String> {
            return read(store(context, false))
        }

        @JvmStatic
        internal fun loadRemoved(context: Context): MutableSet<String> {
            return read(store(context, true))
        }

        @JvmStatic
        private fun read(file: AtomicFile): MutableSet<String> {
            try {
                return readStrict(file)
            } catch (e: IOException) {
                Log.w("TvHome.Library", "Could not read shortcuts", e)
                return Collections.emptySet()
            } catch (e: RuntimeException) {
                Log.w("TvHome.Library", "Could not read shortcuts", e)
                return Collections.emptySet()
            }
        }

        @Throws(IOException::class)
        @JvmStatic
        private fun readStrict(file: AtomicFile): MutableSet<String> {
            if (
                !file.getBaseFile().exists() &&
                    !File(file.getBaseFile().toString() + ".bak").exists()
            )
                return Collections.emptySet()
            file.openRead().use { input: FileInputStream ->
                val bytes: ByteArrayOutputStream = ByteArrayOutputStream()
                val buffer: ByteArray = ByteArray(1024)
                var count: Int
                while ((input.read(buffer).also { count = it }) != -1) {
                    if (bytes.size() + count > MAX_BYTES)
                        throw IOException("Shortcut file too large")
                    bytes.write(buffer, 0, count)
                }
                return decode(String(bytes.toByteArray(), StandardCharsets.UTF_8))
            }
        }

        @JvmStatic
        internal fun save(context: Context, pkg: String, onHome: Boolean): Boolean {
            var additions: MutableSet<String>
            var removed: MutableSet<String>
            try {
                additions = readStrict(store(context, false))
                removed = readStrict(store(context, true))
            } catch (e: IOException) {
                // Never replace unreadable owner choices with an empty list on the next edit.
                Log.w("TvHome.Library", "Keeping unreadable shortcut choices unchanged", e)
                return false
            } catch (e: RuntimeException) {
                // Never replace unreadable owner choices with an empty list on the next edit.
                Log.w("TvHome.Library", "Keeping unreadable shortcut choices unchanged", e)
                return false
            }
            if (onHome) {
                if (!write(store(context, false), additions, pkg, true)) return false
                return !removed.contains(pkg) || write(store(context, true), removed, pkg, false)
            }
            // The removal takes precedence over theme defaults and any previous explicit addition.
            if (!write(store(context, true), removed, pkg, true)) return false
            if (additions.contains(pkg)) write(store(context, false), additions, pkg, false)
            return true
        }

        @JvmStatic
        private fun write(
            file: AtomicFile,
            saved: MutableSet<String>,
            pkg: String,
            added: Boolean,
        ): Boolean {
            var output: FileOutputStream? = null
            try {
                val next: MutableSet<String> = change(saved, pkg, added)
                val bytes: ByteArray = encode(next).toByteArray(StandardCharsets.UTF_8)
                output = file.startWrite()
                output.write(bytes)
                file.finishWrite(output)
                return true
            } catch (e: IOException) {
                if (output != null) file.failWrite(output)
                Log.w("TvHome.Library", "Could not save shortcut choice", e)
                return false
            } catch (e: RuntimeException) {
                if (output != null) file.failWrite(output)
                Log.w("TvHome.Library", "Could not save shortcut choice", e)
                return false
            }
        }

        @JvmStatic
        internal fun visible(
            tvApp: Boolean,
            themeHidden: Boolean,
            explicitlyAdded: Boolean,
        ): Boolean {
            return visible(tvApp, themeHidden, explicitlyAdded, false)
        }

        @JvmStatic
        internal fun visible(
            tvApp: Boolean,
            themeHidden: Boolean,
            explicitlyAdded: Boolean,
            removedFromHome: Boolean,
        ): Boolean {
            return !removedFromHome && (explicitlyAdded || (tvApp && !themeHidden))
        }

        /**
         * The pill after the last Home row: show_library_pill false hides it only while the top-bar
         * button is a way in.
         */
        @JvmStatic
        internal fun showPill(library: Boolean, button: Boolean, pill: Boolean): Boolean {
            return library && (pill || !button)
        }

        /**
         * A package on library_excluded_apps (config.xml): never offered in the catalogue, unlike
         * hidden_apps, which only keeps a package off Home while the catalogue still lists it.
         */
        @JvmStatic
        internal fun excludedFromCatalog(excludedApps: MutableSet<String>, pkg: String): Boolean {
            return excludedApps.contains(pkg)
        }

        /**
         * OK on a library card opens the app (true) or changes its Home shortcut.
         * app_library_selection's OK always changes it; otherwise an app on Home opens, and with
         * library_ok_opens every app does.
         */
        @JvmStatic
        internal fun okOpens(selection: Boolean, openAll: Boolean, onHome: Boolean): Boolean {
            return !selection && (openAll || onHome)
        }

        @JvmStatic
        internal fun recent(installedAt: Long, now: Long): Boolean {
            return installedAt > 0 && installedAt <= now && now - installedAt <= RECENT_MS
        }

        /**
         * Missing shortcuts first; recent installs lead that group. The caller sorts ties by label.
         */
        @JvmStatic
        internal fun comparePriority(
            homeA: Boolean,
            installedA: Long,
            homeB: Boolean,
            installedB: Long,
            now: Long,
        ): Int {
            if (homeA != homeB) return if (homeA) 1 else -1
            if (homeA) return 0
            val recentA: Boolean = recent(installedA, now)
            val recentB: Boolean = recent(installedB, now)
            if (recentA != recentB) return if (recentA) -1 else 1
            return if (recentA) java.lang.Long.compare(installedB, installedA) else 0
        }

        /** After adding a shortcut, prefer another missing app; otherwise stay by a neighbour. */
        @JvmStatic
        internal fun nextFocus(current: Int, count: Int, missing: IntPredicate): Int {
            var current = current
            if (count <= 0) return -1
            current = Math.max(0, Math.min(current, count - 1))
            run {
                var step: Int = 1
                while (step < count) {
                    val candidate: Int = (current + step) % count
                    if (missing.test(candidate)) return candidate
                    step++
                }
            }
            return if (current + 1 < count) current + 1 else Math.max(0, current - 1)
        }

        /**
         * Checked Home apps first, then apps hidden from Home; the caller sorts each group by
         * label.
         */
        @JvmStatic
        internal fun compareHomeGroup(homeA: Boolean, homeB: Boolean): Int {
            return java.lang.Boolean.compare(homeB, homeA)
        }

        /** Keep the next neighbour when a shortcut moves away, or the previous one at the end. */
        @JvmStatic
        internal fun nextAfterRemoval(current: Int, count: Int): Int {
            var current = current
            if (count <= 1) return -1
            current = Math.max(0, Math.min(current, count - 1))
            return if (current + 1 < count) current + 1 else current - 1
        }

        @JvmStatic
        internal fun compareCatalog(
            homeA: Boolean,
            labelA: String,
            packageA: String,
            homeB: Boolean,
            labelB: String,
            packageB: String,
            collator: Collator,
        ): Int {
            val group: Int = compareHomeGroup(homeA, homeB)
            if (group != 0) return group
            val label: Int = collator.compare(labelA, labelB)
            return if (label != 0) label else packageA.compareTo(packageB)
        }

        @JvmStatic
        internal fun change(
            saved: MutableSet<String>,
            pkg: String,
            added: Boolean,
        ): MutableSet<String> {
            if (!validPackage(pkg)) throw IllegalArgumentException("Invalid package")
            val next: MutableSet<String> = HashSet(saved)
            if (added) next.add(pkg) else next.remove(pkg)
            if (next.size > MAX_ADDED) throw IllegalArgumentException("Too many shortcuts")
            return next
        }

        @JvmStatic
        internal fun encode(added: MutableSet<String>): String {
            if (added.size > MAX_ADDED) throw IllegalArgumentException("Too many shortcuts")
            val text: StringBuilder = StringBuilder()
            for (pkg: String in TreeSet(added)) {
                if (!validPackage(pkg)) throw IllegalArgumentException("Invalid package")
                text.append(pkg).append('\n')
            }
            return text.toString()
        }

        @JvmStatic
        internal fun decode(text: String): MutableSet<String> {
            if (text.length > MAX_BYTES) throw IllegalArgumentException("Shortcut file too large")
            val result: MutableSet<String> = HashSet()
            var start: Int = 0
            run {
                for (i in (0)..(text.length)) {
                    if (i < text.length && text.get(i) != '\n') continue
                    if (i == start && i == text.length) break
                    val pkg: String = text.substring(start, i)
                    if (!validPackage(pkg) || !result.add(pkg) || result.size > MAX_ADDED)
                        throw IllegalArgumentException("Invalid shortcut file")
                    start = i + 1
                }
            }
            return result
        }

        @JvmStatic
        internal fun validPackage(pkg: String?): Boolean {
            if (pkg == null || pkg.isEmpty() || pkg.length > 255) return false
            var first: Boolean = true
            run {
                var i: Int = 0
                while (i < pkg.length) {
                    val c: Char = pkg.get(i)
                    if (c == '.') {
                        if (first) return false
                        first = true
                    } else {
                        val letter: Boolean =
                            c.toInt() >= 'a'.toInt() && c.toInt() <= 'z'.toInt() ||
                                c.toInt() >= 'A'.toInt() && c.toInt() <= 'Z'.toInt() ||
                                c == '_'
                        if (
                            !letter && (first || c.toInt() < '0'.toInt() || c.toInt() > '9'.toInt())
                        )
                            return false
                        first = false
                    }
                    i++
                }
            }
            return !first
        }
    }
}
