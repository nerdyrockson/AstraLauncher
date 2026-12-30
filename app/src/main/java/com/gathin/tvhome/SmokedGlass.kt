package com.gathin.tvhome

import android.content.res.Resources
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils

object SmokedGlass {
    private fun visibleBounds(art: Bitmap): Rect {
        val bounds = Rect(art.width, art.height, 0, 0)
        val row = IntArray(art.width)
        for (y in 0 until art.height) {
            art.getPixels(row, 0, row.size, 0, y, row.size, 1)
            for (x in row.indices) if (Color.alpha(row[x]) > 80) {
                bounds.left = minOf(bounds.left, x)
                bounds.right = maxOf(bounds.right, x + 1)
                bounds.top = minOf(bounds.top, y)
                bounds.bottom = maxOf(bounds.bottom, y + 1)
            }
        }
        return bounds
    }

    @JvmStatic
    fun render(res: Resources, name: String, mark: Drawable): Drawable {
        if (mark !is BitmapDrawable) return mark
        val tile = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
        val c = Canvas(tile)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val clamp = Shader.TileMode.CLAMP
        p.shader =
            LinearGradient(
                0f,
                0f,
                0f,
                180f,
                intArrayOf(0x4affffff, 0x24ffffff, 0x0dffffff, 0x23ffffff),
                floatArrayOf(0f, .25f, .59f, 1f),
                clamp,
            )
        c.drawRoundRect(0f, 0f, 320f, 180f, 34f, 34f, p)
        p.shader = RadialGradient(7f, 3f, 118f, 0x42ffffff, 0x00ffffff, clamp)
        c.drawRoundRect(0f, 0f, 320f, 180f, 34f, 34f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.8f
        p.shader =
            LinearGradient(
                0f,
                0f,
                320f,
                180f,
                intArrayOf(-1, 0x56ecf3ff, 0x23ffffff, 0x40ffffff, 0xcaffffff.toInt()),
                floatArrayOf(0f, .18f, .54f, .85f, 1f),
                clamp,
            )
        c.drawRoundRect(1f, 1f, 319f, 179f, 33f, 33f, p)
        val art = mark.bitmap
        val bounds = visibleBounds(art)
        if (!bounds.isEmpty) {
            val scale = TileOptics.markScale(bounds.width(), bounds.height())
            val x = scale * bounds.width() / 2
            val y = scale * bounds.height() / 2
            p.shader = null
            p.style = Paint.Style.FILL
            p.colorFilter = PorterDuffColorFilter(0xfffaf9ff.toInt(), PorterDuff.Mode.SRC_IN)
            c.drawBitmap(art, bounds, RectF(160 - x, 65 - y, 160 + x, 65 + y), p)
        }
        val text =
            TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                typeface = res.getFont(R.font.outfit_regular)
                textAlign = Paint.Align.CENTER
                textSize = 25f
                color = 0xfffaf9ff.toInt()
                setShadowLayer(3f, 0f, 1f, 0x90354660.toInt())
                val width = measureText(name)
                if (width > 272) textSize = maxOf(19f, 25f * 272 / width)
            }
        c.drawText(
            TextUtils.ellipsize(name, text, 272f, TextUtils.TruncateAt.END).toString(),
            160f,
            151f,
            text,
        )
        return BitmapDrawable(res, tile)
    }
}
