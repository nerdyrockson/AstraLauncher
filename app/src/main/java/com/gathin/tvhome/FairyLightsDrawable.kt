package com.gathin.tvhome

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.SystemClock

/**
 * A string of five fairy lights for the network pill while the Christmas or New Year skin is on:
 * the bulbs light from left to right with the signal (two at level 1, all five at level 4), all go
 * dark offline, and each fades in or out as the level changes. Lit bulbs twinkle gently while
 * started; Ethernet burns steady. Drawn in a 24 x 24 unit box scaled into the bounds, with dark
 * outlines so it reads on the frosted and on the white (focused) pill. Frames run at about 15 fps
 * only while something moves; nothing is allocated per frame. The first {@link #setFlame} call
 * applies its level without an animation.
 */
public final class FairyLightsDrawable : Drawable, FestiveLamp {

    private val density: Float

    private val colors: IntArray

    private val bx: FloatArray = FloatArray(BULBS)
    private val by: FloatArray = FloatArray(BULBS)
    private val tilt: FloatArray = FloatArray(BULBS)

    private val from: FloatArray = FloatArray(BULBS)
    private val to: FloatArray = FloatArray(BULBS)

    private val freq: FloatArray = FloatArray(BULBS)
    private val phase: FloatArray = FloatArray(BULBS)

    private val glows: Array<Shader> = arrayOfNulls<Shader>(BULBS) as Array<Shader>

    private val wire: Path = Path()
    private val bulb: Path = Path()

    private val wirePaint: Paint
    private val socketPaint: Paint
    private val bulbPaint: Paint
    private val edgePaint: Paint
    private val shinePaint: Paint
    private val glowPaint: Paint

    private val paints: Array<Paint>

    private var level: Int = 4

    private var primed: Boolean = false
    private var running: Boolean = false
    private var steady: Boolean = false
    private var reduced: Boolean = false

    private var fadeStart: Long = 0L

    private var alpha: Int = 255

    private val epoch: Long = SystemClock.uptimeMillis()

    private val tick: Runnable =
        object : Runnable {

            public override fun run() {
                invalidateSelf()
                val now: Long = SystemClock.uptimeMillis()
                if (wantsFrames(now)) scheduleSelf(this, now + FRAME_MS)
            }
        }

