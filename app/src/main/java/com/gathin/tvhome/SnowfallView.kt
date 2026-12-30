package com.gathin.tvhome

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.View
import java.util.Random

/**
 * A transparent full-screen overlay for the winter skins' first Home of the day: a one-off snowfall
 * for Christmas (soft flakes drifting down at a steady pace, the bigger ones drawn as six-armed
 * crystals) or a burst of confetti for New Year (small gold, silver and coloured strips that fall
 * faster, spin and flip). Pieces fade in at the top and out over the last part of their fall;
 * everything finishes within the given duration, then the callback runs on the main thread. The
 * view takes no focus, clicks or accessibility, and allocates nothing per frame.
 */
public final class SnowfallView : View {

    private val density: Float

    private val confetti: Boolean

    private val rnd: Random = Random()

    private val fill: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val arm: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var count: Int = 0

    private var xFrac: FloatArray = FloatArray(0)
    private var delay: FloatArray = FloatArray(0)
    private var life: FloatArray = FloatArray(0)
    private var drop: FloatArray = FloatArray(0)

    private var size: FloatArray = FloatArray(0)
    private var swayAmp: FloatArray = FloatArray(0)
    private var swayFreq: FloatArray = FloatArray(0)
    private var swayPhase: FloatArray = FloatArray(0)

    private var rot0: FloatArray = FloatArray(0)
    private var spin: FloatArray = FloatArray(0)

    private var color: IntArray = IntArray(0)

    private var playing: Boolean = false

    private var start: Long = 0L
    private var duration: Long = 0L

    private var onDone: Runnable? = null

    private val finish: Runnable = Runnable { finish() }

    /** {@code confetti} plays New Year's confetti instead of snow. */
    public constructor(context: Context, confetti: Boolean) : super(context) {

        this.confetti = confetti
        density = context.getResources().getDisplayMetrics().density
        setFocusable(false)
        setClickable(false)
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)
        setWillNotDraw(false)
        arm.setStyle(Paint.Style.STROKE)
        arm.setStrokeCap(Paint.Cap.ROUND)
        arm.setColor(0xFFFFFFFF.toInt())
    }

    /**
     * Plays {@code pieces} flakes or strips over {@code durationMs}, then runs {@code done} on the
     * main thread.
     */
    public fun play(pieces: Int, durationMs: Long, done: Runnable) {
        if (playing) {
            removeCallbacks(finish)
            finish()
        }
        val n: Int = Math.max(0, pieces)
        ensureCapacity(n)
        count = n
        duration = Math.max(1, durationMs)
        onDone = done
        run {
            var i: Int = 0
            while (i < n) {
                xFrac[i] = (i + rnd.nextFloat()) / n
                delay[i] = rnd.nextFloat() * (if (confetti) 0.25f else 0.4f)
                life[i] = 0.55f + rnd.nextFloat() * (1f - delay[i] - 0.55f)
                drop[i] = 0.75f + rnd.nextFloat() * 0.35f
                size[i] =
                    if (confetti) 5f + rnd.nextFloat() * 4f
                    else 2.5f + rnd.nextFloat() * rnd.nextFloat() * 6f
                swayAmp[i] = (if (confetti) 8f else 14f) + rnd.nextFloat() * 18f
                swayFreq[i] = 0.3f + rnd.nextFloat() * 0.5f
                swayPhase[i] = rnd.nextFloat() * TAU.toFloat()
                rot0[i] = rnd.nextFloat() * 360f
                spin[i] =
                    (30f + rnd.nextFloat() * (if (confetti) 300f else 60f)) *
                        (if (rnd.nextBoolean()) 1f else -1f)
                color[i] = CONFETTI[rnd.nextInt(CONFETTI.size)]
                i++
            }
        }
        playing = true
        start = SystemClock.uptimeMillis()
        postDelayed(finish, duration)
        postInvalidateOnAnimation()
    }

    private fun finish() {
        if (!playing) return
        playing = false
        invalidate()
        val done: Runnable? = onDone
        onDone = null
        if (done != null) done.run()
    }

    protected override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        if (playing) {
            removeCallbacks(finish)
            finish()
        }
    }

    protected override fun onDraw(c: Canvas) {
        if (!playing) return
        val now: Long = SystemClock.uptimeMillis()
        val elapsed: Float = (now - start) / duration.toFloat()
        val secs: Float = (now - start) / 1000f
        val w: Float = getWidth().toFloat()
        val h: Float = getHeight().toFloat()
        run {
            for (i in (0) until (count)) {
                val p: Float = (elapsed - delay[i]) / life[i]
                if (p <= 0f || p >= 1f) continue
                val r: Float = size[i] * density
                // snow falls at a steady pace; confetti gathers speed
                val fall: Float = if (confetti) (p + p * p) * 0.5f else p
                val y: Float = -r * 2f + (h * drop[i] + r * 2f) * fall
                val sway: Double = TAU * swayFreq[i] * secs + swayPhase[i]
                val x: Float = xFrac[i] * w + swayAmp[i] * density * Math.sin(sway).toFloat()
                val a: Int =
                    if (p < 0.08f) (255 * p / 0.08f).toInt()
                    else if (p > 0.75f) (255 * (1f - (p - 0.75f) / 0.25f)).toInt() else 255
                val angle: Float = rot0[i] + spin[i] * secs
                if (confetti) {
                    val flip: Float = Math.cos(TAU * 1.3 * secs + swayPhase[i]).toFloat()
                    fill.setColor(color[i])
                    fill.setAlpha(a)
                    c.save()
                    c.translate(x, y)
                    c.rotate(angle)
                    c.scale(Math.max(0.12f, Math.abs(flip)), 1f)
                    c.drawRect(-r * 0.3f, -r * 0.7f, r * 0.3f, r * 0.7f, fill)
                    c.restore()
                } else {
                    fill.setColor(0xFFFFFFFF.toInt())
                    fill.setAlpha(a * 7 / 8)
                    c.drawCircle(x, y, r * 0.42f, fill)
                    if (size[i] > 5f) {
                        // a bigger flake shows its six arms, turning slowly
                        arm.setStrokeWidth(Math.max(1f, r * 0.12f))
                        arm.setAlpha(a * 3 / 4)
                        c.save()
                        c.translate(x, y)
                        c.rotate(angle)
                        run {
                            var k: Int = 0
                            while (k < 3) {
                                c.drawLine(-r, 0f, r, 0f, arm)
                                c.rotate(60f)
                                k++
                            }
                        }
                        c.restore()
                    }
                }
            }
        }
        postInvalidateOnAnimation()
    }

    private fun ensureCapacity(n: Int) {
        if (xFrac.size >= n) return
        xFrac = FloatArray(n)
        delay = FloatArray(n)
        life = FloatArray(n)
        drop = FloatArray(n)
        size = FloatArray(n)
        swayAmp = FloatArray(n)
        swayFreq = FloatArray(n)
        swayPhase = FloatArray(n)
        rot0 = FloatArray(n)
        spin = FloatArray(n)
        color = IntArray(n)
    }

    companion object {
        private val CONFETTI: IntArray =
            intArrayOf(
                0xFFFFC53D.toInt(),
                0xFFE8EEF7.toInt(),
                0xFFFF4D6D.toInt(),
                0xFF4DA3FF.toInt(),
                0xFF3DDC6A.toInt(),
                0xFFFFE28A.toInt(),
            )

        private val TAU: Double = 2 * Math.PI
    }
}
