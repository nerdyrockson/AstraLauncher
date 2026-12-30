package com.gathin.tvhome

import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.*
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import com.gathin.tvhome.TileOptics.smooth

internal class AstraSplash
private constructor(host: Activity, private val wallpaper: WallpaperPlayer) : View(host) {
    private val paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = resources.getFont(R.font.outfit_medium)
            textSize = 32f
        }
    private val icon =
        BitmapFactory.decodeResource(
            resources,
            R.mipmap.astra_icon,
            BitmapFactory.Options().apply { inScaled = false },
        )
    private val tile = RectF(-66f, -66f, 66f, 66f)
    private val mask = Path().apply { addRoundRect(tile, 32f, 32f, Path.Direction.CW) }
    private val card = Liquid(Liquid.PANEL)
    private val frame = Liquid(Liquid.TILE)
    private val light =
        LinearGradient(
            -48f,
            0f,
            48f,
            0f,
            intArrayOf(0x00ffffff, 0x68ffffff, 0x00ffffff),
            null,
            Shader.TileMode.CLAMP,
        )
    private var start = -1L
    private var fading = false
    private val begin = Runnable {
        if (isAttachedToWindow && hasWindowFocus() && start < 0) {
            start = SystemClock.uptimeMillis()
            invalidate()
        }
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onWindowFocusChanged(focused: Boolean) {
        super.onWindowFocusChanged(focused)
        if (focused && start < 0) invalidate()
    }

    fun dismiss() {
        removeCallbacks(begin)
        (parent as? ViewGroup)?.removeView(this)
    }

    override fun onDraw(canvas: Canvas) {
        val t = if (start < 0) 0f else (SystemClock.uptimeMillis() - start) / 1000f
        wallpaper.drawSplashBackground(canvas)
        canvas.drawColor(0x26041023)
        canvas.translate(width / 2f, height / 2f)
        val scale = minOf(width / 960f, height / 540f)
        canvas.scale(scale, scale)
        paint.shader = null
        paint.color = Color.WHITE
        val reveal = 1 - smooth(t / .55f)
        canvas.save()
        val zoom = 1 - .08f * reveal
        canvas.scale(zoom, zoom)
        card.render(canvas, -164f, -141f, 164f, 141f, 42f, 1f)
        canvas.save()
        canvas.translate(0f, -32 + 20 * reveal)
        canvas.scale(1 - .24f * reveal, 1 - .24f * reveal)
        frame.render(canvas, -73f, -73f, 73f, 73f, 38f, 1f)
        canvas.save()
        canvas.clipPath(mask)
        canvas.drawBitmap(icon, null, tile, paint)
        canvas.translate(-145 + 290 * smooth((t - .12f) / .8f), 0f)
        canvas.rotate(22f)
        paint.shader = light
        canvas.drawRect(-49f, -110f, 49f, 110f, paint)
        canvas.restore()
        canvas.restore()
        val label = smooth((t - .24f) / .36f)
        paint.shader = null
        paint.alpha = (255 * label).toInt()
        canvas.drawText("Astra Launcher", 0f, 95 - 12 * label, paint)
        canvas.restore()
        when {
            start < 0 -> postOnAnimation(begin)
            t < .94f -> postInvalidateOnAnimation()
            !fading -> {
                fading = true
                animate().alpha(0f).setDuration(240).withEndAction { dismiss() }.start()
            }
        }
    }

    companion object {
        const val KEY = "splash_enabled"
        private var shown = false

        @JvmStatic
        fun show(host: Activity, wallpaper: WallpaperPlayer): AstraSplash? {
            if (shown || !ValueAnimator.areAnimatorsEnabled()) return null
            shown = true
            if (!host.getSharedPreferences(Config.SETTINGS_NAME, 0).getBoolean(KEY, true))
                return null
            val splash = AstraSplash(host, wallpaper)
            host.findViewById<ViewGroup>(android.R.id.content).addView(splash, -1, -1)
            return splash
        }
    }
}
