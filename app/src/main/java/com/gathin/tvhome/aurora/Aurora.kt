// Adapted from cookedzera/aura-tv 88f414b. Copyright (c) 2026 iravi. MIT, see
// assets/Aura-MIT-LICENSE.txt.
package com.gathin.tvhome.aurora

import android.content.res.Resources
import android.graphics.*
import android.graphics.drawable.*
import java.util.*

public final class Aurora {

    companion object {
        @JvmStatic
        public fun render(
            res: Resources,
            pkg: String,
            label: String,
            banner: Drawable?,
            icon: Drawable?,
            color: Int,
            glass: Boolean,
            labeled: Boolean,
        ): Drawable {
            val tile: Bitmap = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
            val app: AppRepo.App = AppRepo.App(pkg, label, banner, icon, color)
            // Same small-span choice as Aura TV Tiles.forStyle. The launcher supplies the glass
            // surface.
            val painter: Tiles.Painter =
                if (glass) AppLogo(app, HomeGrid.SMALL, false, true)
                else AuroraTiles.forApp(app, HomeGrid.SMALL, labeled)
            val canvas: Canvas = Canvas(tile)
            painter.paint(canvas, 320, 180)
            if (labeled) {
                val ink: android.text.TextPaint =
                    android.text.TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
                ink.setTypeface(res.getFont(com.gathin.tvhome.R.font.outfit_regular))
                ink.setColor(0xfffafaff.toInt())
                ink.setTextAlign(Paint.Align.CENTER)
                ink.setTextSize(25f)
                val width: Float = ink.measureText(label)
                if (width > 274) ink.setTextSize(Math.max(19f, 25 * 274 / width))
                val caption: String =
                    android.text.TextUtils.ellipsize(
                            label,
                            ink,
                            274f,
                            android.text.TextUtils.TruncateAt.END,
                        )
                        .toString()
                canvas.drawText(caption, 160f, 151f, ink)
            }
            return BitmapDrawable(res, tile)
        }
    }
}

final internal class AppRepo {
    final internal class App {
        @JvmField internal val pkg: String
        @JvmField internal val label: String

        @JvmField internal val art: Drawable?
        @JvmField internal val badge: Drawable?

        @JvmField internal val color: Int
        @JvmField internal val iconAt: Int = -1

        internal constructor(p: String, l: String, b: Drawable?, i: Drawable?, c: Int) {
            pkg = p
            label = l
            art = b
            badge = i
            color = c
        }

        internal fun hasBanner(): Boolean {
            return art != null
        }

        internal fun banner(): Drawable? {
            return art
        }

        internal fun icon(): Drawable? {
            return badge
        }

        internal fun originalIcon(): Drawable? {
            return badge
        }
    }
}

final internal class HomeGrid {

    companion object {
        @JvmField internal val SMALL: Int = 1
        @JvmField internal val WIDE: Int = 2
        @JvmField internal val LARGE: Int = 3
    }
}

final internal class Ui {

    companion object {
        @JvmField internal val highContrast: Boolean = false

        @JvmField internal val bold: Typeface = Typeface.DEFAULT_BOLD

        @JvmStatic
        internal fun dpf(n: Float): Float {
            return n * Resources.getSystem().getDisplayMetrics().density
        }

        @JvmStatic
        internal fun clamp(x: Float, low: Float, high: Float): Float {
            return Math.max(low, Math.min(x, high))
        }

        @JvmStatic
        internal fun mix(a: Int, b: Int, t: Float): Int {
            return Color.argb(
                Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t),
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t),
            )
        }
    }
}

final internal class Tiles {
    internal fun interface Painter {
        fun paint(c: Canvas, w: Int, h: Int)
    }

    private final class Api33 {

