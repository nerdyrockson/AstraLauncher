package com.gathin.tvhome

import android.content.*
import android.graphics.*
import android.media.*
import android.media.session.*
import android.os.*
import android.view.KeyEvent

final internal class NowPlaying {

    @JvmField internal val spotlight: Boolean
    @JvmField internal val studio: Boolean

    @JvmField internal val view: Dashboard

    @JvmField internal val manager: MediaSessionManager

    @JvmField internal val access: ComponentName

    @JvmField internal val handler: Handler = Handler(Looper.getMainLooper())

    @JvmField
    internal val listener: MediaSessionManager.OnActiveSessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener(this::choose)

    @JvmField internal var current: MediaController? = null

    @JvmField internal var listening: Boolean = false
    @JvmField internal var playing: Boolean = false

    @JvmField internal var button: Int = 1

    internal var title: String = "Nothing playing"
    internal var artist: String = "Play to resume"

    @JvmField internal var cover: Bitmap? = null

    @JvmField internal var track: String = ""
    @JvmField internal var performer: String = ""
    @JvmField internal var artKey: String = ""

    @JvmField internal var artVersion: Int = 0

    @JvmField internal var album: String = ""
    @JvmField internal var embeddedLyrics: String = ""

    @JvmField internal var lyrics: TrackLyrics? = null

    internal fun position(): Long {
        if (state == null || state!!.getPosition() < 0) return -1
        var pos: Double = state!!.getPosition().toDouble()
        if (
            state!!.getState() == PlaybackState.STATE_PLAYING &&
                state!!.getLastPositionUpdateTime() > 0
        )
            pos +=
                (SystemClock.elapsedRealtime() - state!!.getLastPositionUpdateTime()) *
                    state!!.getPlaybackSpeed()
        return Math.max(0, pos.toLong())
    }

    internal fun requestArt(uri: android.net.Uri?) {
        val key: String = track + "|" + uri
        if (key.equals(artKey)) return
        artKey = key
        val token: Int = ++artVersion
        cover = TrackData.art.get(key)
        if (cover != null || (uri == null && performer.isEmpty())) return
        val song: String = title
        val artistName: String = performer
        val length: Long = duration
        val ctx: Context = view.host.getApplicationContext()
        Dashboard.pool.execute({
            run {
                val result: Bitmap? = TrackData.artwork(ctx, uri, song, artistName, length)
                if (result != null) TrackData.art.put(key, result)
                handler.post({
                    run {
                        if (token == artVersion) {
                            cover = result
                            view.invalidate()
                        }
                    }
                })
            }
        })
    }

    @JvmField internal var duration: Long = 0L

    @JvmField internal var state: PlaybackState? = null

    @JvmField internal val tick: Runnable = Runnable { progress() }

    @JvmField
    internal val callback: MediaController.Callback =
        object : MediaController.Callback() {
            public override fun onPlaybackStateChanged(s: PlaybackState?) {
                sync()
            }

            public override fun onMetadataChanged(m: MediaMetadata?) {
                update()
            }

            public override fun onSessionDestroyed() {
                sync()
            }
        }

    internal constructor(v: Dashboard) {
        view = v
        val pack: IconPack = IconPack.read(v.host)
        primaryTint = WidgetIcons.mediaTint(pack, true)
        secondaryTint = WidgetIcons.mediaTint(pack, false)
        val style: WidgetStyle =
            WidgetStyle.read(v.host.getSharedPreferences(Config.SETTINGS_NAME, 0), SPOTLIGHT)
        spotlight = style === WidgetStyle.SPOTLIGHT
        studio = style === WidgetStyle.STUDIO
        manager = v.host.getSystemService(MediaSessionManager::class.java)
        access = ComponentName(v.host, PlaybackAccess::class.java)
    }

    internal fun start() {
        if (!listening)
            try {
                manager.addOnActiveSessionsChangedListener(listener, access, handler)
                listening = true
            } catch (ignored: SecurityException) {}
        sync()
    }

