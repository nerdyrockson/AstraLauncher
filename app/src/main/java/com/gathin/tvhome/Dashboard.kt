package com.gathin.tvhome

import android.app.*
import android.content.*
import android.database.Cursor
import android.graphics.*
import android.net.Uri
import android.os.*
import android.text.*
import android.view.*
import java.io.*
import java.net.*
import java.util.*
import java.util.concurrent.*

final internal class Dashboard : View {

    @JvmField
    internal val p: TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    @JvmField internal val bold: Typeface = getResources().getFont(R.font.outfit_medium)

    @JvmField internal val body: Typeface = getResources().getFont(R.font.outfit_regular)

    @JvmField internal val pending: MutableSet<String> = HashSet()

    @JvmField internal val host: Activity

    private val selector: Liquid = Liquid(Liquid.FOCUS)

    @JvmField internal val leftLens: Liquid = Liquid(Liquid.SHELF)
    @JvmField internal val rightLens: Liquid = Liquid(Liquid.SHELF)

    @JvmField internal val liquid: Boolean

    @JvmField internal val spotlight: Boolean
    @JvmField internal val studio: Boolean
    @JvmField internal val split: Boolean

    @JvmField
    internal val fade: Shader =
        LinearGradient(
            0f,
            82f,
            0f,
            205f,
            intArrayOf(0x00040a16, 0x99040a16.toInt(), 0xfa040a16.toInt()),
            floatArrayOf(0f, .53f, 1f),
            Shader.TileMode.CLAMP,
        )

    @JvmField internal val artRect: RectF = RectF()

    @JvmField internal val artCrop: Rect = Rect()

    @JvmField internal val artClip: Path = Path()

    @JvmField internal var items: ArrayList<Item> = ArrayList()

    @JvmField internal var index: Int = 0
    @JvmField internal var first: Int = 0
    @JvmField internal var version: Int = 0

    @JvmField internal val headers: WidgetIcons

    @JvmField internal val media: NowPlaying

    @JvmField internal var mediaFocus: Boolean = false

    @JvmField internal var loaded: Boolean = false

    private val animatePaging: Boolean

    private val page: android.animation.ValueAnimator =
        android.animation.ValueAnimator.ofFloat(1f, 0f)

    private var offset: Float = 0.0f

    private var direction: Int = 0

    private var lastMove: Long = 0L

    internal constructor(a: Activity, animatePaging: Boolean) : super(a) {
        host = a
        this.animatePaging = animatePaging
        page.setInterpolator(Motion.GLIDE)
        page.addUpdateListener({ anim ->
            run {
                offset = direction * (1f - anim.getAnimatedFraction())
                invalidate()
            }
        })
        val style: WidgetStyle =
            WidgetStyle.read(a.getSharedPreferences(Config.SETTINGS_NAME, 0), SPOTLIGHT)
        split = style === WidgetStyle.SPLIT
        spotlight = split || style === WidgetStyle.SPOTLIGHT
        studio = style === WidgetStyle.STUDIO
        headers = WidgetIcons(IconPack.read(a))
        media = NowPlaying(this)
        liquid = Liquid.active(a)
        setFocusable(true)
        setContentDescription("Nuvio Continue Watching")
    }

    internal class Item {
        @JvmField internal var title: String
        @JvmField internal var uri: String
        @JvmField internal var art: String
        @JvmField internal var sub: String
        @JvmField internal var duration: Long
        @JvmField internal var position: Long
        @JvmField internal var weight: Long = 0L

        internal constructor(c: Cursor) {
            title = value(c, "title")
            uri = value(c, "intent_uri")
            art = value(c, "poster_art_uri")
            duration = number(c, "duration_millis")
            position = number(c, "last_playback_position_millis")
            weight = number(c, "weight")
            val season: String = value(c, "season_display_number")
            val ep: String = value(c, "episode_display_number")
            sub = if (ep.isEmpty()) "Movie" else "S" + season + " · E" + ep
        }
    }

    @JvmField internal var source: String = ""

    @JvmField internal var sourceLabel: String = "Nuvio"