    /** {@code newYear} picks the gold and silver string instead of the coloured one. */
    public constructor(density: Float, newYear: Boolean) {
        this.density = density
        colors = if (newYear) NEW_YEAR else CHRISTMAS
        // the wire sags from (1.5, 4) to (22.5, 4), lowest in the middle; each bulb hangs from it,
        // tilted with it
        wire.moveTo(1.5f, 4f)
        wire.quadTo(12f, 15f, 22.5f, 4f)
        run {
            var i: Int = 0
            while (i < BULBS) {
                val t: Float = (i + 0.5f) / BULBS
                val x: Float = 1.5f + 21f * t
                val y: Float = (1 - t) * (1 - t) * 4f + 2 * (1 - t) * t * 15f + t * t * 4f
                val slope: Float = 2 * (1 - t) * (15f - 4f) + 2 * t * (4f - 15f)
                // dy/dt over dx/dt = 21
                bx[i] = x
                by[i] = y
                tilt[i] =
                    Math.toDegrees(Math.atan2((slope).toDouble(), (21f).toDouble())).toFloat() *
                        0.6f
                glows[i] =
                    RadialGradient(
                        0f,
                        0f,
                        1f,
                        intArrayOf(colors[i] and 0xCCFFFFFF.toInt(), colors[i] and 0x00FFFFFF),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                freq[i] = 0.55f + 0.13f * i
                phase[i] = i * 1.7f
                i++
            }
        }
        // one bulb, hanging down from its socket at the origin: rounded at the bottom, narrowing to
        // the neck
        bulb.moveTo(-0.9f, 1.1f)
        bulb.cubicTo(-2.1f, 2.4f, -2.1f, 5.6f, 0f, 6.2f)
        bulb.cubicTo(2.1f, 5.6f, 2.1f, 2.4f, 0.9f, 1.1f)
        bulb.close()

        wirePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        wirePaint.setStyle(Paint.Style.STROKE)
        wirePaint.setStrokeWidth(0.8f)
        wirePaint.setStrokeCap(Paint.Cap.ROUND)
        wirePaint.setColor(0xFF2E4A34.toInt())
        socketPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        socketPaint.setColor(0xFF3A3F46.toInt())
        bulbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        edgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        edgePaint.setStyle(Paint.Style.STROKE)
        edgePaint.setStrokeWidth(0.55f)
        edgePaint.setStrokeJoin(Paint.Join.ROUND)
        edgePaint.setColor(OUTLINE)
        shinePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        shinePaint.setColor(0xCCFFFFFF.toInt())
        glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        paints = arrayOf<Paint>(wirePaint, socketPaint, bulbPaint, edgePaint, shinePaint, glowPaint)
    }

    // ---- FestiveLamp ----

    /**
     * 0 puts every bulb out; 1 to 4 is the signal strength, lighting two to five bulbs from the
     * left.
     */
    public override fun setFlame(newLevel: Int) {
        val lvl: Int = Math.max(0, Math.min(4, newLevel))
        if (primed && lvl == level) return
        val now: Long = SystemClock.uptimeMillis()
        run {
            var i: Int = 0
            while (i < BULBS) {
                from[i] = brightness(i, now)
                i++
            }
        }
        level = lvl
        run {
            var i: Int = 0
            while (i < BULBS) {
                to[i] = if (i < LIT[lvl]) 1f else 0f
                i++
            }
        }
        if (!primed || !animates()) {
            System.arraycopy(to, 0, from, 0, BULBS)
            fadeStart = 0
        } else {
            fadeStart = now
        }
        primed = true
        kick()
    }

    /** A steady string (Ethernet) does not twinkle. */
    public override fun setSteady(steady: Boolean) {
        if (this.steady == steady) return
        this.steady = steady
        kick()
    }

    /** With reduced motion the bulbs do not twinkle and level changes are instant. */
    public override fun setReducedMotion(reducedMotion: Boolean) {
        if (reduced == reducedMotion) return
        reduced = reducedMotion
        if (reduced) snap()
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
        snap()
        kick()
    }

    public override fun isRunning(): Boolean {
        return running
    }

    public override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
        val changed: Boolean = super.setVisible(visible, restart)
        if (changed) {
            if (!visible) snap()
            kick()
        }
        return changed
    }

    // ---- state ----

    private fun animates(): Boolean {
        return running && !reduced && isVisible()
    }

    private fun fading(now: Long): Boolean {
        return fadeStart != 0.toLong() && now - fadeStart < FADE_MS
    }

    private fun twinkles(): Boolean {
        return animates() && !steady && level > 0
    }

    private fun wantsFrames(now: Long): Boolean {
        return animates() && (twinkles() || fading(now))
    }

    private fun kick() {
        unscheduleSelf(tick)
        val now: Long = SystemClock.uptimeMillis()
        if (wantsFrames(now)) scheduleSelf(tick, now + FRAME_MS)
        invalidateSelf()
    }

    private fun snap() {
        System.arraycopy(to, 0, from, 0, BULBS)
        fadeStart = 0
    }

    /** How lit bulb {@code i} is now, 0 to 1, before twinkling. */
    private fun brightness(i: Int, now: Long): Float {
        if (!primed) return to[i]
        if (!fading(now)) return to[i]
        var p: Float = (now - fadeStart) / FADE_MS.toFloat()
        p = p * p * (3 - 2 * p)
        return from[i] + (to[i] - from[i]) * p
    }

    // ---- drawing ----

    public override fun draw(c: Canvas) {
        val b: Rect = getBounds()
        if (b.isEmpty()) return
        val now: Long = SystemClock.uptimeMillis()
        val secs: Float = (now - epoch) / 1000f
        val save: Int = c.save()
        c.translate((b.left).toFloat(), (b.top).toFloat())
        c.scale(b.width() / BOX, b.height() / BOX)

        wirePaint.setAlpha(alpha)
        c.drawPath(wire, wirePaint)
        run {
            var i: Int = 0
            while (i < BULBS) {
                var lit: Float = brightness(i, now)
                if (lit > 0f && twinkles()) {
                    lit *=
                        0.78f + 0.22f * Math.sin(2 * Math.PI * freq[i] * secs + phase[i]).toFloat()
                }
                drawBulb(c, i, lit)
                i++
            }
        }
        c.restoreToCount(save)
    }

