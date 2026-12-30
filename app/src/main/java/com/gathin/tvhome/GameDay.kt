package com.gathin.tvhome

import android.content.ContentResolver
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.ArrayList
import java.util.Collections
import java.util.Comparator
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * game_day (config.xml or a theme): each team's next game in the race panel's place, from an add-on
 * such as Game Day, rotating with the theme's F1 weekend. The launcher only reads what the add-on
 * publishes and stays offline. Contract: docs/modules.md.
 */
final internal class GameDay {

    private val ctx: Context

    private val uri: Uri

    private val main: Handler

    private val onChange: Runnable

    private val io: ExecutorService = Executors.newSingleThreadExecutor()

    private val observer: ContentObserver

    private var watching: Boolean = false

    private var turns: MutableList<Turn> = Collections.emptyList()

    private var turnSeconds: Int = TURN_DEFAULT

    private constructor(ctx: Context, uri: Uri, main: Handler, onChange: Runnable) {
        this.ctx = ctx
        this.uri = uri
        this.main = main
        this.onChange = onChange
        observer =
            object : ContentObserver(main) {

                public override fun onChange(selfChange: Boolean) {
                    read()
                }
            }
    }

    /** Home is on screen: read now and watch for changes. */
    internal fun start() {
        if (!watching) {
            try {
                ctx.getContentResolver().registerContentObserver(uri, false, observer)
                watching = true
            } catch (e: SecurityException) {
                // The add-on's provider went away; the panel keeps what it had.
            }
        }
        read()
    }

    /** Home is off screen: nothing runs until it is back. */
    internal fun stop() {
        if (watching) ctx.getContentResolver().unregisterContentObserver(observer)
        watching = false
    }

    internal fun shutdown() {
        stop()
        io.shutdownNow()
    }

    /**
     * One query off the main thread (the provider lives in the add-on's process), then onChange on
     * the main thread.
     */
    internal fun read() {
        try {
            io.execute({
                run {
                    val rows: MutableList<Array<Any?>> = ArrayList()
                    try {
                        ctx.getContentResolver().query(uri, COLUMNS, null, null, null).use {
                            c: Cursor? ->
                            while (c != null && c.moveToNext()) {
                                rows.add(
                                    arrayOf<Any?>(
                                        c.getString(0),
                                        c.getString(1),
                                        c.getLong(2),
                                        c.getLong(3),
                                        c.getInt(4),
                                        c.getString(5),
                                        c.getInt(6),
                                    )
                                )
                            }
                        }
                    } catch (gone: RuntimeException) {
                        // Uninstalled or crashed mid-query: keep what is on screen.
                        return@run
                    }
                    val parsed: MutableList<Turn> = fromRows(rows)
                    val seconds: Int = turnSeconds(rows)
                    main.post({
                        run {
                            turns = parsed
                            turnSeconds = seconds
                            onChange.run()
                        }
                    })
                }
            })
        } catch (shutDown: RejectedExecutionException) {
            // Home is being destroyed.
        }
    }

    internal fun turns(): MutableList<Turn> {
        return turns
    }

    internal fun turnSeconds(): Int {
        return turnSeconds
    }

    /**
     * One turn in the rotation: a game from the add-on, or the theme's F1 weekend ({@link #f1}).
     */
    final internal class Turn {
        @JvmField internal val topLine: String

        /** "Puck drop": the countdown reads "Puck drop in 2h 18m". */
        @JvmField internal val word: String

        /**
         * For the F1 turn: when its next session starts, or now while one is live (the sort key).
         */
        @JvmField internal val startMs: Long

        @JvmField internal val endMs: Long

        /** ARGB, for the short bar. */
        @JvmField internal val colour: Int

        @JvmField internal val f1: Boolean

        internal constructor(
            topLine: String,
            word: String,
            startMs: Long,
            endMs: Long,
            colour: Int,
        ) : this(topLine, word, startMs, endMs, colour, false) {}

        internal constructor(
            topLine: String,
            word: String,
            startMs: Long,
            endMs: Long,
            colour: Int,
            f1: Boolean,
        ) {
            this.topLine = topLine
            this.word = word
            this.startMs = startMs
            this.endMs = endMs
            this.colour = colour
            this.f1 = f1
        }
    }