    final internal class Feed {
        @JvmField internal val pkg: String
        @JvmField internal val name: String

        @JvmField internal var recognized: Boolean = false

        @JvmField internal var recent: Long = 0L

        @JvmField internal val previews: ArrayList<Item> = ArrayList()
        @JvmField internal val next: ArrayList<Item> = ArrayList()

        internal constructor(pkg: String, name: String) {
            this.pkg = pkg
            this.name = name
            recognized = (pkg + " " + name).toLowerCase(Locale.ROOT).contains("nuvio")
        }

        internal fun rows(): ArrayList<Item> {
            return if (previews.isEmpty()) next else previews
        }
    }

    internal fun refresh() {
        media.start()
        val token: Int = ++version
        pool.execute({
            run {
                val pinned: String? =
                    host.getSharedPreferences(Config.SETTINGS_NAME, 0).getString(SOURCE, "")
                val feed: Feed? = choose(feeds(host), pinned)
                val result: ArrayList<Item> = if (feed == null) ArrayList() else feed.rows()
                post({
                    run {
                        if (token != version) return@run
                        val pkg: String = if (feed == null) "" else feed.pkg
                        if (!source.equals(pkg)) index = 0.also { first = it }
                        source = pkg
                        sourceLabel = if (feed == null) "" else feed.name
                        items = result
                        loaded = true
                        index = Math.max(0, Math.min(index, items.size - 1))
                        first = Math.max(0, Math.min(first, index))
                        display()
                    }
                })
            }
        })
    }

    internal fun emptyLabel(): String {
        return if (source.isEmpty()) "Choose Continue Watching source" else "Open " + sourceLabel
    }

    internal fun display() {
        if (index < first) first = index
        if (index >= first + 3) first = index - 2
        first = Math.min(first, Math.max(0, items.size - 3))
        if (!mediaFocus)
            setContentDescription(
                if (items.isEmpty()) emptyLabel()
                else "Continue Watching, " + items.get(index).title
            )
        invalidate()
        run {
            for (offset in (0) until (Math.min(3, items.size))) {
                val i: Int = if (spotlight) (index + offset) % items.size else first + offset
                val url: String = items.get(i).art
                if (url.isEmpty() || images.get(url) != null || !pending.add(url)) continue
                pool.execute({
                    run {
                        var con: HttpURLConnection? = null
                        try {
                            val u: URL = URL(url.replace("/t/p/original/", "/t/p/w500/"))
                            if (
                                !"https".equals(u.getProtocol()) ||
                                    !"image.tmdb.org".equals(u.getHost())
                            )
                                return@run
                            con = u.openConnection() as HttpURLConnection
                            con.setConnectTimeout(5000)
                            con.setReadTimeout(6000)
                            val opts: BitmapFactory.Options = BitmapFactory.Options()
                            opts.inPreferredConfig = Bitmap.Config.RGB_565
                            con.getInputStream().use { `in`: InputStream ->
                                val b: Bitmap? = BitmapFactory.decodeStream(`in`, null, opts)
                                if (b != null) images.put(url, b)
                            }
                        } catch (ignored: Exception) {} finally {
                            if (con != null) con.disconnect()
                            post({
                                run {
                                    pending.remove(url)
                                    invalidate()
                                }
                            })
                        }
                    }
                })
            }
        }
    }

    internal fun handle(k: Int): Boolean {
        if (mediaFocus) return media.key(k)
        if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            val count: Int = items.size
            if (count < 2) return true
            val step: Int = if (k == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1
            if (spotlight && animatePaging) {
                val now: Long = SystemClock.uptimeMillis()
                page.cancel()
                direction = step
                page.setDuration(if (now - lastMove < 155) 95 else 195)
                lastMove = now
                page.start()
            }
            index = (index + step + count) % count
            display()
            return true
        }
        if (k != 23 && k != 66 && k != KeyEvent.KEYCODE_BUTTON_A) return false
        if (source.isEmpty()) {
            host.startActivity(Intent(host, LauncherSettingsActivity::class.java))
            return true
        }
        try {
            val i: Intent = Intent.parseUri(items.get(index).uri, Intent.URI_INTENT_SCHEME)
            if (i.getComponent() != null && !source.equals(i.getComponent()!!.getPackageName()))
                throw IllegalArgumentException()
            i.setSelector(null)
            i.setPackage(source)
            host.startActivity(i)
        } catch (e: Exception) {
            var i: Intent? = host.getPackageManager().getLeanbackLaunchIntentForPackage(source)
            if (i == null) i = host.getPackageManager().getLaunchIntentForPackage(source)
            if (i != null)
                try {
                    host.startActivity(i)
                } catch (ignored: ActivityNotFoundException) {
                    refresh()
                }
        }
        return true
    }

