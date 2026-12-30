package com.gathin.tvhome

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import java.util.Random

/**
 * The Halloween skin's greeting for the first Home of the day: a transparent full-screen overlay
 * where a colony of bats rises from the bottom of the screen and scatters out over the top, beating
 * their wings, then the callback runs on the main thread. The bat is a picture (Microsoft's Fluent
 * Emoji 3D, MIT), squeezed in time with each wing beat and mirrored for half the colony. Like
 * {@link PetalShowerView} it takes no focus, clicks or accessibility and allocates nothing per
 * frame.
 */
public final class BatFlightView : View {

    private val density: Float

    private val bat: Bitmap

    private val rnd: Random = Random()

    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val dst: RectF = RectF()

    private var count: Int = 0

    private var x0: FloatArray = FloatArray(0)
    private var drift: FloatArray = FloatArray(0)
    private var delay: FloatArray = FloatArray(0)
    private var life: FloatArray = FloatArray(0)

    private var size: FloatArray = FloatArray(0)
    private var beatHz: FloatArray = FloatArray(0)
    private var phase: FloatArray = FloatArray(0)
    private var weave: FloatArray = FloatArray(0)

    private var mirror: BooleanArray = BooleanArray(0)

    private var playing: Boolean = false

    private var start: Long = 0L
    private var duration: Long = 0L

    private var onDone: Runnable? = null

    private val finish: Runnable = Runnable { finish() }

    public constructor(context: Context) : super(context) {

        density = context.getResources().getDisplayMetrics().density
        bat = BitmapFactory.decodeResource(context.getResources(), R.drawable.halloween_bat)
        setFocusable(false)
        setClickable(false)
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)
        setWillNotDraw(false)
    }

    /**
     * Sends {@code bats} bats up over {@code durationMs}, then runs {@code done} on the main
     * thread. Playing again before the last flight ends finishes that one first (its callback
     * runs).
     */
    public fun play(bats: Int, durationMs: Long, done: Runnable) {
        if (playing) {
            removeCallbacks(finish)
            finish()
        }
        val n: Int = Math.max(0, bats)
        ensureCapacity(n)
        count = n
        duration = Math.max(1, durationMs)
        onDone = done
        run {
            var i: Int = 0
            while (i < n) {
                x0[i] = (i + rnd.nextFloat()) / n
                // spread across the width
                drift[i] = (rnd.nextFloat() - 0.5f) * 0.5f
                // fraction of the width moved sideways
                delay[i] = rnd.nextFloat() * 0.35f
                // fractions of the duration
                life[i] = 0.55f + rnd.nextFloat() * (1f - delay[i] - 0.55f)
                size[i] = 26f + rnd.nextFloat() * 30f
                // dp
                beatHz[i] = 5f + rnd.nextFloat() * 3f
                phase[i] = rnd.nextFloat() * TAU.toFloat()
                weave[i] = 8f + rnd.nextFloat() * 18f
                // dp of side-to-side weave
                mirror[i] = drift[i] < 0f
                // face the way it is heading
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
                val s: Float = size[i] * density
                val rise: Float = p * (0.6f + 0.4f * p)
                // takes off, then speeds up
                val y: Float = h + s - (h + 2.5f * s) * rise
                val x: Float =
                    (x0[i] + drift[i] * p) * w +
                        weave[i] * density * Math.sin(TAU * 0.8 * secs + phase[i]).toFloat()
                val beat: Float = Math.sin(TAU * beatHz[i] * secs + phase[i]).toFloat()
                val sy: Float = 0.62f + 0.38f * Math.abs(beat)
                // wings folding and opening
                val a: Int =
                    if (p < 0.12f) (255 * p / 0.12f).toInt()
                    else if (p > 0.8f) (255 * (1f - (p - 0.8f) / 0.2f)).toInt() else 255
                paint.setAlpha(a)
                c.save()
                c.translate(x, y)
                c.scale(if (mirror[i]) -1f else 1f, sy)
                dst.set(-s / 2f, -s / 2f, s / 2f, s / 2f)
                c.drawBitmap(bat, null, dst, paint)
                c.restore()
            }
        }
        postInvalidateOnAnimation()
    }

    private fun ensureCapacity(n: Int) {
        if (x0.size >= n) return
        x0 = FloatArray(n)
        drift = FloatArray(n)
        delay = FloatArray(n)
        life = FloatArray(n)
        size = FloatArray(n)
        beatHz = FloatArray(n)
        phase = FloatArray(n)
        weave = FloatArray(n)
        mirror = BooleanArray(n)
    }

    companion object {
        private val TAU: Double = 2 * Math.PI
    }
}