    internal fun stop() {
        spin.pause()
        if (lyrics != null) lyrics!!.close()
        artVersion++
        artKey = ""
        if (listening) manager.removeOnActiveSessionsChangedListener(listener)
        listening = false
        if (current != null) current!!.unregisterCallback(callback)
        current = null
        handler.removeCallbacks(tick)
    }

    internal fun sync() {
        if (listening)
            try {
                choose(manager.getActiveSessions(access))
                return
            } catch (ignored: SecurityException) {}
        choose(null)
    }

    internal fun choose(list: MutableList<MediaController>?) {
        var best: MediaController? = null
        if (list != null)
            for (m: MediaController in list) {
                val s: PlaybackState? = m.getPlaybackState()
                if (active(s)) {
                    best = m
                    break
                }
                if (best == null && s != null && s.getState() == PlaybackState.STATE_PAUSED)
                    best = m
            }
        if (
            current == null ||
                best == null ||
                !best.getSessionToken().equals(current!!.getSessionToken())
        ) {
            if (current != null) current!!.unregisterCallback(callback)
            current = best
            if (current != null) current!!.registerCallback(callback, handler)
        }
        update()
    }

    internal fun update() {
        title = "Nothing playing"
        artist = "Play to resume"
        duration = 0
        performer = ""
        album = ""
        embeddedLyrics = ""
        var embedded: Bitmap? = null
        var uri: android.net.Uri? = null
        state = if (current == null) null else current!!.getPlaybackState()
        playing = active(state)
        if (!rotating()) spin.pause()
        if (current != null) {
            var app: String = current!!.getPackageName()
            try {
                val pm: android.content.pm.PackageManager = view.host.getPackageManager()
                app = pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString()
            } catch (ignored: android.content.pm.PackageManager.NameNotFoundException) {}
            title = app
            artist = if (playing) "Playing" else "Paused"
            val meta: MediaMetadata? = current!!.getMetadata()
            if (meta != null) {
                val d: MediaDescription = meta.getDescription()
                val record: String? = meta.getString(MediaMetadata.METADATA_KEY_ALBUM)
                if (record != null) album = record
                for (field: String in
                    arrayOf<String>(
                        "android.media.metadata.LYRICS",
                        "android.media.metadata.SYNCED_LYRICS",
                        "lyrics",
                    )) {
                    val value: String? = meta.getString(field)
                    if (value != null && value.startsWith("[") && value.length < 200000) {
                        embeddedLyrics = value
                        break
                    }
                }
                if (!android.text.TextUtils.isEmpty(d.getTitle())) {
                    title = d.getTitle()!!.toString()
                    artist =
                        if (android.text.TextUtils.isEmpty(d.getSubtitle())) app
                        else d.getSubtitle()!!.toString()
                }
                embedded = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                if (embedded == null) embedded = meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
                if (embedded == null) embedded = d.getIconBitmap()
                uri = d.getIconUri()
                var raw: String? = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
                if (raw == null || raw.trim().isEmpty())
                    raw = meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                if (raw == null && d.getSubtitle() != null) raw = d.getSubtitle()!!.toString()
                if (raw != null && d.getTitle() != null)
                    performer = raw.replaceFirst("(?i) - topic$", "").trim()
                if (!performer.isEmpty()) artist = performer
                duration = meta.getLong(MediaMetadata.METADATA_KEY_DURATION)
            }
        }
        val previousTrack: String = track
        track =
            (if (current == null) "" else current!!.getPackageName()) +
                "|" +
                title +
                "|" +
                performer +
                "|" +
                album +
                "|" +
                duration +
                "|" +
                embeddedLyrics.hashCode()
        if (!track.equals(previousTrack)) spin.reset()
        if (embedded != null && !embedded.isRecycled()) {
            artVersion++
            artKey = ""
            cover = embedded
        } else requestArt(uri)
        if (lyrics != null) lyrics!!.refresh()
        describe()
        progress()
    }

