package com.gathin.tvhome

import android.graphics.*
import android.text.*
import java.util.*
import java.util.regex.*
import org.json.JSONObject

final internal class TrackLyrics {
    @JvmField internal val player: NowPlaying

    @JvmField internal val cues: TreeMap<Long, String> = TreeMap()

    @JvmField internal val tick: Runnable = Runnable { advance() }

    @JvmField internal val paint: TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    internal var key: String = ""
    @JvmField internal var source: String = ""

    @Volatile @JvmField internal var generation: Int = 0

    @JvmField internal var last: Long = Long.MIN_VALUE

    @JvmField internal var layout: StaticLayout? = null

    internal constructor(p: NowPlaying) {
        player = p
        paint.setTypeface(p.view.host.getResources().getFont(R.font.outfit_medium))
        paint.setColor(Color.WHITE)
    }

    internal fun close() {
        generation++
        player.handler.removeCallbacks(tick)
        player.lyrics = null
        player.view.invalidate()
    }

    @JvmField internal var preview: StaticLayout? = null

    private fun fit(
        text: String,
        size: Int,
        maxLines: Int,
        maxHeight: Int,
        color: Int,
    ): StaticLayout {
        var size = size
        val ink: TextPaint = TextPaint(paint)
        ink.setColor(color)
        var result: StaticLayout
        do {
            ink.setTextSize((size--).toFloat())
            result =
                StaticLayout.Builder.obtain(text, 0, text.length, ink, 209)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false)
                    .setMaxLines(maxLines)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build()
        } while (
            size >= 11 &&
                (result.getHeight() > maxHeight ||
                    result.getEllipsisCount(result.getLineCount() - 1) > 0)
        )
        return result
    }

    internal fun message(text: String) {
        preview = null
        layout = fit(text, 16, 3, 61, Color.WHITE)
        player.view.invalidate()
    }

    internal fun showCue(stamp: Long?) {
        var next: Long? = if (stamp == null) cues.firstKey() else cues.higherKey(stamp)
        // Instrumental breaks have a timestamp but no words to preview.
        while (next != null && "♪".equals(cues.get(next))) next = cues.higherKey(next)
        val current: String? = if (stamp == null) "♪" else cues.get(stamp)
        if (next == null) {
            message(current.orEmpty())
            return
        }
        layout = fit(current.orEmpty(), 16, 2, 36, Color.WHITE)
        preview = fit(cues.getValue(next), 13, 2, 57 - layout!!.getHeight(), 0xbfffffff.toInt())
        player.view.invalidate()
    }

    internal fun draw(c: Canvas) {
        player.view.label(c, source, 169f, 33f, 10f, 64f, false)
        if (player.spotlight) player.view.label(c, player.title, 30f, 69f, 12f, 187f, false)
        else player.view.label(c, player.title, 20f, 54f, 12f, 205f, false)
        if (layout == null) return
        val height: Int =
            layout!!.getHeight() + (if (preview == null) 0 else 5 + preview!!.getHeight())
        c.save()
        if (player.spotlight) {
            c.translate(29f, 106 - height * .46f)
            c.scale(.9f, .92f)
        } else c.translate(19f, 92 - height / 2f)
        layout!!.draw(c)
        if (preview != null) {
            c.translate(0f, (layout!!.getHeight() + 5).toFloat())
            preview!!.draw(c)
        }
        c.restore()
    }

    internal fun refresh() {
        if (player.current == null) {
            close()
            return
        }
        if (player.track.equals(key)) {
            if (!cues.isEmpty()) advance()
            return
        }
        key = player.track
        val version: Int = ++generation
        player.handler.removeCallbacks(tick)
        cues.clear()
        last = Long.MIN_VALUE
        val title: String = player.title
        val artist: String = player.performer
        val id: String = key
        val duration: Long = player.duration
        source = ""
        val album: String = player.album
        if (!player.embeddedLyrics.isEmpty()) {
            val local: TimedLyrics = parse(player.embeddedLyrics, "Player")
            if (!local.lines.isEmpty()) {
                load(local)
                return
            }
        }
        val cached: TimedLyrics? = TimedLyrics.cache.get(id)
        if (cached != null) {
            load(cached)
            return
        }
        if (artist.isEmpty()) {
            message("Artist details unavailable")
            return
        }
        message("Finding synced lyrics…")
        Dashboard.pool.execute({
            run {
                var result: TimedLyrics? = null
                try {
                    val row: JSONObject? = TrackData.match(title, artist, duration, true)
                    if (row != null) result = parse(row.optString("syncedLyrics", ""), "LRCLIB")
                } catch (ignored: Exception) {}
                if (result == null || result.lines.isEmpty()) {
                    if (version != generation) return@run
                    try {
                        result = TimedLyrics.better(title, artist, album, duration)
                    } catch (ignored: Exception) {}
                }
                val ready: TimedLyrics? = result
                if (ready != null && !ready.lines.isEmpty()) TimedLyrics.cache.put(id, ready)
                player.handler.post({ run { if (version == generation) load(ready) } })
            }
        })
    }

    internal fun load(data: TimedLyrics?) {
        if (data == null) {
            message("Lyrics unavailable. Reopen to retry.")
            return
        }
        cues.putAll(data.lines)
        source = data.source
        if (cues.isEmpty()) {
            message("No synced lyrics for this track")
            return
        }
        advance()
    }

    internal fun advance() {
        player.handler.removeCallbacks(tick)
        if (cues.isEmpty() || player.lyrics !== this) return
        val pos: Long = player.position()
        val stamp: Long? = cues.floorKey(pos)
        val now: Long = if (pos < 0) -2 else if (stamp == null) -1 else stamp
        if (now != last) {
            last = now
            if (pos < 0) message("Timing unavailable") else showCue(stamp)
        }
        if (player.playing && pos >= 0) {
            val next: Long? = cues.higherKey(pos)
            val speed: Float = player.state!!.getPlaybackSpeed()
            val wait: Long =
                (if (next == null || speed <= 0) 500 else Math.round((next - pos) / speed)).toLong()
            player.handler.postDelayed(tick, Math.min(500, Math.max(16, wait)))
        }
    }

    companion object {
        @JvmStatic
        internal fun parse(lrc: String, name: String): TimedLyrics {
            val result: TimedLyrics = TimedLyrics(name)
            val stamp: Pattern = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")
            for (line: String in lrc.split("\\r?\\n")) {
                val m: Matcher = stamp.matcher(line)
                val words: String = m.replaceAll("").trim()
                m.reset()
                while (m.find()) {
                    var t: Long =
                        60000L * Integer.parseInt(m.group(1)) + 1000L * Integer.parseInt(m.group(2))
                    if (m.group(3) != null)
                        t += Integer.parseInt((m.group(3) + "000").substring(0, 3))
                    result.lines.put(t, if (words.isEmpty()) "♪" else words)
                }
            }
            return result
        }
    }
}