        companion object {
            @JvmStatic
            fun monochrome(app: AppRepo.App, side: Int, mayReload: Boolean): Bitmap? {
                val size: Int = Math.round(side * 0.86f)
                if (size < 16) return null
                val icon: Drawable? = app.icon()
                var layer: Drawable? = monochromeLayer(icon)
                if (layer == null && mayReload && icon is BitmapDrawable && app.iconAt >= 0) {
                    layer = monochromeLayer(app.originalIcon())
                }
                if (layer == null) return null

                val state: Drawable.ConstantState? = layer.getConstantState()
                val copy: Drawable = if (state != null) state.newDrawable().mutate() else layer
                val mark: Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas: Canvas = Canvas(mark)
                synchronized(copy) {
                    val bounds: Rect = copy.copyBounds()
                    try {
                        copy.setBounds(0, 0, size, size)
                        copy.draw(canvas)
                        // some apps draw theirs tiny in a wide margin: bring it up to the size of
                        // the rest
                        val ink: Rect? = ink(mark)
                        if (ink != null) {
                            val grow: Float =
                                Math.min(2.6f, size * 0.66f / Math.max(ink.width(), ink.height()))
                            if (grow > 1.08f) {
                                mark.eraseColor(0)
                                // magnified, not given larger bounds: layers with fixed insets
                                // don't grow with theirs
                                canvas.save()
                                canvas.translate(
                                    size / 2f - ink.exactCenterX() * grow,
                                    size / 2f - ink.exactCenterY() * grow,
                                )
                                canvas.scale(grow, grow)
                                copy.draw(canvas)
                                canvas.restore()
                            }
                        }
                    } finally {
                        copy.setBounds(bounds)
                    }
                }
                canvas.drawColor(0xFF000000.toInt() or MARK, PorterDuff.Mode.SRC_IN)
                return mark
            }

            /** Where the mark has been drawn, or null if nowhere. */
            @JvmStatic
            fun ink(mark: Bitmap): Rect? {
                val w: Int = mark.getWidth()
                val h: Int = mark.getHeight()
                val px: IntArray = IntArray(w * h)
                mark.getPixels(px, 0, w, 0, 0, w, h)
                var l: Int = w
                var t: Int = h
                var r: Int = -1
                var b: Int = -1
                run {
                    for (i in (0) until (px.size)) {
                        if (px[i] ushr 24 < 24) continue
                        val x: Int = i % w
                        val y: Int = i / w
                        l = Math.min(l, x)
                        r = Math.max(r, x)
                        t = Math.min(t, y)
                        b = y
                    }
                }
                return if (r < 0) null else Rect(l, t, r + 1, b + 1)
            }

            @JvmStatic
            fun monochromeLayer(icon: Drawable?): Drawable? {
                if (android.os.Build.VERSION.SDK_INT < 33) return null
                var icon = icon
                // The package manager can wrap an icon or put a badge over its first layer.
                run {
                    var depth: Int = 0
                    while (icon != null && depth < 8) {
                        if (icon is AdaptiveIconDrawable)
                            return icon.monochrome
                        if (icon is DrawableWrapper) icon = (icon as DrawableWrapper).getDrawable()
                        else if (
                            icon is LayerDrawable && (icon as LayerDrawable).getNumberOfLayers() > 0
                        ) {
                            icon = (icon as LayerDrawable).getDrawable(0)
                        } else {
                            val current: Drawable = icon.getCurrent()
                            if (current === icon) break
                            icon = current
                        }
                        depth++
                    }
                }
                return null
            }
        }
    }