    internal fun box(c: Canvas, x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {
        p.setColor(color)
        c.drawRoundRect(x, y, x + w, y + h, r, r, p)
    }

    internal fun panel(c: Canvas, x: Float, w: Float) {
        (if (x < 2) leftLens else rightLens).panel(
            c,
            this,
            x,
            2f,
            w,
            218f,
            getWidth() / 848f,
            liquid,
        )
    }

    internal fun label(
        c: Canvas,
        s: String,
        x: Float,
        y: Float,
        size: Float,
        width: Float,
        strong: Boolean,
    ) {
        p.setTextSize(size)
        p.setTypeface(if (strong) bold else body)
        p.setColor(if (strong) Color.WHITE else 0xfff0f3fa.toInt())
        c.drawText(TextUtils.ellipsize(s, p, width, TextUtils.TruncateAt.END).toString(), x, y, p)
    }

    internal fun focusPanel(left: Boolean) {
        mediaFocus = left
        if (left) {
            media.button = 1
            media.describe()
            invalidate()
        } else display()
        requestFocus()
    }

    internal fun artwork(
        c: Canvas,
        item: Item,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        hero: Boolean,
    ) {
        artRect.set(x, y, x + width, y + height)
        artClip.rewind()
        artClip.addRoundRect(artRect, radius, radius, Path.Direction.CW)
        c.save()
        c.clipPath(artClip)
        c.drawColor(0x70051122)
        val art: Bitmap? = images.get(item.art)
        if (art != null) {
            val scale: Float = Math.max(width / art.getWidth(), height / art.getHeight())
            val dx: Int = ((art.getWidth() - width / scale) * .5f).toInt()
            val dy: Int = ((art.getHeight() - height / scale) * .5f).toInt()
            artCrop.set(dx, dy, art.getWidth() - dx, art.getHeight() - dy)
            p.setColor(Color.WHITE)
            c.drawBitmap(art, artCrop, artRect, p)
        }
        if (hero) {
            p.setColor(Color.WHITE)
            p.setShader(fade)
            c.drawRect(artRect, p)
            p.setShader(null)
        }
        c.restore()
    }

    internal fun progressBar(c: Canvas, item: Item, x: Int, y: Int, width: Int) {
        if (item.duration <= 0) return
        box(c, (x).toFloat(), (y).toFloat(), (width).toFloat(), 4f, 2f, 0x50ffffff)
        box(
            c,
            (x).toFloat(),
            (y).toFloat(),
            (width * Math.max(0f, Math.min(1f, item.position / item.duration.toFloat()))).toFloat(),
            4f,
            2f,
            0xfff4f9ff.toInt(),
        )
    }

    internal fun drawStudio(c: Canvas) {
        val n: Int = items.size
        val count: Int = Math.min(3, n)
        val width: Int = (553 / count) - 12
        label(c, (index + 1).toString() + " / " + n, 769f, 32f, 13f, 65f, false)
        run {
            var k: Int = 0
            while (k < count) {
                val item: Item = items.get(first + k)
                val x: Int = 286 + k * (width + 12)
                artwork(c, item, (x).toFloat(), 50f, (width).toFloat(), 154f, 15f, true)
                if (hasFocus() && !mediaFocus && first + k == index)
                    selector.render(
                        c,
                        (x - 3).toFloat(),
                        47f,
                        (x + width + 3).toFloat(),
                        207f,
                        18f,
                        1f,
                    )
                if (item.duration > item.position) {
                    val left: String =
                        ((item.duration - item.position + 59999) / 60000).toString() + "m left"
                    box(c, (x + 10).toFloat(), 60f, 67f, 22f, 11f, 0xb0081424.toInt())
                    label(c, left, (x + 19).toFloat(), 75f, 11f, 53f, true)
                }
                p.setTypeface(bold)
                p.setTextSize(15f)
                var title: String = item.title
                val fit: Int = p.breakText(title, true, (width - 24).toFloat(), null)
                if (fit < title.length) {
                    val split: Int = title.lastIndexOf(' ', fit)
                    if (split > 0) {
                        label(
                            c,
                            title.substring(0, split),
                            (x + 12).toFloat(),
                            136f,
                            15f,
                            (width - 24).toFloat(),
                            true,
                        )
                        title = title.substring(split + 1)
                    }
                }
                label(c, title, (x + 12).toFloat(), 154f, 15f, (width - 24).toFloat(), true)
                label(c, item.sub, (x + 12).toFloat(), 175f, 13f, (width - 24).toFloat(), false)
                progressBar(c, item, x + 12, 187, width - 24)
                k++
            }
        }
    }

    // Keep contrast over bright artwork without a second image or per-frame blur.
    private val cinema: Shader =
        LinearGradient(
            0f,
            4f,
            0f,
            218f,
            intArrayOf(
                0xd009101d.toInt(),
                0x3409101d,
                0x0809101d,
                0xe809101d.toInt(),
                0xf509101d.toInt(),
            ),
            floatArrayOf(0f, .26f, .39f, .79f, 1f),
            Shader.TileMode.CLAMP,
        )

    private val queueShade: Shader =
        LinearGradient(
            0f,
            0f,
            0f,
            94f,
            intArrayOf(0x0807101e, 0x9907101e.toInt(), 0xf807101e.toInt()),
            floatArrayOf(0f, .36f, 1f),
            Shader.TileMode.CLAMP,
        )

    private fun poster(
        c: Canvas,
        item: Item,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        radius: Int,
        shade: Shader,
    ) {
        c.save()
        c.translate(0f, (y).toFloat())
        if (offset != 0.toFloat()) {
            artRect.set((x).toFloat(), 0f, (x + width).toFloat(), (height).toFloat())
            artClip.rewind()
            artClip.addRoundRect(artRect, (radius).toFloat(), (radius).toFloat(), Path.Direction.CW)
            c.clipPath(artClip)
            val bleed: Float = width * .045f * Math.abs(offset)
            artwork(
                c,
                item,
                x - bleed + width * .04f * offset,
                -bleed * .55f,
                width + 2 * bleed,
                height + bleed * 1.1f,
                0f,
                false,
            )
        } else
            artwork(
                c,
                item,
                (x).toFloat(),
                0f,
                (width).toFloat(),
                (height).toFloat(),
                (radius).toFloat(),
                false,
            )
        p.setColor(Color.WHITE)
        p.setShader(shade)
        c.drawRoundRect(
            (x).toFloat(),
            0f,
            (x + width).toFloat(),
            (height).toFloat(),
            (radius).toFloat(),
            (radius).toFloat(),
            p,
        )
        p.setShader(null)
        c.restore()
    }

    private val sideFade: Shader =
        LinearGradient(
            271f,
            0f,
            844f,
            0f,
            intArrayOf(
                0xff090e19.toInt(),
                0xff090e19.toInt(),
                0xb0090e19.toInt(),
                0x10090e19,
                0x20090e19,
            ),
            floatArrayOf(0f, .30f, .50f, .76f, 1f),
            Shader.TileMode.CLAMP,
        )

    private val footFade: Shader =
        LinearGradient(0f, 115f, 0f, 217f, 0x00080c16, 0xd0080c16.toInt(), Shader.TileMode.CLAMP)

    private val playMark: Path = Path()

    internal fun drawSpotlight(c: Canvas) {
        if (split) {
            drawSplit(c)
            return
        }
        val hero: Item = items.get(index)
        val n: Int = items.size
        // Keep the landscape image at its natural aspect and fade its left seam into the caption.
        poster(c, hero, 438, 5, 406, 212, 21, footFade)
        p.setShader(sideFade)
        c.drawRoundRect(271f, 5f, 844f, 217f, 21f, 21f, p)
        p.setShader(null)
        if (hasFocus() && !mediaFocus) selector.render(c, 269f, 3f, 846f, 219f, 23f, 1f)
        c.save()
        c.translate(10 * offset, 0f)
        p.setTypeface(bold)
        p.setTextSize(26f)
        var title: String = hero.title
        val fit: Int = p.breakText(title, true, 296f, null)
        if (fit < title.length) {
            val space: Int = title.lastIndexOf(' ', fit)
            if (space > 0) {
                label(c, title.substring(0, space), 290f, 79f, 26f, 296f, true)
                title = title.substring(space + 1)
            }
        }
        label(c, title, 290f, 108f, 26f, 296f, true)
        var detail: String = hero.sub
        if (hero.duration > hero.position)
            detail += "  ·  " + ((hero.duration - hero.position + 59999) / 60000) + " min left"
        label(c, detail, 291f, 131f, 14f, 290f, false)
        c.restore()
        box(c, 291f, 153f, 34f, 34f, 17f, 0xfaffffff.toInt())
        playMark.rewind()
        playMark.moveTo(304f, 163f)
        playMark.lineTo(315f, 170f)
        playMark.lineTo(304f, 177f)
        playMark.close()
        p.setColor(0xff101521.toInt())
        c.drawPath(playMark, p)
        label(c, if (hero.position > 0) "Resume" else "Play", 335f, 175f, 16f, 112f, true)
        progressBar(c, hero, 292, 198, 274)
        if (n == 1) return
        box(c, 766f, 16f, 65f, 24f, 12f, 0x99080c16.toInt())
        val count: String = (index + 1).toString() + " / " + n
        p.setTypeface(bold)
        p.setTextSize(13f)
        label(c, count, 798 - p.measureText(count) / 2, 33f, 13f, 62f, true)
        run {
            var k: Int = 1
            while (k < Math.min(n, 3)) {
                val x: Int = 832 - (Math.min(n, 3) - k) * 102
                val next: Item = items.get((index + k) % n)
                box(c, (x - 1).toFloat(), 147f, 97f, 56f, 10f, 0x90ffffff.toInt())
                artwork(c, next, (x).toFloat(), 148f, 95f, 54f, 9f, false)
                progressBar(c, next, x + 6, 193, 83)
                k++
            }
        }
    }

    internal fun drawSplit(c: Canvas) {
        val n: Int = items.size
        val width: Int = if (n == 1) 573 else 355
        val hero: Item = items.get(index)
        // Keep the frame still. Move the artwork under it and let the caption follow.
        poster(c, hero, 271, 5, width, 212, 21, cinema)
        if (hasFocus() && !mediaFocus) selector.render(c, 269f, 3f, 273f + width, 219f, 23f, 1f)
        c.save()
        c.translate(12 * offset, 0f)
        label(c, hero.title, 289f, 159f, 23f, (width - 36).toFloat(), true)
        var detail: String = hero.sub
        if (hero.duration > hero.position)
            detail += "  ·  " + ((hero.duration - hero.position + 59999) / 60000) + " min left"
        label(c, detail, 290f, 181f, 14f, (width - 38).toFloat(), false)
        c.restore()
        progressBar(c, hero, 290, 193, width - 38)
        if (n == 1) return
        val position: String = (index + 1).toString() + " / " + n
        box(c, 545f, 15f, 66f, 25f, 12.5f, 0x99081322.toInt())
        p.setTextSize(13f)
        p.setTypeface(bold)
        label(c, position, 578 - p.measureText(position) / 2, 32f, 13f, 64f, true)
        if (n == 2) {
            val next: Item = items.get((index + 1) % n)
            label(c, "Up next", 646f, 34f, 18f, 176f, true)
            artwork(c, next, 636f, 47f, 200f, 105f, 14f, false)
            label(c, next.title, 643f, 175f, 16f, 186f, true)
            label(c, next.sub, 643f, 195f, 13f, 186f, false)
            progressBar(c, next, 646, 139, 180)
            return
        }
        run {
            var k: Int = 1
            while (k < Math.min(n, 3)) {
                val item: Item = items.get((index + k) % n)
                val y: Int = 12 + (k - 1) * 102
                poster(c, item, 636, y, 200, 94, 15, queueShade)
                label(c, item.title, 648f, (y + 55).toFloat(), 15f, 176f, true)
                label(c, item.sub, 648f, (y + 73).toFloat(), 13f, 176f, false)
                progressBar(c, item, 648, y + 81, 176)
                k++
            }
        }
    }

    public override fun onVisibilityAggregated(visible: Boolean) {
        super.onVisibilityAggregated(visible)
        if (!visible && page != null) {
            page.cancel()
            offset = 0.toFloat()
        }
        if (!visible && media != null) media.spin.pause()
        if (visible && studio) invalidate()
    }

    protected override fun onDraw(c: Canvas) {
        c.scale(getWidth() / 848f, getHeight() / 222f)
        panel(c, 1f, 245f)
        panel(c, 268f, 579f)
        media.draw(c)
        if (spotlight && !items.isEmpty()) drawSpotlight(c)
        headers.draw(c, false)
        label(c, "Continue Watching", 316f, 34f, 19f, 358f, true)
        if (items.isEmpty()) {
            label(c, if (loaded) emptyLabel() else "Loading Nuvio…", 291f, 116f, 17f, 460f, true)
        }
        if (studio && !items.isEmpty()) {
            drawStudio(c)
            return
        }
        if (spotlight && !items.isEmpty()) return
        if (hasFocus() && !mediaFocus && !items.isEmpty())
            label(c, (index + 1).toString() + " / " + items.size, 771f, 33f, 13f, 65f, false)
        run {
            var i: Int = first
            while (i < Math.min(items.size, first + 3)) {
                val a: Item = items.get(i)
                val x: Int = 286 + 185 * (i - first)
                val dst: RectF = RectF((x).toFloat(), 51f, (x + 172).toFloat(), 148f)
                box(c, (x).toFloat(), 51f, 172f, 97f, 11f, 0x70051122)
                val b: Bitmap? = images.get(a.art)
                if (b != null) {
                    val scale: Float = Math.max(172f / b.getWidth(), 97f / b.getHeight())
                    val w: Int = (86 / scale).toInt()
                    val h: Int = (48.5f / scale).toInt()
                    val cx: Int = b.getWidth() / 2
                    val cy: Int = b.getHeight() / 2
                    val clip: Path = Path()
                    clip.addRoundRect(dst, 11f, 11f, Path.Direction.CW)
                    c.save()
                    c.clipPath(clip)
                    p.setColor(Color.WHITE)
                    c.drawBitmap(b, Rect(cx - w, cy - h, cx + w, cy + h), dst, p)
                    c.restore()
                }
                if (hasFocus() && !mediaFocus && i == index)
                    selector.render(c, (x - 3).toFloat(), 48f, (x + 175).toFloat(), 151f, 14f, 1f)
                box(c, (x + 8).toFloat(), 137f, 156f, 4f, 2f, 0xaa122033.toInt())
                if (a.duration > 0)
                    box(
                        c,
                        (x + 8).toFloat(),
                        137f,
                        156 * Math.min(1f, a.position / a.duration.toFloat()),
                        4f,
                        2f,
                        0xff8df2dd.toInt(),
                    )
                label(c, a.title, (x + 1).toFloat(), 174f, 15f, 171f, true)
                label(c, a.sub, (x + 1).toFloat(), 196f, 13f, 83f, false)
                if (a.duration > a.position) {
                    val left: String =
                        ((a.duration - a.position + 59999) / 60000).toString() + "m left"
                    label(c, left, (x + 91).toFloat(), 196f, 12f, 83f, false)
                }
                i++
            }
        }
    }

    companion object {
        @JvmField internal val APP: String = "com.nuvio.tv"

        @JvmField internal val pool: ExecutorService = Executors.newFixedThreadPool(3)

        @JvmField
        internal val images: android.util.LruCache<String, Bitmap> = android.util.LruCache(12)

        @JvmField internal val SPOTLIGHT: String = "continue_spotlight"

        @JvmStatic
        internal fun value(c: Cursor, key: String): String {
            val i: Int = c.getColumnIndex(key)
            return if (i < 0 || c.isNull(i)) "" else c.getString(i)
        }

        @JvmStatic
        internal fun number(c: Cursor, k: String): Long {
            try {
                return java.lang.Long.parseLong(value(c, k))
            } catch (e: Exception) {
                return 0
            }
        }

        @JvmField internal val SOURCE: String = "continue_source"

        @JvmStatic
        internal fun read(ctx: Context, table: String): Cursor? {
            return ctx.getContentResolver()
                .query(Uri.parse("content://android.media.tv/" + table), null, null, null, null)
        }

        @JvmStatic
        internal fun feeds(ctx: Context): MutableList<Feed> {
            val apps: MutableMap<String, Feed> = HashMap()
            val pm: android.content.pm.PackageManager = ctx.getPackageManager()
            for (category: String in
                arrayOf<String>(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
                for (info: android.content.pm.ResolveInfo in
                    pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                    val pkg: String = info.activityInfo.packageName
                    if (!apps.containsKey(pkg))
                        apps.put(pkg, Feed(pkg, info.loadLabel(pm).toString()))
                }
            }
            val channels: MutableMap<Long, Feed> = HashMap()
            try {
                read(ctx, "channel").use { c: Cursor? ->
                    while (c != null && c.moveToNext()) {
                        val f: Feed? = apps.get(value(c, "package_name"))
                        if (f == null) continue
                        val id: String = value(c, "internal_provider_id").toLowerCase(Locale.ROOT)
                        val title: String = value(c, "display_name").toLowerCase(Locale.ROOT)
                        if (id.contains("nuvio") || title.contains("nuvio")) f.recognized = true
                        val key: String = (id + " " + title).replace(Regex("[^a-z0-9]"), "")
                        if (
                            key.contains("continuewatching") ||
                                title.contains("continua a guardare")
                        )
                            channels.put(number(c, "_id"), f)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("NuvioRow", "Channels unavailable", e)
            }
            if (!channels.isEmpty())
                try {
                    read(ctx, "preview_program").use { c: Cursor? ->
                        while (c != null && c.moveToNext()) {
                            val f: Feed? = channels.get(number(c, "channel_id"))
                            if (
                                f != null &&
                                    f.pkg.equals(value(c, "package_name")) &&
                                    !value(c, "title").isEmpty()
                            )
                                f.previews.add(Item(c))
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.w("NuvioRow", "Previews unavailable", e)
                }
            try {
                read(ctx, "watch_next_program").use { c: Cursor? ->
                    while (c != null && c.moveToNext()) {
                        val f: Feed? = apps.get(value(c, "package_name"))
                        if (f == null || value(c, "title").isEmpty()) continue
                        f.next.add(Item(c))
                        f.recent = Math.max(f.recent, number(c, "last_engagement_time_utc_millis"))
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("NuvioRow", "Watch Next unavailable", e)
            }
            val list: MutableList<Feed> = ArrayList()
            for (f: Feed in apps.values) if (f.recognized || !f.rows().isEmpty()) {
                f.previews.sortWith({ a, b -> java.lang.Long.compare(b.weight, a.weight) })
                list.add(f)
            }
            list.sortWith(
                Comparator.comparing({ f: Feed -> !f.recognized })
                    .thenComparing({ f -> f.rows().isEmpty() })
                    .thenComparing({ a, b -> java.lang.Long.compare(b.recent, a.recent) })
                    .thenComparing({ f -> !APP.equals(f.pkg) })
                    .thenComparing({ f -> f.pkg })
            )
            return list
        }

        @JvmStatic
        internal fun choose(feeds: MutableList<Feed>, pinned: String?): Feed? {
            for (f: Feed in feeds) if (f.pkg.equals(pinned)) return f
            if (!pinned.isNullOrEmpty()) return null
            for (f: Feed in feeds) if (f.recognized) return f
            return null
        }
    }
}
