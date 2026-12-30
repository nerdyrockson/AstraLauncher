package com.gathin.tvhome

import android.content.res.Resources
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable

object AuroraFlux {
    private fun ink(hue: Float, saturation: Float, value: Float) =
        Color.HSVToColor(floatArrayOf((hue + 360) % 360, saturation, value))

    @JvmStatic
    fun render(res: Resources, pkg: String, color: Int, logo: Drawable): Drawable {
        if (logo !is BitmapDrawable) return logo
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        val hue = TileOptics.hue(pkg, hsv[0], hsv[1], hsv[2])
        val second = hue + if (hue > 310 || hue < 35) 38 else 54
        val art = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
        val c = Canvas(art)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG)
        val clamp = Shader.TileMode.CLAMP
        p.shader =
            LinearGradient(
                0f,
                0f,
                320f,
                165f,
                intArrayOf(ink(hue, .85f, .68f), ink(hue, .77f, .27f), ink(second, .79f, .38f)),
                floatArrayOf(0f, .53f, 1f),
                clamp,
            )
        c.drawPaint(p)
        repeat(2) { i ->
            val curve =
                Path().apply {
                    moveTo(-2f, 134f + i * 22)
                    cubicTo(95f, 16f + i * 85, 226f, 228f - i * 101, 322f, 8f + i * 50)
                }
            val fold =
                Path(curve).apply {
                    lineTo(322f, 182f)
                    lineTo(-2f, 182f)
                    close()
                }
            val tone = if (i == 0) hue else second
            p.style = Paint.Style.FILL
            p.shader =
                LinearGradient(
                    45f,
                    76f,
                    108f,
                    197f,
                    intArrayOf(ink(tone, .58f, 1f), ink(tone, .9f, .71f), ink(tone, .86f, .23f)),
                    null,
                    clamp,
                )
            c.drawPath(fold, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.6f
            p.shader =
                LinearGradient(
                    0f,
                    0f,
                    320f,
                    0f,
                    intArrayOf(0xbfffffff.toInt(), 0x24ffffff, 0xaaffffff.toInt()),
                    null,
                    clamp,
                )
            c.drawPath(curve, p)
        }
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(160f, 90f, 151f, 0x99050922.toInt(), 0x00050922, clamp)
        c.drawPaint(p)
        p.shader = null
        p.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        p.setShadowLayer(5f, 0f, 2f, 0x7307112a)
        c.drawBitmap(logo.bitmap, null, Rect(0, 0, 320, 180), p)
        return BitmapDrawable(res, art)
    }
}