    companion object {
        private val MARK: Int = 0xFCFBF8

        @JvmStatic
        internal fun mark(c: Canvas, a: AppRepo.App, w: Int, h: Int, adaptive: Boolean): Boolean {
            val lw: Int = w
            val lh: Int = h
            val k: Float = 1.toFloat()
            val logo: Bitmap? = lifted(a, w, h, adaptive, false)
            if (logo != null) {
                c.save()
                c.scale(k, k)
                if (logo.getWidth() == lw && logo.getHeight() == lh) {
                    // a banner's mark: a little breathing room, so no mark touches the pane's
                    // rounded edge
                    c.scale(0.8f, 0.8f, lw / 2f, lh / 2f)
                    c.drawBitmap(logo, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
                } else {
                    c.drawBitmap(
                        logo,
                        (lw - logo.getWidth()) / 2f,
                        (lh - logo.getHeight()) / 2f,
                        Paint(Paint.FILTER_BITMAP_FLAG),
                    )
                }
                c.restore()
                return true
            }
            val ic: Drawable? = a.icon()
            if (ic != null) {
                // nothing clean to lift (a photograph, a pale badge with dark detail): the icon as
                // it is
                val icon: Drawable =
                    if (ic.getConstantState() != null)
                        ic.getConstantState()!!.newDrawable().mutate()
                    else ic
                val s: Int = Math.round(h * 0.60f)
                val ib: Bitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
                icon.setBounds(0, 0, s, s)
                icon.draw(Canvas(ib))
                val x: Float = (w - s) / 2f
                val y: Float = (h - s) / 2f
                val sh: BitmapShader =
                    BitmapShader(ib, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                val m: Matrix = Matrix()
                m.setTranslate(x, y)
                sh.setLocalMatrix(m)
                val p: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                p.setShader(sh)
                c.drawRoundRect(x, y, x + s, y + s, s * 0.24f, s * 0.24f, p)
                p.setShader(null)
                ib.recycle()
                return true
            }
            return false
        }

        @JvmStatic
        private fun lifted(
            a: AppRepo.App,
            w: Int,
            h: Int,
            adaptive: Boolean,
            mayReload: Boolean,
        ): Bitmap? {
            if (adaptive) {
                try {
                    val mark: Bitmap? = Api33.monochrome(a, Math.min(w, h), mayReload)
                    if (mark != null) return withShadow(mark)
                } catch (e: RuntimeException) {
                    // A broken package drawable can still have a usable banner.
                }
            }
            // A square slot accompanies a typeset name. Prefer its icon rather than cropping a TV
            // banner.
            if (w == h) {
                val icon: Drawable? = a.icon()
                if (icon != null) {
                    val glyph: Bitmap? = liftIcon(icon, h)
                    return if (glyph != null) withShadow(glyph) else null
                }
            }
            val banner: Drawable? = a.banner()
            var lifted: Bitmap? =
                if (banner != null) lift(banner, w, if (w == h) Math.round(w * 9 / 16f) else h)
                else null
            if (lifted == null) {
                val icon: Drawable? = a.icon()
                if (icon != null) lifted = liftIcon(icon, h)
            }
            return if (lifted != null) withShadow(lifted) else null
        }

        /**
         * The mark over a faint, soft shadow of itself, baked in once: it keeps the white legible
         * where the glass is pale (a bright sky, or a pane lit by focus) and costs nothing to draw.
         */
        @JvmStatic
        private fun withShadow(mark: Bitmap): Bitmap {
            val blur: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
            blur.setMaskFilter(BlurMaskFilter(Ui.dpf(2.5f), BlurMaskFilter.Blur.NORMAL))
            val off: IntArray = IntArray(2)
            val shadow: Bitmap = mark.extractAlpha(blur, off)
            val out: Bitmap =
                Bitmap.createBitmap(mark.getWidth(), mark.getHeight(), Bitmap.Config.ARGB_8888)
            val c: Canvas = Canvas(out)
            val p: Paint = Paint(Paint.FILTER_BITMAP_FLAG)
            p.setColor(0x30000000)
            c.drawBitmap(shadow, off[0].toFloat(), off[1].toFloat() + Ui.dpf(1f), p)
            c.drawBitmap(mark, 0f, 0f, null)
            shadow.recycle()
            mark.recycle()
            return out
        }

        /**
         * A banner's mark: its ground keyed out (see {@link #key}). Null when the banner is a
         * photograph (a busy edge) or nothing on it makes a clean mark.
         */
        @JvmStatic
        private fun lift(d: Drawable, w: Int, h: Int): Bitmap? {
            if (w < 16 || h < 16) return null
            val b: Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            banner(Canvas(b), d, w, h, false)
            val px: IntArray = IntArray(w * h)
            b.getPixels(px, 0, w, 0, 0, w, h)
            // a flat or graded ground changes slowly from one border pixel to the next; a
            // photograph doesn't
            var step: Long = 0
            var steps: Int = 0
            run {
                var x: Int = 1
                while (x < w) {
                    step +=
                        colorStep(px[x], px[x - 1]) +
                            colorStep(px[(h - 1) * w + x], px[(h - 1) * w + x - 1])
                    steps += 2
                    x++
                }
            }
            run {
                var y: Int = 1
                while (y < h) {
                    step +=
                        colorStep(px[y * w], px[(y - 1) * w]) +
                            colorStep(px[y * w + w - 1], px[(y - 1) * w + w - 1])
                    steps += 2
                    y++
                }
            }
            if (step / steps.toDouble() > 14.0) {
                b.recycle()
                return null
            }
            val out: IntArray? = key(px, w, 1, 1, w - 2, h - 2)
            if (out == null) {
                b.recycle()
                return null
            }
            b.setPixels(out, 0, w, 0, 0, w, h)
            return b
        }

        /**
         * An icon's mark, for an app whose banner gave none: a glyph standing on transparency
         * (Kodi) as its silhouette; a badge's symbol keyed off its ground, flat or graded
         * (JioHotstar's star); a dark badge with light lettering as a white badge with the
         * lettering cut out of it (Sony LIV). Null for the rest, which keep their colours. Square;
         * the caller centres it.
         */
        @JvmStatic
        private fun liftIcon(d: Drawable, h: Int): Bitmap? {
            val s: Int = Math.round(h * 0.86f)
            if (s < 16) return null
            val copy: Drawable =
                if (d.getConstantState() != null) d.getConstantState()!!.newDrawable().mutate()
                else d
            val b: Bitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            copy.setBounds(0, 0, s, s)
            copy.draw(Canvas(b))
            var px: IntArray = IntArray(s * s)
            b.getPixels(px, 0, s, 0, 0, s, s)
            // the opaque shape's bounds, and how much of them it fills: a badge (square, squircle
            // or disc,
            // padded or not) fills most of them; a glyph standing on transparency, much less
            var l: Int = s
            var t: Int = s
            var rt: Int = -1
            var bm: Int = -1
            var opaque: Int = 0
            run {
                for (y in (0) until (s)) {
                    run {
                        for (x in (0) until (s)) {
                            if ((px[y * s + x] ushr 24) <= 128) continue
                            opaque++
                            l = Math.min(l, x)
                            rt = Math.max(rt, x)
                            t = Math.min(t, y)
                            bm = Math.max(bm, y)
                        }
                    }
                }
            }
            if (opaque == 0) {
                b.recycle()
                return null
            }
            val fill: Float = opaque / ((rt - l + 1) * (bm - t + 1)).toFloat()
            var size: Float
            if (fill < 0.7f) {
                // a glyph: its silhouette, with any near-black detail cut out of it
                run {
                    var i: Int = 0
                    while (i < px.size) {
                        val p: Int = px[i]
                        val a: Float =
                            (p ushr 24) / 255f *
                                smooth(
                                    (Math.max(r(p), Math.max(g(p), bl(p))) / 255f - 0.08f) / 0.27f
                                )
                        px[i] = if (a <= 0f) 0 else (Math.round(a * 248) shl 24) or MARK
                        i++
                    }
                }
                size = 0.6f
            } else {
                // a badge: its ground sampled on a frame well inside the shape, clear of rounded
                // corners
                val ix: Int = Math.max(2, Math.round((rt - l) * 0.16f))
                val iy: Int = Math.max(2, Math.round((bm - t) * 0.16f))
                val x0: Int = l + ix
                val y0: Int = t + iy
                val x1: Int = rt - ix
                val y1: Int = bm - iy
                if (x1 - x0 < 8 || y1 - y0 < 8) {
                    b.recycle()
                    return null
                }
                val keyed: IntArray? = key(px, s, x0, y0, x1, y1)
                if (keyed != null) {
                    px = keyed
                    size = 0.86f
                } else {
                    var ground: Float = 0f
                    run {
                        var x: Int = x0
                        while (x <= x1) {
                            ground += luma(px[y0 * s + x]) + luma(px[y1 * s + x])
                            x++
                        }
                    }
                    if (ground / (2 * (x1 - x0 + 1)) >= 0.22f) {
                        b.recycle()
                        return null
                    }
                    // a dark badge with light lettering: the badge in white, the lettering cut out
                    // of it,
                    // its corners rounded (some badges are drawn square and leave that to the
                    // launcher)
                    val rr: Float = Math.min(rt - l, bm - t) * 0.22f
                    run {
                        var i: Int = 0
                        while (i < px.size) {
                            val p: Int = px[i]
                            val x: Int = i % s
                            val y: Int = i / s
                            val dx: Float = Math.max(0f, Math.max(l + rr - x, x - (rt - rr)))
                            val dy: Float = Math.max(0f, Math.max(t + rr - y, y - (bm - rr)))
                            val corner: Float =
                                Ui.clamp(
                                    rr - Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat() + 0.5f,
                                    0f,
                                    1f,
                                )
                            val a: Float =
                                corner * (p ushr 24) / 255f *
                                    (1f - smooth((luma(p) - 0.32f) / 0.4f))
                            px[i] = if (a <= 0f) 0 else (Math.round(a * 248) shl 24) or MARK
                            i++
                        }
                    }
                    size = 0.62f
                }
            }
            b.setPixels(px, 0, s, 0, 0, s, s)
            val out: Int = Math.round(h * size)
            if (out == s) return b
            val scaled: Bitmap = Bitmap.createScaledBitmap(b, out, out, true)
            if (scaled !== b) b.recycle()
            return scaled
        }

        /**
         * Keys the ground out of the frame (x0, y0)-(x1, y1) of {@code px}, {@code w} wide: one
         * flat colour or a smooth gradient, carried in from the frame's edges (a Coons patch). What
         * differs from it becomes the ivory mark, its opacity following how much it differs, so
         * lettering keeps its soft edges; outside the frame, nothing. Null when what's left is no
         * logo: too little or too much of it, running off the edge, or a soft wash (a swoosh keyed
         * off a gradient) instead of a clean shape.
         */
        @JvmStatic
        private fun key(px: IntArray, w: Int, x0: Int, y0: Int, x1: Int, y1: Int): IntArray? {
            val c00: Int = px[y0 * w + x0]
            val c10: Int = px[y0 * w + x1]
            val c01: Int = px[y1 * w + x0]
            val c11: Int = px[y1 * w + x1]
            val out: IntArray = IntArray(px.size)
            var kept: Int = 0
            var soft: Int = 0
            var edge: Int = 0
            run {
                for (y in (y0)..(y1)) {
                    val v: Float = (y - y0) / Math.max(1, y1 - y0).toFloat()
                    val left: Int = px[y * w + x0]
                    val right: Int = px[y * w + x1]
                    run {
                        for (x in (x0)..(x1)) {
                            val u: Float = (x - x0) / Math.max(1, x1 - x0).toFloat()
                            val k00: Float = (1 - u) * (1 - v)
                            val k10: Float = u * (1 - v)
                            val k01: Float = (1 - u) * v
                            val k11: Float = u * v
                            val top: Int = px[y0 * w + x]
                            val bot: Int = px[y1 * w + x]
                            val p: Int = px[y * w + x]
                            val dr: Int =
                                r(p) -
                                    clampByte(
                                        (1 - u) * r(left) +
                                            u * r(right) +
                                            (1 - v) * r(top) +
                                            v * r(bot) -
                                            (k00 * r(c00) +
                                                k10 * r(c10) +
                                                k01 * r(c01) +
                                                k11 * r(c11))
                                    )
                            val dg: Int =
                                g(p) -
                                    clampByte(
                                        (1 - u) * g(left) +
                                            u * g(right) +
                                            (1 - v) * g(top) +
                                            v * g(bot) -
                                            (k00 * g(c00) +
                                                k10 * g(c10) +
                                                k01 * g(c01) +
                                                k11 * g(c11))
                                    )
                            val db: Int =
                                bl(p) -
                                    clampByte(
                                        (1 - u) * bl(left) +
                                            u * bl(right) +
                                            (1 - v) * bl(top) +
                                            v * bl(bot) -
                                            (k00 * bl(c00) +
                                                k10 * bl(c10) +
                                                k01 * bl(c01) +
                                                k11 * bl(c11))
                                    )
                            val a: Float =
                                smooth(
                                    (Math.sqrt((dr * dr + dg * dg + db * db).toDouble()) - 36)
                                        .toFloat() / 58f
                                ) * (p ushr 24) / 255f
                            if (a <= 0f) continue
                            if (a > 0.5f) {
                                kept++
                                if (x < x0 + 3 || x > x1 - 3 || y < y0 + 3 || y > y1 - 3) edge++
                            }
                            if (a > 0.3f && a < 0.7f) soft++
                            out[y * w + x] = (Math.round(a * 248) shl 24) or MARK
                        }
                    }
                }
            }
            val cover: Float = kept / ((x1 - x0 + 1) * (y1 - y0 + 1)).toFloat()
            if (
                cover < 0.008f ||
                    cover > 0.55f ||
                    edge > (x1 - x0 + y1 - y0) * 0.45f ||
                    soft > kept * 0.14f
            )
                return null
            // a busy picture keys into specks, lone pixels with hardly a neighbour: no logo, so no
            // mark
            var specks: Int = 0
            run {
                for (y in (y0 + 1) until (y1)) {
                    run {
                        for (x in (x0 + 1) until (x1)) {
                            if ((out[y * w + x] ushr 24) <= 124) continue
                            val near: Int =
                                (if ((out[y * w + x - 1] ushr 24) > 124) 1 else 0) +
                                    (if ((out[y * w + x + 1] ushr 24) > 124) 1 else 0) +
                                    (if ((out[(y - 1) * w + x] ushr 24) > 124) 1 else 0) +
                                    (if ((out[(y + 1) * w + x] ushr 24) > 124) 1 else 0)
                            if (near <= 1) specks++
                        }
                    }
                }
            }
            return if (specks > kept * 0.06f) null else out
        }

        @JvmStatic
        private fun smooth(x: Float): Float {
            if (x <= 0f) return 0f
            if (x >= 1f) return 1f
            return x * x * (3 - 2 * x)
        }

        @JvmStatic
        private fun luma(c: Int): Float {
            return (0.2126f * r(c) + 0.7152f * g(c) + 0.0722f * bl(c)) / 255f
        }

        @JvmStatic
        private fun r(c: Int): Int {
            return (c shr 16) and 255
        }

        @JvmStatic
        private fun g(c: Int): Int {
            return (c shr 8) and 255
        }

        @JvmStatic
        private fun bl(c: Int): Int {
            return c and 255
        }

        @JvmStatic
        private fun clampByte(v: Float): Int {
            return Math.max(0, Math.min(255, Math.round(v)))
        }

        @JvmStatic
        private fun colorStep(a: Int, b: Int): Int {
            return (Math.abs(r(a) - r(b)) + Math.abs(g(a) - g(b)) + Math.abs(bl(a) - bl(b))) / 3
        }

        @JvmStatic
        private fun banner(c: Canvas, d: Drawable, w: Int, h: Int, preserve: Boolean) {
            c.drawColor(0xFF1E1C1A.toInt())
            val copy: Drawable =
                if (d.getConstantState() != null) d.getConstantState()!!.newDrawable().mutate()
                else d
            val iw: Int = copy.getIntrinsicWidth()
            val ih: Int = copy.getIntrinsicHeight()
            if (iw > 0 && ih > 0) {
                // Preserve the entire native TV banner on non-standard grid spans. Extend just
                // its edge colours into the side gutters rather than zooming through the lettering.
                val sx: Float = w / iw.toFloat()
                val sy: Float = h / ih.toFloat()
                val fit: Boolean = preserve && Math.max(sx, sy) > Math.min(sx, sy) * 1.13f
                if (fit && copy is BitmapDrawable) {
                    val b: Bitmap? = (copy as BitmapDrawable).getBitmap()
                    if (b != null && !b.isRecycled()) {
                        val scale: Float =
                            Math.min(w / b.getWidth().toFloat(), h / b.getHeight().toFloat())
                        val shader: BitmapShader =
                            BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                        val m: Matrix = Matrix()
                        m.setScale(scale, scale)
                        m.postTranslate(
                            (w - b.getWidth() * scale) / 2f,
                            (h - b.getHeight() * scale) / 2f,
                        )
                        shader.setLocalMatrix(m)
                        val paint: Paint = Paint(Paint.FILTER_BITMAP_FLAG)
                        paint.setShader(shader)
                        c.drawRect(0f, 0f, (w).toFloat(), (h).toFloat(), paint)
                        return
                    }
                }
                val s: Float = if (fit) Math.min(sx, sy) else Math.max(sx, sy)
                val dw: Int = Math.round(iw * s)
                val dh: Int = Math.round(ih * s)
                copy.setBounds((w - dw) / 2, (h - dh) / 2, (w - dw) / 2 + dw, (h - dh) / 2 + dh)
            } else {
                copy.setBounds(0, 0, w, h)
            }
            copy.draw(c)
        }
    }
}