    private fun drawBulb(c: Canvas, i: Int, lit: Float) {
        val color: Int = colors[i]
        c.save()
        c.translate(bx[i], by[i])
        c.rotate(tilt[i])
        if (lit > 0.02f) {
            // the glow around a lit bulb, in its own colour
            glowPaint.setShader(glows[i])
            glowPaint.setAlpha((alpha * 0.55f * lit).toInt())
            c.save()
            c.translate(0f, 4f)
            c.scale(3.8f, 3.8f)
            c.drawCircle(0f, 0f, 1f, glowPaint)
            c.restore()
        }
        socketPaint.setAlpha(alpha)
        c.drawRect(-0.95f, -0.2f, 0.95f, 1.3f, socketPaint)
        bulbPaint.setColor(mix(shade(color, 0.32f), color, lit))
        bulbPaint.setAlpha(alpha)
        c.drawPath(bulb, bulbPaint)
        edgePaint.setAlpha(alpha)
        c.drawPath(bulb, edgePaint)
        if (lit > 0.02f) {
            shinePaint.setAlpha((alpha * 0.8f * lit).toInt())
            c.drawCircle(-0.55f, 3.2f, 0.55f, shinePaint)
        }
        c.restore()
    }

    public override fun getIntrinsicWidth(): Int {
        return Math.round(BOX * density)
    }

    public override fun getIntrinsicHeight(): Int {
        return Math.round(BOX * density)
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
        for (p: Paint in paints) p.setColorFilter(filter)
        invalidateSelf()
    }

    @SuppressWarnings("deprecation")
    public override fun getOpacity(): Int {
        return PixelFormat.TRANSLUCENT
    }

    companion object {
        private val BOX: Float = 24f

        private val FRAME_MS: Long = 66
        private val FADE_MS: Long = 260

        private val BULBS: Int = 5

        /** Bulbs lit at each level; index 0 is offline. */
        private val LIT: IntArray = intArrayOf(0, 2, 3, 4, 5)

        /** Red, gold, green, blue, red; the New Year string is gold and silver. */
        private val CHRISTMAS: IntArray =
            intArrayOf(
                0xFFFF4040.toInt(),
                0xFFFFC53D.toInt(),
                0xFF3DDC6A.toInt(),
                0xFF4DA3FF.toInt(),
                0xFFFF4040.toInt(),
            )

        private val NEW_YEAR: IntArray =
            intArrayOf(
                0xFFFFC53D.toInt(),
                0xFFE8EEF7.toInt(),
                0xFFFFC53D.toInt(),
                0xFFE8EEF7.toInt(),
                0xFFFFC53D.toInt(),
            )

        private val OUTLINE: Int = 0xFF1C1F24.toInt()

        @JvmStatic
        private fun shade(c: Int, f: Float): Int {
            val r: Int = (((c shr 16) and 0xFF) * f).toInt()
            val g: Int = (((c shr 8) and 0xFF) * f).toInt()
            val b: Int = ((c and 0xFF) * f).toInt()
            return 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
        }

        @JvmStatic
        private fun mix(a: Int, b: Int, t: Float): Int {
            var t = t
            t = Math.max(0f, Math.min(1f, t))
            val r: Int =
                (((a shr 16) and 0xFF) + ((((b shr 16) and 0xFF) - ((a shr 16) and 0xFF)) * t))
                    .toInt()
            val g: Int =
                (((a shr 8) and 0xFF) + ((((b shr 8) and 0xFF) - ((a shr 8) and 0xFF)) * t)).toInt()
            val bl: Int = ((a and 0xFF) + (((b and 0xFF) - (a and 0xFF)) * t)).toInt()
            return 0xFF000000.toInt() or (r shl 16) or (g shl 8) or bl
        }
    }
}
