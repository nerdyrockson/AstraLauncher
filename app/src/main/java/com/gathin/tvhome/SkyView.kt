package com.gathin.tvhome

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

/**
 * A full-screen gradient that follows the clock: night blues, a warm horizon at sunset, a soft glow
 * that travels with the sun. Off by default (config.xml, sky_intensity = 0); a theme turns it on
 * with {@code "sky_intensity": 60}.
 *
 * Like the ambient glow, the backdrop is one small bitmap (480x270) stretched over the screen: a
 * gradient repainted at full resolution every minute is exactly the CPU cost the ambient glow was
 * rewritten to avoid on weak GPUs. It is redrawn once a minute and never animated, so the cost is a
 * single full-screen draw per minute.
 */
public open class SkyView : View {

    /**
     * Full-screen and faded with setAlpha: without this every redraw of Home goes through an
     * offscreen layer.
     */
    public open override fun hasOverlappingRendering(): Boolean {
        return false
    }

    /** Opacity of the whole backdrop, 0 to 255, from sky_intensity. */
    private var intensity: Int = 0

    private var lastMinute: Int = -1

    private var texture: Bitmap? = null

    private var drawable: BitmapDrawable? = null

    public constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {}

    /** {@code percent} of sky_intensity: 0 hides the backdrop, 100 covers the wallpaper. */
    public open fun setIntensity(percent: Int) {
        intensity = Math.max(0, Math.min(100, percent))
        setAlpha(intensity / 100f)
        setVisibility(if (intensity == 0) GONE else VISIBLE)
        if (intensity > 0) render(true)
    }

    /** Picks up a new time of day; cheap and safe to call every minute. */
    public open fun update() {
        if (intensity == 0 || getVisibility() != VISIBLE) return
        render(false)
    }

    protected open override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (intensity > 0) render(true)
    }

    /**
     * Today's sunrise and sunset at the configured place, or null without one (fixed reference
     * day).
     */
    private fun sunTimes(): IntArray? {
        val lat: String = getContext().getString(R.string.latitude)
        val lon: String = getContext().getString(R.string.longitude)
        if (lat.isEmpty() || lon.isEmpty()) return null
        try {
            return Sun.riseAndSet(
                LocalDate.now(),
                java.lang.Double.parseDouble(lat),
                java.lang.Double.parseDouble(lon),
                ZoneId.systemDefault(),
            )
        } catch (e: NumberFormatException) {
            return null
        }
    }

    private fun render(force: Boolean) {
        val now: Calendar = Calendar.getInstance()
        val minute: Int = Sky.minuteOfDay(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
        if (!force && minute == lastMinute) return
        lastMinute = minute

        val sun: IntArray? = sunTimes()
        val sky: Sky.Palette = if (sun == null) Sky.at(minute) else Sky.at(minute, sun[0], sun[1])
        if (texture == null) texture = Bitmap.createBitmap(TEX_W, TEX_H, Bitmap.Config.ARGB_8888)
        val canvas: Canvas = Canvas(texture!!)
        canvas.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR)

        val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.setShader(
            LinearGradient(
                0f,
                0f,
                0f,
                (TEX_H).toFloat(),
                intArrayOf(sky.top, sky.mid, sky.bottom),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        )
        canvas.drawRect(0f, 0f, (TEX_W).toFloat(), (TEX_H).toFloat(), paint)

        if (sky.sun > 0) {
            // A warm core low on the horizon, where the sun (or its afterglow) sits.
            val warm: Int = Sky.lerpColor(sky.bottom, 0xFFFFD9A0.toInt(), 0.65f)
            paint.setShader(
                RadialGradient(
                    sky.sunX * TEX_W,
                    TEX_H * 0.80f,
                    TEX_W * 0.55f,
                    intArrayOf((sky.sun shl 24) or (warm and 0x00FFFFFF), warm and 0x00FFFFFF),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP,
                )
            )
            canvas.drawRect(0f, 0f, (TEX_W).toFloat(), (TEX_H).toFloat(), paint)
        }

        if (drawable == null) {
            drawable = BitmapDrawable(getResources(), texture)
            drawable!!.setGravity(Gravity.FILL)
            setBackground(drawable)
        }
        invalidate()
    }

    companion object {
        private val TEX_W: Int = 480

        private val TEX_H: Int = 270
    }
}
