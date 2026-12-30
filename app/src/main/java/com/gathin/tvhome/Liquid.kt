package com.gathin.tvhome

import android.content.Context
import android.content.res.Resources
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View

/** Lens surfaces drawn at the target size. Shader geometry is reused across frames. */
public open class Liquid : Drawable {

    private var preparedAccent: Int = 0
    private var frostAccent: Int = 0

    public final class Panel : Liquid {
        public constructor() : super(PANEL) {}
    }

    public final class Pill : Liquid {
        public constructor() : super(PILL) {}
    }

    public final class Row : Liquid {
        public constructor() : super(ROW) {}
    }

    public final class Choice : Liquid {
        public constructor() : super(CHOICE) {}
    }

    public final class Tile : Liquid {
        public constructor() : super(TILE) {}
    }

    @JvmField internal val kind: Int

    @JvmField internal var opacity: Int = 255

    @JvmField internal var focus: Boolean = false
    @JvmField internal var selected: Boolean = false
    @JvmField internal var pressed: Boolean = false

    @JvmField internal var unit: Float = Resources.getSystem().getDisplayMetrics().density
    @JvmField internal var round: Float = 0.0f

    @JvmField internal val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    @JvmField internal val rect: RectF = RectF()

    @JvmField internal var body: Shader? = null
    internal lateinit var edge: Shader
    internal lateinit var shine: Shader
    internal lateinit var inner: Shader

    internal constructor(type: Int) {
        kind = type
    }

    public open override fun getConstantState(): ConstantState {
        val type: Int = kind
        return object : ConstantState() {
            public override fun newDrawable(): Drawable {
                return Liquid(type)
            }

            public override fun getChangingConfigurations(): Int {
                return 0
            }
        }
    }

    public open override fun isStateful(): Boolean {
        return kind == PILL || kind == ROW || kind == CHOICE
    }

    protected open override fun onStateChange(states: IntArray): Boolean {
        val f: Boolean = has(states, android.R.attr.state_focused)
        val s: Boolean =
            has(states, android.R.attr.state_selected) ||
                has(states, android.R.attr.state_activated)
        val p: Boolean = has(states, android.R.attr.state_pressed)
        if (f == focus && s == selected && p == pressed) return false
        focus = f
        selected = s
        pressed = p
        body = null
        invalidateSelf()
        return true
    }

    protected open override fun onBoundsChange(b: Rect) {
        body = null
    }

    public open override fun setAlpha(a: Int) {
        opacity = a
        invalidateSelf()
    }

    public open override fun getAlpha(): Int {
        return opacity
    }

    public open override fun getOpacity(): Int {
        return PixelFormat.TRANSLUCENT
    }

    public open override fun setColorFilter(f: ColorFilter?) {
        paint.setColorFilter(f)
    }

    public open override fun draw(c: Canvas) {
        val b: Rect = getBounds()
        val r: Float =
            if (kind == PILL) b.height() / 2f
            else
                (if (kind == PANEL) 23
                else if (kind == TILE) 16 else if (kind == CHOICE) 18 else 15) * unit
        render(
            c,
            (b.left).toFloat(),
            (b.top).toFloat(),
            (b.right).toFloat(),
            (b.bottom).toFloat(),
            r,
            unit,
        )
    }

    private var refraction: WaveLens? = null

    private var frostFill: Shader? = null
    private lateinit var frostEdge: Shader

    private var frostW: Float = 0f
    private var frostH: Float = 0.0f