    internal fun progress() {
        handler.removeCallbacks(tick)
        view.invalidate()
        if (playing && duration > 0 && listening) handler.postDelayed(tick, 1000)
    }

    internal fun describe() {
        if (view.mediaFocus)
            view.setContentDescription(
                "Now Playing, " +
                    title +
                    ", " +
                    (if (button == 3) (if (lyrics == null) "Synced lyrics" else "Show artwork")
                    else if (button == 0) "Previous"
                    else if (button == 2) "Next" else if (playing) "Pause" else "Play")
            )
    }

    internal fun key(k: Int): Boolean {
        if (k == 21 || k == 22) {
            if (k == 22 && button == 3) {
                view.focusPanel(false)
                return true
            }
            button = Math.max(0, button + (if (k == 21) -1 else 1))
            describe()
            view.invalidate()
            return true
        }
        if (k != 23 && k != 66 && k != KeyEvent.KEYCODE_BUTTON_A) return false
        if (button == 3) {
            if (current == null)
                android.widget.Toast.makeText(
                        view.host,
                        "Play a song to see synced lyrics",
                        android.widget.Toast.LENGTH_SHORT,
                    )
                    .show()
            else if (lyrics == null) {
                lyrics = TrackLyrics(this)
                lyrics!!.refresh()
            } else lyrics!!.close()
            describe()
            return true
        }
        transport(button)
        return true
    }