    companion object {
        @JvmField internal val META: String = "com.gathin.tvhome.games"

        @JvmField internal val TURN_DEFAULT: Int = 30

        private val COLUMNS: Array<String> =
            arrayOf("top_line", "word", "start_ms", "end_ms", "colour", "calendar", "turn_seconds")

        /**
         * Null when the key is empty, the package is not installed, or it names no provider of its
         * own in a {@value #META} meta-data. Naming the package is the owner's opt-in.
         */
        @JvmStatic
        internal fun create(
            ctx: Context,
            pkg: String?,
            main: Handler,
            onChange: Runnable,
        ): GameDay? {
            if (pkg == null || pkg.trim().isEmpty()) return null
            try {
                val pm: PackageManager = ctx.getPackageManager()
                val info: ApplicationInfo =
                    pm.getApplicationInfo(pkg.trim(), PackageManager.GET_META_DATA)
                val authority: String? =
                    if (info.metaData == null) null else info.metaData.getString(META)
                if (authority == null || authority.trim().isEmpty()) return null
                // The provider must be the named package's own, not another app's that claims the
                // authority.
                val provider: ProviderInfo? = pm.resolveContentProvider(authority.trim(), 0)
                if (provider == null || !pkg.trim().equals(provider.packageName)) return null
                val uri: Uri =
                    Uri.Builder()
                        .scheme(ContentResolver.SCHEME_CONTENT)
                        .authority(authority.trim())
                        .appendPath("turns")
                        .build()
                return GameDay(ctx, uri, main, onChange)
            } catch (e: PackageManager.NameNotFoundException) {
                return null
            }
        }

        /**
         * The add-on's rows as turns; a row without a top line or with impossible times is skipped.
         */
        @JvmStatic
        internal fun fromRows(rows: MutableList<Array<Any?>>): MutableList<Turn> {
            val out: MutableList<Turn> = ArrayList()
            for (r: Array<Any?> in rows) {
                if (!(r[0] is String) || (r[0] as String).isEmpty()) continue
                val start: Long = if (r[2] is Number) (r[2] as Number).toLong() else -1
                val end: Long = if (r[3] is Number) (r[3] as Number).toLong() else -1
                if (start < 0 || end <= start) continue
                val word: String = if (r[1] is String) r[1] as String else ""
                val colour: Int =
                    if (r[4] is Number) (r[4] as Number).toInt() else 0xFFFFFFFF.toInt()
                out.add(Turn(r[0] as String, word, start, end, colour))
            }
            return out
        }

        /**
         * 10 to 120 seconds per turn, as the add-on's settings allow; anything else is the default.
         */
        @JvmStatic
        internal fun turnSeconds(rows: MutableList<Array<Any?>>): Int {
            if (rows.isEmpty() || !(rows.get(0)[6] is Number)) return TURN_DEFAULT
            val s: Int = (rows.get(0)[6] as Number).toInt()
            return if (s >= 10 && s <= 120) s else TURN_DEFAULT
        }

        /**
         * The turns to rotate through, soonest first: the games that have not ended, and the F1
         * weekend as one turn while the race panel would show it (sorted by its next session, or
         * now while a session is live).
         */
        @JvmStatic
        internal fun merge(
            games: MutableList<Turn>,
            f1: RaceWeekend.State?,
            nowMs: Long,
        ): MutableList<Turn> {
            val out: MutableList<Turn> = ArrayList()
            for (t: Turn in games) {
                if (t.endMs > nowMs) out.add(t)
            }
            if (f1 != null) {
                val key: Long =
                    if (f1.live == null && f1.next != null) f1.next.start.toEpochMilli() else nowMs
                out.add(Turn("", "", key, Long.MAX_VALUE, 0, true))
            }
            Collections.sort(out, Comparator.comparingLong({ t -> t.startMs }))
            return out
        }

        /** Which turn is on screen, {@code sinceMs} after the rotation started. */
        @JvmStatic
        internal fun current(count: Int, sinceMs: Long, turnSeconds: Int): Int {
            if (count <= 0) return 0
            return ((Math.max(0, sinceMs) / (turnSeconds * 1000L)) % count).toInt()
        }

        /** Milliseconds until the next turn, {@code sinceMs} after the rotation started. */
        @JvmStatic
        internal fun delayToNextTurn(sinceMs: Long, turnSeconds: Int): Long {
            val turnMs: Long = turnSeconds * 1000L
            return turnMs - Math.floorMod(sinceMs, turnMs)
        }

        @JvmStatic
        internal fun live(t: Turn, nowMs: Long): Boolean {
            return nowMs >= t.startMs && nowMs < t.endMs
        }

        @JvmStatic
        internal fun until(t: Turn, nowMs: Long): Duration {
            return Duration.ofMillis(t.startMs - nowMs)
        }

        /**
         * When a game starts, under its top line: "TUE 27 OCT · 7:00 PM". The date is the clock's
         * own {@code date_format} with the day and month names shortened, so it reads in the same
         * order in every language; the time follows the clock's 12 or 24 hours, as the F1 session
         * times do.
         */
        @JvmStatic
        internal fun `when`(
            startMs: Long,
            datePattern: String,
            is24: Boolean,
            locale: Locale,
            zone: ZoneId,
        ): String {
            val time: String = if (is24) "HH:mm" else "h:mm a"
            val date: String =
                datePattern
                    .replace("EEEE", "EEE")
                    .replace("MMMM", "MMM")
                    .replace("LLLL", "LLL")
                    .replace(Regex(" {2,}"), " ")
                    .trim()
            var f: DateTimeFormatter
            try {
                f = DateTimeFormatter.ofPattern(date + " '·' " + time, locale)
            } catch (badPattern: IllegalArgumentException) {
                f = DateTimeFormatter.ofPattern("EEE d MMM '·' " + time, locale)
            }
            return f.withZone(zone).format(Instant.ofEpochMilli(startMs)).toUpperCase(locale)
        }
    }
}