    // Dashboard and dock both pass logical coordinates. The wallpaper sampler uses physical units.
    internal open fun panel(
        c: Canvas,
        owner: View,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        units: Float,
        liquid: Boolean,
    ) {
        if (liquid) {
            refract(c, owner, x, y, width, height, 24f, units)
            render(c, x, y, x + width, y + height, 24f, 1f)
            return
        }
        if (frostFill == null || frostAccent != accent || width != frostW || height != frostH) {
            frostAccent = accent
            frostW = width
            frostH = height
            frostFill =
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    height,
                    palette(0x78dfebff, 0x39ccdcff, 0x18253558, 0x14243876, 0x374f76df, 0x64799afa),
                    floatArrayOf(0f, .045f, .24f, .57f, .89f, 1f),
                    Shader.TileMode.CLAMP,
                )
            frostEdge =
                LinearGradient(
                    0f,
                    0f,
                    width,
                    height,
                    palette(0xeaf0faff.toInt(), 0x7897adcd, 0xb7d2deff.toInt(), 0x8dbad1ff.toInt()),
                    null,
                    Shader.TileMode.CLAMP,
                )
        }
        c.save()
        c.translate(x, y)
        paint.setStyle(Paint.Style.FILL)
        paint.setShader(null)
        paint.setColor(tone(0xb4233552.toInt()))
        c.drawRoundRect(0f, 0f, width, height, 20f, 20f, paint)
        paint.setColor(Color.WHITE)
        paint.setShader(frostFill)
        c.drawRoundRect(0f, 0f, width, height, 20f, 20f, paint)
        paint.setStyle(Paint.Style.STROKE)
        paint.setStrokeWidth(1.3f)
        paint.setShader(frostEdge)
        c.drawRoundRect(0f, 0f, width, height, 20f, 20f, paint)
        paint.setShader(null)
        paint.setColor(0x27ecf4ff)
        paint.setStrokeWidth(1.4f)
        c.drawRoundRect(2f, 2f, width - 2, height - 2, 18f, 18f, paint)
        c.restore()
    }

    internal open fun refract(
        c: Canvas,
        owner: View,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        units: Float,
    ) {
        if (android.os.Build.VERSION.SDK_INT < 33) return
        if (refraction == null) refraction = WaveLens()
        refraction!!.draw(c, owner, x, y, width, height, radius, units)
    }

    @JvmField internal var w: Int = 0
    @JvmField internal var h: Int = 0

    private fun prepare(width: Int, height: Int) {
        w = width
        h = height
        lensEdge = null
        diffusion = null
        var colors: IntArray
        if ((focus || pressed) && (kind == PILL || kind == ROW))
            colors =
                palette(
                    0xeefaffff.toInt(),
                    0xccf2faff.toInt(),
                    0xbae1efff.toInt(),
                    0xe1ffffff.toInt(),
                )
        else if (kind == CHOICE && (focus || selected))
            colors =
                if (focus) palette(0x89bce5ff.toInt(), 0x684d91c4, 0x60265598, 0x829edfff.toInt())
                else palette(0x9660f4e3.toInt(), 0x6844afbd, 0x77227399, 0x8840d8c6.toInt())
        else if (kind == PANEL)
            colors =
                palette(
                    0xe34f719d.toInt(),
                    0xe2163257.toInt(),
                    0xea0a1937.toInt(),
                    0xe5315595.toInt(),
                )
        else if (kind == ROW) colors = palette(0x16ffffff, 0x03ffffff, 0x07132557, 0x12b9daff)
        else if (kind == FOCUS) colors = palette(0x58ffffff, 0x06ffffff, 0x00ffffff, 0x21c8eeff)
        else if (kind == SHELF)
            colors = palette(0x667799c8, 0x551b3266, 0x88051438.toInt(), 0x78305297)
        else if (kind == DOCK)
            colors = palette(0x8dd8f6ff.toInt(), 0x387fa8fc, 0x4c153f9a, 0x6399d9ff)
        else colors = palette(0x7284a9db, 0x491e457c, 0x6c101e47, 0x735886bd)
        if (frosted && !focus && !pressed && !selected && kind != ROW) {
            colors =
                if (kind == PANEL)
                    palette(
                        0xf3546791.toInt(),
                        0xf12a3958.toInt(),
                        0xf11a2845.toInt(),
                        0xf2425876.toInt(),
                    )
                else
                    palette(
                        0xcf8499b4.toInt(),
                        0xc4354868.toInt(),
                        0xc6253454.toInt(),
                        0xc9556989.toInt(),
                    )
        }
        body =
            LinearGradient(
                0f,
                0f,
                0f,
                (h).toFloat(),
                colors,
                floatArrayOf(0f, .17f, .68f, 1f),
                Shader.TileMode.CLAMP,
            )
        edge =
            LinearGradient(
                0f,
                0f,
                (w).toFloat(),
                (h).toFloat(),
                palette(
                    0xfcffffff.toInt(),
                    0x66ccedff,
                    0x2fbad9ff,
                    0xb995ccff.toInt(),
                    0x55ffffff,
                    0xfeffffff.toInt(),
                ),
                floatArrayOf(0f, .18f, .39f, .66f, .81f, 1f),
                Shader.TileMode.CLAMP,
            )
        shine =
            RadialGradient(
                .21f * w,
                -.19f * h,
                .94f,
                palette(0x59ffffff, 0x00ffffff),
                null,
                Shader.TileMode.CLAMP,
            )
        val m: Matrix = Matrix()
        m.setScale(w * .7f, h * .63f, w * .21f, -.19f * h)
        shine.setLocalMatrix(m)
        inner =
            LinearGradient(
                0f,
                0f,
                0f,
                (h).toFloat(),
                palette(0x99ffffff.toInt(), 0x0affffff, 0x18022472, 0x9588eaff.toInt()),
                floatArrayOf(0f, .16f, .77f, 1f),
                Shader.TileMode.CLAMP,
            )
    }

    private fun coat(
        c: Canvas,
        inset: Float,
        line: Float,
        shader: Shader,
        alpha: Int,
        radius: Float,
    ) {
        rect.set(inset, inset, w - inset, h - inset)
        paint.setStyle(if (line == 0.toFloat()) Paint.Style.FILL else Paint.Style.STROKE)
        paint.setStrokeWidth(line)
        paint.setShader(shader)
        paint.setColor(Color.WHITE)
        paint.setAlpha(alpha * opacity / 255)
        val r: Float = Math.max(0f, radius - inset)
        c.drawRoundRect(rect, r, r, paint)
    }

    private val mirror: ClearGlass = ClearGlass()

    private var diffusion: Shader? = null
    private lateinit var glint: Shader
    private lateinit var falloff: Shader

    private fun softSurface(c: Canvas, radius: Float, dp: Float) {
        val hot: Boolean = kind == FOCUS || focus || pressed
        val pale: Boolean = hot && (kind == PILL || kind == ROW)
        val quiet: Boolean = kind == ROW && !hot
        if (diffusion == null) {
            val span: Float = Math.min(.24f, Math.max(.055f, radius * 1.3f / (w + h)))
            val g: Float = Math.max(.018f, span * .38f)
            glint =
                LinearGradient(
                    0f,
                    0f,
                    (w + h) * .5f,
                    (w + h) * .5f,
                    palette(
                        0xffffffff.toInt(),
                        0xfffffbef.toInt(),
                        0x68fff7ef,
                        0x26ffffff,
                        0x62fff7ef,
                        0xffffffff.toInt(),
                        0xffffffff.toInt(),
                    ),
                    floatArrayOf(0f, g, span, .49f, 1 - span, 1 - g, 1f),
                    Shader.TileMode.CLAMP,
                )
            falloff =
                LinearGradient(
                    0f,
                    0f,
                    (w + h) * .5f,
                    (w + h) * .5f,
                    palette(
                        0xfffff8e9.toInt(),
                        0x18fff9eb,
                        0x00ffffff,
                        0x0dffffff,
                        0xffffffff.toInt(),
                    ),
                    floatArrayOf(0f, span, .48f, 1 - span, 1f),
                    Shader.TileMode.CLAMP,
                )
            val tint: IntArray =
                if (kind == PANEL)
                    palette(0xe139485d.toInt(), 0xe7212b42.toInt(), 0xe62b364b.toInt())
                else if (kind == SHELF) palette(0x435f6472, 0x54283249, 0x8c141e39.toInt())
                else if (kind == DOCK) palette(0x58f7f3ed, 0x35dceaff, 0x60b2c8e6)
                else if (kind == FOCUS) palette(0x24ffffff, 0x01ffffff, 0x0cffffff)
                else palette(0x42fffaf0, 0x20ecf1ff, 0x35f4f4fa)
            diffusion = LinearGradient(0f, 0f, 0f, (h).toFloat(), tint, null, Shader.TileMode.CLAMP)
        }
        if (quiet) return
        coat(c, 0f, 0f, diffusion!!, 255, radius)
        if (hot || selected) {
            paint.setShader(null)
            paint.setStyle(Paint.Style.FILL)
            paint.setColor(
                if (pale) 0xc8fffcf8.toInt()
                else if (kind == FOCUS) 0x05ffffff else if (hot) 0x33fffdf6 else tone(0x3077f3ef)
            )
            c.drawRoundRect(0f, 0f, (w).toFloat(), (h).toFloat(), radius, radius, paint)
        }
        run {
            var i: Int = 5
            while (i > 0) {
                val thickness: Float = i * 1.55f * dp
                coat(c, thickness / 2, thickness, falloff, 23 + (5 - i) * 13, radius)
                i--
            }
        }
        coat(c, 0f, 0f, falloff, 72, radius)
        coat(c, .6f * dp, 1.15f * dp, glint, 255, radius)
        if (hot || selected) {
            paint.setShader(null)
            paint.setStyle(Paint.Style.STROKE)
            paint.setStrokeWidth((if (hot) 1.3f else 1.35f) * dp)
            paint.setColor(if (hot) 0xebffffff.toInt() else tone(0xbba6ffef.toInt()))
            c.drawRoundRect(dp, dp, w - dp, h - dp, radius, radius, paint)
            if (kind == FOCUS) coat(c, -1.7f * dp, 3.8f * dp, glint, 150, radius + dp)
        }
    }

    // Focus is independent of the material underneath it.
    private var lensEdge: Shader? = null
    private lateinit var lensTint: Shader
    private lateinit var lensInner: Shader

    private fun drawSelector(c: Canvas, r: Float, dp: Float) {
        val artwork: Boolean = kind == FOCUS
        val light: Boolean = kind == ROW || kind == PILL
        if (lensEdge == null) {
            lensEdge =
                LinearGradient(
                    0f,
                    0f,
                    (w + h) * .5f,
                    (w + h) * .5f,
                    palette(
                        0xffffffff.toInt(),
                        0xfffaffff.toInt(),
                        0xa0def5ff.toInt(),
                        0x68b6dfff,
                        0xc0e2faff.toInt(),
                        0xffffffff.toInt(),
                        0xffffffff.toInt(),
                    ),
                    floatArrayOf(0f, .09f, .24f, .5f, .78f, .93f, 1f),
                    Shader.TileMode.CLAMP,
                )
            lensInner =
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    (h).toFloat(),
                    palette(
                        0xdfffffff.toInt(),
                        0x228ddcff,
                        0x1805204a,
                        0x54a2edff,
                        0xcaffffff.toInt(),
                    ),
                    floatArrayOf(0f, .18f, .55f, .89f, 1f),
                    Shader.TileMode.CLAMP,
                )
            val tint: IntArray =
                if (artwork) palette(0x47ffffff, 0x0affffff, 0x01ffffff, 0x05dcfaff, 0x2cebffff)
                else if (light)
                    palette(
                        0xfcffffff.toInt(),
                        0xe3f6fdff.toInt(),
                        0xb7d8edff.toInt(),
                        0xc0bfe4ff.toInt(),
                        0xf7ffffff.toInt(),
                    )
                else
                    palette(
                        0xb298d8ff.toInt(),
                        0x9b528fcc.toInt(),
                        0x883764aa.toInt(),
                        0x965689c9.toInt(),
                        0xc2b0eeff.toInt(),
                    )
            lensTint =
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    (h).toFloat(),
                    tint,
                    floatArrayOf(0f, .13f, .56f, .86f, 1f),
                    Shader.TileMode.CLAMP,
                )
        }
        if (artwork) {
            paint.setShader(null)
            paint.setStyle(Paint.Style.STROKE)
            paint.setStrokeWidth(4 * dp)
            paint.setColor(0x59203b6d)
            c.drawRoundRect(0f, 0f, (w).toFloat(), (h).toFloat(), r, r, paint)
            coat(c, -.4f * dp, 3.8f * dp, lensInner, 110, r)
        }
        coat(c, 0f, 0f, lensTint, 255, r)
        coat(c, 0f, 0f, shine, if (artwork) 65 else 155, r)
        coat(c, 2.1f * dp, 3.5f * dp, lensInner, 145, r)
        coat(c, 1.9f * dp, .65f * dp, lensInner, 200, r)
        coat(c, .8f * dp, 1.55f * dp, lensEdge!!, 255, r)
    }

    internal open fun render(
        c: Canvas,
        l: Float,
        t: Float,
        right: Float,
        bottom: Float,
        radius: Float,
        dp: Float,
    ) {
        val width: Int = Math.round(right - l)
        val height: Int = Math.round(bottom - t)
        if (width <= 0 || height <= 0) return
        if (body == null || width != w || height != h || preparedAccent != accent) {
            preparedAccent = accent
            prepare(width, height)
        }
        c.save()
        c.translate(l, t)
        if (kind == FOCUS || focus || pressed) {
            drawSelector(c, radius, dp)
            c.restore()
            return
        }
        if (frosted && kind != ROW) {
            coat(c, 0f, 0f, body!!, 255, radius)
            coat(c, .8f * dp, 1.35f * dp, edge, if (selected) 255 else 174, radius)
            coat(c, 2.4f * dp, 1.1f * dp, inner, 95, radius)
            c.restore()
            return
        }
        if (clear && kind != ROW && !selected) {
            mirror.draw(
                c,
                w,
                h,
                radius,
                dp,
                if (kind == PANEL) 0x92071123.toInt()
                else if (kind == SHELF) 0x4507162a else 0x1607162a,
                opacity,
            )
            c.restore()
            return
        }
        if (soft) {
            softSurface(c, radius, dp)
            c.restore()
            return
        }
        val quiet: Boolean = kind == ROW && !focus && !pressed
        val hot: Boolean = kind == FOCUS || focus || pressed
        if (hot && kind == FOCUS) {
            coat(c, -2 * dp, 5 * dp, inner, 145, radius)
            coat(c, -1 * dp, 2 * dp, edge, 230, radius)
        }
        coat(c, 0f, 0f, body!!, 255, radius)
        if (!quiet) {
            coat(c, 0f, 0f, shine, if (kind == FOCUS) 80 else 150, radius)
            coat(c, 2.7f * dp, 3.8f * dp, inner, if (kind == FOCUS) 184 else 107, radius)
            coat(c, 1.9f * dp, 1 * dp, inner, 170, radius)
            coat(c, .8f * dp, 1.5f * dp, edge, if (kind == CHOICE && !focus) 141 else 242, radius)
            if (hot || selected) {
                paint.setShader(null)
                paint.setColor(
                    if (selected && !focus) tone(0xff77ffe3.toInt()) else 0xeaffffff.toInt()
                )
                paint.setStrokeWidth((if (hot) 1.3f else 1.4f) * dp)
                c.drawRoundRect(dp, dp, w - dp, h - dp, radius, radius, paint)
            }
        }
        c.restore()
    }

    companion object {
        @JvmField internal val PANEL: Int = 0
        @JvmField internal val PILL: Int = 1
        @JvmField internal val ROW: Int = 2
        @JvmField internal val CHOICE: Int = 3
        @JvmField internal val TILE: Int = 4
        @JvmField internal val FOCUS: Int = 5
        @JvmField internal val SHELF: Int = 6
        @JvmField internal val DOCK: Int = 7

        @JvmField internal val KEY: String = "liquid_style"

        @JvmField internal var soft: Boolean = false
        @JvmField internal var frosted: Boolean = false
        @JvmField internal var clear: Boolean = false

        private var accent: Int = 0xff5494ff.toInt()

        // Keep the original opacity and brightness hierarchy. Colour only the cached
        // gradient stops, never the text, app artwork or wallpaper pixels.
        @JvmStatic
        internal fun tone(color: Int): Int {
            val l: Int =
                (54 * Color.red(color) + 183 * Color.green(color) + 19 * Color.blue(color)) shr 8
            val mean: Int =
                (54 * Color.red(accent) + 183 * Color.green(accent) + 19 * Color.blue(accent)) shr 8
            val weight: Float =
                .84f * Math.min(l / mean.toFloat(), (255 - l) / (255 - mean).toFloat())
            return Color.argb(
                Color.alpha(color),
                Math.round(l + weight * (Color.red(accent) - mean)),
                Math.round(l + weight * (Color.green(accent) - mean)),
                Math.round(l + weight * (Color.blue(accent) - mean)),
            )
        }

        @JvmStatic
        internal fun palette(vararg colors: Int): IntArray {
            run {
                var i: Int = 0
                while (i < colors.size) {
                    colors[i] = tone(colors[i])
                    i++
                }
            }
            return colors
        }

        @JvmStatic
        internal fun style(c: Context): Int {
            val prefs: android.content.SharedPreferences = c.getSharedPreferences("appearance", 0)
            return prefs.getInt("glass_variant", if (prefs.getBoolean(KEY, true)) 0 else 1)
        }

        @JvmStatic
        internal fun active(c: Context): Boolean {
            return style(c) != 1
        }

        @JvmStatic
        internal fun theme(c: Context) {
            clear = style(c) == 3
            soft = style(c) == 2
            frosted = style(c) == 1
            accent = BlueWaves.accent(c)
            c.getTheme().applyStyle(R.style.LiquidSurfaces, true)
        }

        @JvmStatic
        private fun has(a: IntArray, state: Int): Boolean {
            for (x: Int in a) if (x == state) return true
            return false
        }
    }
}
