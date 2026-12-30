package com.gathin.tvhome

import android.content.res.Resources
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable

class ClearGlass {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var width = 0
    private var height = 0
    private lateinit var reflection: Shader
    private lateinit var rim: Shader
    private lateinit var bevel: Shader

    private fun prepare(w: Int, h: Int) {
        width = w
        height = h
        reflection =
            LinearGradient(
                0f,
                0f,
                w * .64f,
                h * .77f,
                intArrayOf(
                    0x68ffffff,
                    0x11faffff,
                    0x03ffffff,
                    0x1af6ffff,
                    0x03ffffff,
                    0x02ffffff,
                    0x20daefff,
                ),
                floatArrayOf(0f, .17f, .27f, .41f, .42f, .77f, 1f),
                clamp,
            )
        rim =
            LinearGradient(
                0f,
                0f,
                w.toFloat(),
                h.toFloat(),
                intArrayOf(-1, 0xa0faffff.toInt(), 0x29ffffff, 0xabd4faff.toInt(), 0x42ffffff, -1),
                floatArrayOf(0f, .14f, .37f, .59f, .77f, 1f),
                clamp,
            )
        bevel =
            LinearGradient(
                0f,
                0f,
                0f,
                h.toFloat(),
                intArrayOf(
                    0xf5ffffff.toInt(),
                    0x126abfff,
                    0x11031c48,
                    0x39bfe9ff,
                    0xf5ffffff.toInt(),
                ),
                floatArrayOf(0f, .22f, .51f, .88f, 1f),
                clamp,
            )
    }

    fun draw(c: Canvas, w: Int, h: Int, r: Float, unit: Float, base: Int, opacity: Int) {
        if (w <= 0 || h <= 0) return
        if (w != width || h != height) prepare(w, h)
        paint.shader = null
        paint.color = base
        paint.alpha = Color.alpha(base) * opacity / 255
        paint.style = Paint.Style.FILL
        c.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), r, r, paint)
        paint.shader = reflection
        paint.alpha = opacity
        c.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), r, r, paint)
        paint.style = Paint.Style.STROKE
        for (i in 4 downTo 1) {
            val inset = i * .72f * unit
            paint.strokeWidth = 2 * inset
            paint.shader = if (i == 1) rim else bevel
            paint.alpha = if (i == 1) opacity else opacity * (6 - i) / 17
            c.drawRoundRect(inset, inset, w - inset, h - inset, r - inset, r - inset, paint)
        }
    }

    companion object {
        @JvmField
        val PEARL = intArrayOf(-1, 0xffdbfaff.toInt(), 0xffabbdd8.toInt(), -1, 0xffe6f4ff.toInt())
        private val clamp = Shader.TileMode.CLAMP

        @JvmStatic
        fun render(res: Resources, mark: Drawable): Drawable {
            if (mark !is BitmapDrawable) return mark
            val tile = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
            val c = Canvas(tile)
            ClearGlass().draw(c, 320, 180, 34f, 2f, 0x13071223, 255)
            val mask = mark.bitmap.extractAlpha()
            val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            ink.color = 0x95112740.toInt()
            c.drawBitmap(mask, null, RectF(0f, 4f, 320f, 184f), ink)
            ink.color = Color.WHITE
            ink.shader = LinearGradient(0f, 30f, 0f, 150f, PEARL, null, clamp)
            c.drawBitmap(mask, null, RectF(0f, 0f, 320f, 180f), ink)
            return BitmapDrawable(res, tile)
        }
    }
}
