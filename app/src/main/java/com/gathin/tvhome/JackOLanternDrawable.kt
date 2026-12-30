package com.gathin.tvhome

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.SystemClock
import java.util.Random

/**
 * A carved jack-o'-lantern for the network pill while the Halloween skin is on: its face glows
 * while the TV is online and goes dark when the connection drops. The candle's brightness follows
 * the signal level (1 to 4) and flickers a little while started; Ethernet burns steady. It is two
 * pictures of the same pumpkin, dark and lit (from Microsoft's Fluent Emoji 3D, MIT), cross-faded,
 * so it reads like the other skin's photo-real icons rather than a drawing. Frames run at about 15
 * fps only while the candle burns or fades; nothing is allocated per frame.
 */
public final class JackOLanternDrawable : Drawable, FestiveLamp {

    private val density: Float

    private val dark: Bitmap
    private val lit: Bitmap

    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val noise: FloatArray = FloatArray(64)

    private val epoch: Long = SystemClock.uptimeMillis()

    private var level: Int = 4

    private var primed: Boolean = false
    private var running: Boolean = false
    private var steady: Boolean = false
    private var reduced: Boolean = false

    private var glowFrom: Float = 1f
    private var glowTo: Float = 1f

    private var fadeStart: Long = 0L

    private var alpha: Int = 255

    private val tick: Runnable =
        object : Runnable {

            public override fun run() {
                invalidateSelf()
                if (wantsFrames()) scheduleSelf(this, SystemClock.uptimeMillis() + FRAME_MS)
            }
        }

    public constructor(res: Resources, density: Float) {
        this.density = density
        dark = BitmapFactory.decodeResource(res, R.drawable.halloween_pumpkin_dark)
        lit = BitmapFactory.decodeResource(res, R.drawable.halloween_pumpkin_lit)
        val rnd: Random = Random(0xC731L)
        run {
            var i: Int = 0
            while (i < noise.size) {
                noise[i] = rnd.nextFloat()
                i++
            }
        }
    }

    public override fun setFlame(newLevel: Int) {
        val lvl: Int = Math.max(0, Math.min(4, newLevel))
        val now: Long = SystemClock.uptimeMillis()
        if (!primed || reduced) {
            primed = true
            level = lvl
            glowFrom = (LEVEL_GLOW[lvl]).also { glowTo = it }
            kick()
            return
        }
        if (lvl == level) return
        glowFrom = glow(now)
        glowTo = LEVEL_GLOW[lvl]
        fadeStart = now
        level = lvl
        kick()
    }

    public override fun setSteady(steady: Boolean) {
        if (this.steady == steady) return
        this.steady = steady
        invalidateSelf()
    }

    public override fun setReducedMotion(reducedMotion: Boolean) {
        if (reduced == reducedMotion) return
        reduced = reducedMotion
        if (reduced) glowFrom = glowTo
        kick()
    }

    public override fun start() {
        if (running) return
        running = true
        kick()
    }

    public override fun stop() {
        if (!running) return
        running = false
        glowFrom = glowTo
        kick()
    }

    public override fun isRunning(): Boolean {
        return running
    }

    public override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
        val changed: Boolean = super.setVisible(visible, restart)
        if (changed) kick()
        return changed
    }

    private fun fading(now: Long): Boolean {
        return glowFrom != glowTo && now - fadeStart < FADE_MS
    }

    private fun wantsFrames(): Boolean {
        return running &&
            isVisible() &&
            !reduced &&
            (level > 0 || fading(SystemClock.uptimeMillis()))
    }

    private fun kick() {
        unscheduleSelf(tick)
        if (wantsFrames()) scheduleSelf(tick, SystemClock.uptimeMillis() + FRAME_MS)
        invalidateSelf()
    }

    /** The face's brightness now, easing from the last level to the new one. */
    private fun glow(now: Long): Float {
        val p: Float = Math.min(1f, Math.max(0f, (now - fadeStart) / FADE_MS.toFloat()))
        val e: Float = 1f - (1f - p) * (1f - p)
        return glowFrom + (glowTo - glowFrom) * e
    }

    /** A candle's flicker: smooth noise around 1, a slow breath when steady, nothing when still. */
    private fun flicker(now: Long): Float {
        if (!running || reduced || level == 0) return 1f
        val t: Float = (now - epoch) / 1000f
        if (steady) return 0.97f + 0.03f * Math.sin((t * 1.6f).toDouble()).toFloat()
        val x: Float = t * 7f
        val i: Int = x.toInt()
        val f: Float = x - i
        val s: Float = f * f * (3f - 2f * f)
        val n: Float = noise[i and 63] + (noise[(i + 1) and 63] - noise[i and 63]) * s
        return 0.84f + 0.16f * n
    }

    public override fun draw(canvas: Canvas) {
        val now: Long = SystemClock.uptimeMillis()
        paint.setAlpha(alpha)
        canvas.drawBitmap(dark, null, getBounds(), paint)
        val g: Float = glow(now) * flicker(now)
        if (g <= 0.01f) return
        paint.setAlpha(Math.round(alpha * Math.min(1f, g)))
        canvas.drawBitmap(lit, null, getBounds(), paint)
    }

    public override fun getIntrinsicWidth(): Int {
        return Math.round(BOX_DP * density)
    }

    public override fun getIntrinsicHeight(): Int {
        return Math.round(BOX_DP * density)
    }

    public override fun setAlpha(alpha: Int) {
        if (this.alpha == alpha) return
        this.alpha = alpha
        invalidateSelf()
    }

    public override fun getAlpha(): Int {
        return alpha
    }

    public override fun setColorFilter(filter: ColorFilter?) {
        paint.setColorFilter(filter)
        invalidateSelf()
    }

    @SuppressWarnings("deprecation")
    public override fun getOpacity(): Int {
        return PixelFormat.TRANSLUCENT
    }

    companion object {
        private val BOX_DP: Float = 24f

        private val FRAME_MS: Long = 66
        private val FADE_MS: Long = 350

        /** How brightly the face glows at each level; index 0 is dark. */
        private val LEVEL_GLOW: FloatArray = floatArrayOf(0f, 0.55f, 0.72f, 0.88f, 1f)
    }
}