    internal fun transport(button: Int) {
        val code: Int =
            if (button == 0) KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else if (button == 2) KeyEvent.KEYCODE_MEDIA_NEXT else KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        if (current != null) {
            val controls: MediaController.TransportControls = current!!.getTransportControls()
            if (button == 0) controls.skipToPrevious()
            else if (button == 2) controls.skipToNext()
            else if (playing) controls.pause() else controls.play()
        } else {
            val audio: AudioManager = view.host.getSystemService(AudioManager::class.java)
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
    }

    private val wavePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val wavePath: Path = Path()

    private fun drawWave(c: Canvas) {
        val ms: Long = position()
        val timed: Boolean = duration > 0 && ms >= 0
        val length: Float = if (timed) 207f * Math.min(1f, ms / duration.toFloat()) else 207f
        val y: Float = 132f
        val head: Float = 20f + length
        wavePaint.setStyle(Paint.Style.STROKE)
        wavePaint.setStrokeWidth(2.5f)
        wavePaint.setStrokeCap(Paint.Cap.ROUND)
        wavePaint.setColor(0x54ffffff)
        if (timed && head + 7 < 227) c.drawLine(head + 7, y, 227f, y, wavePaint)
        wavePaint.setColor(if (timed) Liquid.tone(0xffc7f7ff.toInt()) else 0x60ffffff)
        wavePath.rewind()
        wavePath.moveTo(20f, y)
        // Taper both ends so the marker stays level even on short tracks.
        run {
            var i: Int = 1
            while (i < length) {
                val fade: Float = Math.min(1f, Math.min(i.toFloat(), length - i) / 8f)
                val offset: Float =
                    (if (timed) 3.5f else 1.75f) * fade * Math.sin(i * Math.PI / 10).toFloat()
                wavePath.lineTo(20f + i, y + offset)
                i++
            }
        }
        wavePath.lineTo(head, y)
        c.drawPath(wavePath, wavePaint)
        if (timed) {
            wavePaint.setStyle(Paint.Style.FILL)
            wavePaint.setColor(Color.WHITE)
            c.drawCircle(head, y, 4f, wavePaint)
        }
    }

    private val hero: RectF = RectF(18f, 50f, 229f, 204f)

    private val crop: Rect = Rect()

    private val mask: Path = Path()

    private val shade: Shader =
        LinearGradient(
            0f,
            51f,
            0f,
            204f,
            intArrayOf(0x05040a16, 0x99040a16.toInt(), 0xe9040a16.toInt(), 0xf5040a16.toInt()),
            floatArrayOf(0f, .32f, .62f, 1f),
            Shader.TileMode.CLAMP,
        )

    private val idle: Shader =
        LinearGradient(
            18f,
            50f,
            210f,
            177f,
            Liquid.palette(0xff466884.toInt(), 0xff1a334e.toInt(), 0xff14223a.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )

    @JvmField internal val spin: RecordSpin = RecordSpin()

    private fun rotating(): Boolean {
        return studio &&
            listening &&
            state != null &&
            state!!.getState() == PlaybackState.STATE_PLAYING &&
            state!!.getPlaybackSpeed() != 0.toFloat() &&
            lyrics == null &&
            view.isShown() &&
            view.getWindowVisibility() == android.view.View.VISIBLE
    }

    private val disc: Path = Path()

    private val sleeve: RectF = RectF(24f, 55f, 92f, 123f)

    private fun drawStudio(c: Canvas) {
        val p: Paint = view.p
        p.setColor(0x55ffffff)
        c.drawCircle(58f, 89f, 40f, p)
        p.setColor(0xff111624.toInt())
        c.drawCircle(58f, 89f, 39f, p)
        p.setColor(0xff414757.toInt())
        c.drawCircle(58f, 89f, 36f, p)
        if (cover != null && !cover!!.isRecycled()) {
            if (disc.isEmpty()) disc.addCircle(58f, 89f, 34f, Path.Direction.CW)
            val w: Int = cover!!.getWidth()
            val h: Int = cover!!.getHeight()
            val s: Int = Math.min(w, h)
            crop.set((w - s) / 2, (h - s) / 2, (w + s) / 2, (h + s) / 2)
            c.save()
            c.clipPath(disc)
            p.setColor(Color.WHITE)
            val moving: Boolean = rotating()
            c.rotate(spin.angle(SystemClock.uptimeMillis(), moving), 58f, 89f)
            c.drawBitmap(cover!!, crop, sleeve, p)
            c.restore()
            if (moving) view.postInvalidateDelayed(40)
        } else {
            run {
                var i: Int = 0
                while (i < 5) {
                    val h: Int = 32 - 9 * Math.abs(i - 2)
                    view.box(
                        c,
                        40f + 8 * i,
                        89 - h / 2f,
                        4f,
                        (h).toFloat(),
                        2f,
                        Liquid.tone(0xff91f2d5.toInt()),
                    )
                    i++
                }
            }
        }
        view.label(c, title, 109f, 75f, 16f, 121f, true)
        view.label(c, artist, 109f, 95f, 13f, 121f, false)
        val ms: Long = position()
        if (duration > 0 && ms >= 0) {
            val times: String =
                String.format(
                    java.util.Locale.US,
                    "%d:%02d  /  %d:%02d",
                    ms / 60000,
                    ms / 1000 % 60,
                    duration / 60000,
                    duration / 1000 % 60,
                )
            view.label(c, times, 109f, 116f, 12f, 120f, false)
        }
    }

    private fun drawSpotlight(c: Canvas) {
        val p: Paint = view.p
        if (mask.isEmpty()) mask.addRoundRect(hero, 14f, 14f, Path.Direction.CW)
        c.save()
        c.clipPath(mask)
        p.setColor(Color.WHITE)
        if (cover != null && !cover!!.isRecycled()) {
            val w: Int = cover!!.getWidth()
            val h: Int = cover!!.getHeight()
            val scale: Float = Math.max(hero.width() / w, hero.height() / h)
            val x: Int = ((w - hero.width() / scale) * .5f).toInt()
            val y: Int = ((h - hero.height() / scale) * .26f).toInt()
            crop.set(x, y, w - x, Math.min(h, y + Math.round(hero.height() / scale)))
            c.drawBitmap(cover!!, crop, hero, p)
        } else {
            p.setShader(idle)
            c.drawRect(hero, p)
            p.setShader(null)
            run {
                var i: Int = 0
                while (i < 32) {
                    val h: Float =
                        6 + 26 * Math.abs(Math.sin(.42 * i) * Math.cos(.17 * i)).toFloat()
                    view.box(c, 29f + 6 * i, 74 - h / 2, 3f, h, 1.5f, 0x69ffffff)
                    i++
                }
            }
        }
        p.setColor(Color.WHITE)
        p.setShader(shade)
        c.drawRect(hero, p)
        p.setShader(null)
        if (lyrics != null) c.drawColor(0xa1101728.toInt())
        c.restore()
        if (lyrics != null) lyrics!!.draw(c)
        else {
            view.label(c, title, 30f, 104f, 18f, 187f, true)
            view.label(c, artist, 30f, 123f, 13f, 187f, false)
            if (duration > 0 && position() >= 0) {
                val left: Long = Math.max(0, duration - position()) / 1000
                view.label(
                    c,
                    String.format(java.util.Locale.US, "−%d:%02d", left / 60, left % 60),
                    179f,
                    33f,
                    12f,
                    54f,
                    false,
                )
            }
        }
    }

    internal fun draw(c: Canvas) {
        val p: Paint = view.p
        view.headers.draw(c, true)
        view.label(c, "Now Playing", 47f, 34f, 19f, 117f, true)
        if (lyrics != null || cover == null || cover!!.isRecycled()) spin.pause()
        if (spotlight) drawSpotlight(c)
        else if (lyrics != null) {
            lyrics!!.draw(c)
        } else if (studio) {
            drawStudio(c)
        } else {
            view.box(c, 20f, 51f, 60f, 60f, 12f, 0x5108152a)
            if (cover != null && !cover!!.isRecycled()) {
                val dst: RectF = RectF(20f, 51f, 80f, 111f)
                val clip: Path = Path()
                clip.addRoundRect(dst, 12f, 12f, Path.Direction.CW)
                val w: Int = cover!!.getWidth()
                val h: Int = cover!!.getHeight()
                val size: Int = Math.min(w, h)
                c.save()
                c.clipPath(clip)
                p.setColor(Color.WHITE)
                c.drawBitmap(
                    cover!!,
                    Rect((w - size) / 2, (h - size) / 2, (w + size) / 2, (h + size) / 2),
                    dst,
                    p,
                )
                c.restore()
            } else {
                val heights: IntArray = intArrayOf(12, 25, 36, 19, 28)
                run {
                    var i: Int = 0
                    while (i < 5) {
                        view.box(
                            c,
                            32f + 8 * i,
                            81 - heights[i] * .5f,
                            4.5f,
                            heights[i].toFloat(),
                            2f,
                            Liquid.tone(0xffa5e5ff.toInt()),
                        )
                        i++
                    }
                }
            }
            view.label(c, title, 91f, 77f, 15f, 142f, true)
            view.label(c, artist, 91f, 98f, 12f, 138f, false)
        }
        if (spotlight) {
            c.save()
            c.translate(0f, 14f)
            c.scale(.885f, 1f, 123.5f, 132f)
            drawWave(c)
            c.restore()
            c.save()
            c.translate(0f, 3f)
            c.scale(.87f, .82f, 123.5f, 175f)
        } else if (studio) {
            c.save()
            c.translate(0f, 7f)
            drawWave(c)
            c.restore()
        } else drawWave(c)
        run {
            var i: Int = 0
            while (i < 4) {
                drawControl(c, i)
                i++
            }
        }
        if (spotlight) c.restore()
    }

    private val primaryTint: Paint
    private val secondaryTint: Paint

    private val control: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val playMark: Path =
        androidx.core.graphics.PathParser.createPathFromPathData(
            "M-7,-8 Q-7,-12 -3.5,-10 L10,-2 Q13,0 10,2 L-3.5,10 Q-7,12 -7,8 Z"
        )

    private val bubble: Path =
        androidx.core.graphics.PathParser.createPathFromPathData(
            "M-7,-9 H7 Q11,-9 11,-5 V3 Q11,7 7,7 H0 L-5,11 V7 H-7 Q-11,7 -11,3 V-5 Q-11,-9 -7,-9 Z"
        )

    private val surface: Shader =
        LinearGradient(0f, -21f, 0f, 21f, 0x30ffffff, 0x0affffff, Shader.TileMode.CLAMP)

    private val edge: Shader =
        LinearGradient(
            -19f,
            -20f,
            19f,
            20f,
            intArrayOf(0x80ffffff.toInt(), 0x20ffffff, 0x12ffffff, 0x56ffffff),
            null,
            Shader.TileMode.CLAMP,
        )

    private fun drawControl(c: Canvas, i: Int) {
        val selected: Boolean = view.hasFocus() && view.mediaFocus && button == i
        val active: Boolean = i == 3 && lyrics != null
        val half: Float = (if (i == 1) 23 else 20).toFloat()
        val r: Float = half
        c.save()
        c.translate(41f + 55 * i, 175f)
        val p: Paint = control
        p.setShader(null)
        p.setStyle(Paint.Style.FILL)
        p.setColor(
            if (selected) 0xfff6fbff.toInt()
            else if (active) Liquid.tone(0x99569cca.toInt())
            else if (i == 1) 0x65ffffff else 0x21102135
        )
        c.drawRoundRect(-half, -half, half, half, r, r, p)
        p.setColor(Color.WHITE)
        if (!selected) {
            p.setShader(surface)
            c.drawRoundRect(-half, -half, half, half, r, r, p)
            p.setShader(edge)
        }
        p.setStyle(Paint.Style.STROKE)
        p.setStrokeWidth(if (selected) 1.6f else 1f)
        val b: Float = half + (if (selected) 3 else 0)
        c.drawRoundRect(-b, -b, b, b, r + b - half, r + b - half, p)
        val tint: Paint = if (i == 1 || i == 3) primaryTint else secondaryTint
        p.setShader(if (selected) null else tint.getShader())
        p.setColor(if (selected) 0xff112135.toInt() else tint.getColor())
        p.setStyle(Paint.Style.FILL)
        if (i == 3) {
            p.setStyle(Paint.Style.STROKE)
            p.setStrokeJoin(Paint.Join.ROUND)
            p.setStrokeCap(Paint.Cap.ROUND)
            p.setStrokeWidth(1.9f)
            c.drawPath(bubble, p)
            c.drawLine(-5.5f, -3.5f, 5.5f, -3.5f, p)
            c.drawLine(-5.5f, 1.3f, 2f, 1.3f, p)
            if (active) {
                p.setStyle(Paint.Style.FILL)
                p.setShader(null)
                p.setColor(Color.WHITE)
                c.drawRoundRect(-5f, 26f, 5f, 29f, 1.5f, 1.5f, p)
            }
        } else if (i == 1 && playing) {
            c.drawRoundRect(-8f, -10f, -2f, 10f, 2f, 2f, p)
            c.drawRoundRect(2f, -10f, 8f, 10f, 2f, 2f, p)
        } else {
            if (i != 1) {
                if (i == 0) c.scale(-1f, 1f)
                c.drawRoundRect(6f, -8f, 9f, 8f, 1.5f, 1.5f, p)
                c.translate(-3f, 0f)
                c.scale(.79f, .79f)
            }
            c.drawPath(playMark, p)
        }
        c.restore()
    }

    companion object {
        @JvmField internal val SPOTLIGHT: String = "now_playing_spotlight"

        @JvmStatic
        internal fun active(s: PlaybackState?): Boolean {
            return s != null &&
                (s.getState() == PlaybackState.STATE_PLAYING ||
                    s.getState() == PlaybackState.STATE_BUFFERING ||
                    s.getState() == PlaybackState.STATE_CONNECTING)
        }
    }
}
