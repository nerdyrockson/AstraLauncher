package com.gathin.tvhome

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable

/**
 * The cinematic shelf's backdrop: an app's artwork reduced to 48×27 pixels, saturated and smoothed,
 * then stretched over the screen by its ImageView. Bilinear filtering of an image that small is a
 * blur that costs one tiny texture; a real blur would mean RenderScript or a shader pass per frame,
 * which a 1 GB TV cannot spare.
 */
final internal class HeroArt {

    private constructor() {}

    companion object {
        @JvmField internal val W: Int = 48
        @JvmField internal val H: Int = 27

        private val SATURATION: Float = 1.7f

        /** The softened artwork, about 5 KB; null when there is nothing to draw. */
        @JvmStatic
        internal fun from(live: Drawable?): Bitmap? {
            if (live == null) return null
            // Draw a private copy: changing the bounds of the drawable a tile shows would blank the
            // tile.
            val d: Drawable =
                if (live.getConstantState() != null)
                    live.getConstantState()!!.newDrawable().mutate()
                else live
            val saved: Rect = Rect(d.getBounds())
            val big: Bitmap = Bitmap.createBitmap(W * 4, H * 4, Bitmap.Config.ARGB_8888)
            val c: Canvas = Canvas(big)
            c.drawColor(Color.BLACK)
            d.setBounds(0, 0, big.getWidth(), big.getHeight())
            d.draw(c)
            d.setBounds(saved)
            // Halve twice: each filtered halving averages 2×2 pixels, where one 4× step would skip
            // most of them.
            val half: Bitmap = Bitmap.createScaledBitmap(big, W * 2, H * 2, true)
            big.recycle()
            val small: Bitmap = Bitmap.createScaledBitmap(half, W, H, true)
            half.recycle()

            var px: IntArray = IntArray(W * H)
            small.getPixels(px, 0, W, 0, 0, W, H)
            saturate(px)
            // Three box passes approximate a gaussian, so the stretched image shows no seams
            // between pixels.
            run {
                var pass: Int = 0
                while (pass < 3) {
                    px = boxBlur(px, W, H, 2, true)
                    px = boxBlur(px, W, H, 2, false)
                    pass++
                }
            }
            val out: Bitmap =
                if (small.isMutable()) small else small.copy(Bitmap.Config.ARGB_8888, true)
            if (out !== small) small.recycle()
            out.setPixels(px, 0, W, 0, 0, W, H)
            return out
        }

        @JvmStatic
        private fun saturate(px: IntArray) {
            run {
                var i: Int = 0
                while (i < px.size) {
                    val p: Int = px[i]
                    val r: Int = Color.red(p)
                    val g: Int = Color.green(p)
                    val b: Int = Color.blue(p)
                    val lum: Float = 0.2126f * r + 0.7152f * g + 0.0722f * b
                    px[i] =
                        Color.rgb(
                            clamp(lum + (r - lum) * SATURATION),
                            clamp(lum + (g - lum) * SATURATION),
                            clamp(lum + (b - lum) * SATURATION),
                        )
                    i++
                }
            }
        }

        @JvmStatic
        private fun clamp(v: Float): Int {
            return if (v < 0) 0 else if (v > 255) 255 else Math.round(v)
        }

        /** One box blur pass along rows (horizontal) or columns, edges clamped. */
        @JvmStatic
        private fun boxBlur(
            src: IntArray,
            w: Int,
            h: Int,
            radius: Int,
            horizontal: Boolean,
        ): IntArray {
            val dst: IntArray = IntArray(src.size)
            val lines: Int = if (horizontal) h else w
            val length: Int = if (horizontal) w else h
            val span: Int = 2 * radius + 1
            run {
                var line: Int = 0
                while (line < lines) {
                    run {
                        var i: Int = 0
                        while (i < length) {
                            var r: Int = 0
                            var g: Int = 0
                            var b: Int = 0
                            run {
                                var k: Int = -radius
                                while (k <= radius) {
                                    val j: Int = Math.max(0, Math.min(length - 1, i + k))
                                    val p: Int =
                                        if (horizontal) src[line * w + j] else src[j * w + line]
                                    r += Color.red(p)
                                    g += Color.green(p)
                                    b += Color.blue(p)
                                    k++
                                }
                            }
                            dst[if (horizontal) line * w + i else i * w + line] =
                                Color.rgb(r / span, g / span, b / span)
                            i++
                        }
                    }
                    line++
                }
            }
            return dst
        }
    }
}
