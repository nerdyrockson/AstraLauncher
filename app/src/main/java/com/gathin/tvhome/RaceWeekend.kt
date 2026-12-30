package com.gathin.tvhome

import android.content.res.Resources
import java.time.Duration
import java.time.Instant
import java.util.ArrayList
import java.util.Collections
import java.util.Locale

/**
 * Race-weekend mode. A theme's config.json can carry an F1 calendar ({@code race_calendar}, written
 * by tools/race_calendar.py); from shortly before a weekend's first session until the race is over,
 * Home shows a small panel with the next session and a countdown. Scheduling uses the clock against
 * owner-pushed data and is tested on the JVM; display labels use Android resources.
 */
final internal class RaceWeekend {

    internal enum class Status {
        DONE,
        LIVE,
        NEXT,
        LATER,
    }

    final internal class Session {
        /** As written in the calendar: FP1, FP2, FP3, SPRINT QUALI, SPRINT, QUALIFYING or RACE. */
        @JvmField internal val name: String

        @JvmField internal val start: Instant

        internal constructor(name: String, start: Instant) {
            this.name = name.trim().toUpperCase(Locale.ROOT)
            this.start = start
        }

        internal fun isRace(): Boolean {
            return name.equals("RACE")
        }

        /** Roughly how long the session is live; only used to tell live from done. */
        internal fun length(): Duration {
            if (isRace()) return Duration.ofHours(2)
            if (name.equals("SPRINT QUALI")) return Duration.ofMinutes(45)
            return Duration.ofHours(1)
        }

        /** The name in the countdown line: "Qualifying in 2h 14m". */
        internal fun title(res: Resources): String {
            when (name) {
                "FP1" -> {
                    return res.getString(R.string.race_practice_1)
                }
                "FP2" -> {
                    return res.getString(R.string.race_practice_2)
                }
                "FP3" -> {
                    return res.getString(R.string.race_practice_3)
                }
                "SPRINT QUALI" -> {
                    return res.getString(R.string.race_sprint_qualifying)
                }
                "SPRINT" -> {
                    return res.getString(R.string.race_sprint)
                }
                "QUALIFYING" -> {
                    return res.getString(R.string.race_qualifying)
                }
                "RACE" -> {
                    return res.getString(R.string.race_race)
                }
                else -> {
                    return name.get(0).toString() + name.substring(1).toLowerCase(Locale.ROOT)
                }
            }
        }

        /** The name in the session row, kept short so a whole weekend fits on one line. */
        internal fun shortName(res: Resources): String {
            when (name) {
                "FP1" -> {
                    return res.getString(R.string.race_practice_1_short)
                }
                "FP2" -> {
                    return res.getString(R.string.race_practice_2_short)
                }
                "FP3" -> {
                    return res.getString(R.string.race_practice_3_short)
                }
                "SPRINT QUALI" -> {
                    return res.getString(R.string.race_sprint_qualifying_short)
                }
                "SPRINT" -> {
                    return res.getString(R.string.race_sprint_short)
                }
                "QUALIFYING" -> {
                    return res.getString(R.string.race_qualifying_short)
                }
                "RACE" -> {
                    return res.getString(R.string.race_race_short)
                }
                else -> {
                    return name
                }
            }
        }
    }

    final internal class Race {
        @JvmField internal val round: Int

        @JvmField internal val name: String

        @JvmField internal val place: String

        /** In start order; the last one is the race. */
        @JvmField internal val sessions: MutableList<Session>

        internal constructor(
            round: Int,
            name: String,
            place: String,
            sessions: MutableList<Session>,
        ) {
            this.round = round
            this.name = name
            this.place = place
            val sorted: MutableList<Session> = ArrayList(sessions)
            sorted.sortWith({ a, b -> a.start.compareTo(b.start) })
            this.sessions = Collections.unmodifiableList(sorted)
        }

        /**
         * "United States Grand Prix" becomes "United States GP", which fits the panel's top line.
         */
        internal fun shortName(): String {
            return name.replace("Grand Prix", "GP").trim()
        }
    }

    /** What the panel shows at one moment of a race weekend. */
    final internal class State {
        @JvmField internal val race: Race

        /** One per session of {@link #race}, same order. */
        @JvmField internal val statuses: MutableList<Status>

        /** The session on track now, or null. */
        @JvmField internal val live: Session?

        /** The next session to start, or null once the race has started. */
        @JvmField internal val next: Session?

        /** Time until {@link #next} starts; null when there is no next session. */
        @JvmField internal val untilNext: Duration?

        internal constructor(
            race: Race,
            statuses: MutableList<Status>,
            live: Session?,
            next: Session?,
            untilNext: Duration?,
        ) {
            this.race = race
            this.statuses = Collections.unmodifiableList(statuses)
            this.live = live
            this.next = next
            this.untilNext = untilNext
        }

        /**
         * The race is over and the panel is only showing the weekend until {@link #TAIL} runs out.
         */
        internal fun finished(): Boolean {
            return live == null && next == null
        }
    }

    private constructor() {}

    companion object {
        /** The panel shows from this long before a weekend's first session... */
        @JvmField internal val LEAD: Duration = Duration.ofHours(12)

        /**
         * ...until this long after the race starts: a race runs about two hours, then the result
         * settles.
         */
        @JvmField internal val TAIL: Duration = Duration.ofHours(4)

        /** The weekend {@code now} falls in, or null when no race is near. */
        @JvmStatic
        internal fun at(calendar: MutableList<Race>, now: Instant): State? {
            for (race: Race in calendar) {
                if (race.sessions.isEmpty()) continue
                val opens: Instant = race.sessions.get(0).start.minus(LEAD)
                val closes: Instant = race.sessions.get(race.sessions.size - 1).start.plus(TAIL)
                if (now.isBefore(opens) || !now.isBefore(closes)) continue

                val statuses: MutableList<Status> = ArrayList()
                var live: Session? = null
                var next: Session? = null
                for (s: Session in race.sessions) {
                    if (now.isBefore(s.start)) {
                        statuses.add(if (next == null) Status.NEXT else Status.LATER)
                        if (next == null) next = s
                    } else if (now.isBefore(s.start.plus(s.length()))) {
                        statuses.add(Status.LIVE)
                        live = s
                    } else {
                        statuses.add(Status.DONE)
                    }
                }
                return State(
                    race,
                    statuses,
                    live,
                    next,
                    if (next == null) null else Duration.between(now, next.start),
                )
            }
            return null
        }

        /**
         * "42 min", "2h 14m", "1d 3h". Rounded up to the minute, so a session 20 seconds away still
         * reads "1 min" and the countdown never says 0 before the session is live.
         */
        @JvmStatic
        internal fun countdown(res: Resources, d: Duration): String {
            val minutes: Long = Math.max(1, (d.getSeconds() + 59) / 60)
            if (minutes < 60) return res.getString(R.string.race_countdown_minutes, minutes)
            val hours: Long = minutes / 60
            if (hours < 24) return res.getString(R.string.race_countdown_hours, hours, minutes % 60)
            return res.getString(R.string.race_countdown_days, hours / 24, hours % 24)
        }
    }
}
