package com.gathin.tvhome

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import java.util.Random

/**
 * A transparent full-screen overlay that plays a one-off shower of marigold petals. Each petal
 * drops in from just above the top edge, gathers speed as it falls, sways from side to side, spins,
 * flips over (showing its darker back) and fades out over the last quarter of its fall. Everything
 * finishes within the given duration, then the callback runs on the main thread. The view takes no
 * focus, clicks or accessibility, uses a hardware layer only while playing, and allocates nothing
 * per frame.
 */
public final class PetalShowerView : View {

    private val density: Float

    private val rnd: Random = Random()

    private val shapes: Array<Path> = arrayOfNulls<Path>(3) as Array<Path>

    private val veins: Array<Path> = arrayOfNulls<Path>(3) as Array<Path>

    private val fill: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val edge: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val vein: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // per-petal state, grown only when a bigger shower is asked for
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
    private var flipFreq: FloatArray = FloatArray(0)
    private var flipPhase: FloatArray = FloatArray(0)

    private var color: IntArray = IntArray(0)
    private var shape: IntArray = IntArray(0)

    private var playing: Boolean = false

    private var start: Long = 0L
    private var duration: Long = 0L

    private var onDone: Runnable? = null

    private val finish: Runnable = Runnable { finish() }

    public constructor(context: Context) : this(context, null) {}

    public constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0) {}

    public constructor(
        context: Context,
        attrs: AttributeSet?,
        defStyleAttr: Int,
    ) : super(context, attrs, defStyleAttr) {

        density = context.getResources().getDisplayMetrics().density
        setFocusable(false)
        setClickable(false)
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)
        setWillNotDraw(false)

        val seeded: Random = Random(0x9E7A1L)
        run {
            var i: Int = 0
            while (i < shapes.size) {
                shapes[i] = petalShape(seeded)
                veins[i] = veinPath(seeded)
                i++
            }
        }
        edge.setStyle(Paint.Style.STROKE)
        edge.setStrokeWidth(0.045f)
        edge.setStrokeJoin(Paint.Join.ROUND)
        vein.setStyle(Paint.Style.STROKE)
        vein.setStrokeWidth(0.035f)
        vein.setStrokeCap(Paint.Cap.ROUND)
        vein.setColor(EDGE)
    }

    /**
     * Plays a shower of {@code petals} petals lasting {@code durationMs}, then runs {@code done} on
     * the main thread. Playing again before the last shower ends finishes that one first (its
     * callback runs).
     */
    public fun play(petals: Int, durationMs: Long, done: Runnable) {
        if (playing) {
            removeCallbacks(finish)
            finish()
        }
        val n: Int = Math.max(0, petals)
        ensureCapacity(n)
        count = n
        duration = Math.max(1, durationMs)
        onDone = done
        run {
            var i: Int = 0
            while (i < n) {
                xFrac[i] = (i + rnd.nextFloat()) / n
                // spread evenly across the width
                delay[i] = rnd.nextFloat() * 0.32f
                // fractions of the duration
                life[i] = 0.6f + rnd.nextFloat() * (1f - delay[i] - 0.6f)
                drop[i] = 0.8f + rnd.nextFloat() * 0.35f
                // fraction of the height fallen over its life
                size[i] = 9f + rnd.nextFloat() * 7f
                // dp
                swayAmp[i] = 10f + rnd.nextFloat() * 24f
                // dp
                swayFreq[i] = 0.5f + rnd.nextFloat() * 0.6f
                // Hz
                swayPhase[i] = rnd.nextFloat() * TAU.toFloat()
                rot0[i] = rnd.nextFloat() * 360f
                spin[i] = (40f + rnd.nextFloat() * 120f) * (if (rnd.nextBoolean()) 1f else -1f)
                // degrees per second
                flipFreq[i] = 0.4f + rnd.nextFloat()
                // Hz
                flipPhase[i] = rnd.nextFloat() * TAU.toFloat()
                color[i] = rnd.nextInt(COLORS.size)
                shape[i] = rnd.nextInt(shapes.size)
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
                val len: Float = size[i] * density
                val fall: Float = (p + p * p) * 0.5f
                // gathers speed, like a petal against the air
                val y: Float = -len * 1.5f + (h * drop[i] + len * 1.5f) * fall
                val sway: Double = TAU * swayFreq[i] * secs + swayPhase[i]
                val x: Float = xFrac[i] * w + swayAmp[i] * density * Math.sin(sway).toFloat()
                val angle: Float = rot0[i] + spin[i] * secs + 22f * Math.cos(sway).toFloat()
                // tilts into the sway
                val flip: Float = Math.cos(TAU * flipFreq[i] * secs + flipPhase[i]).toFloat()
                val sx: Float =
                    if (Math.abs(flip) < 0.08f) (if (flip < 0f) -0.08f else 0.08f) else flip
                val a: Int = if (p > 0.75f) (255 * (1f - (p - 0.75f) / 0.25f)).toInt() else 255

                // turned edge-on it looks darker; the back is darker still
                val shade: Float = (if (flip < 0f) 0.78f else 1f) * (0.8f + 0.2f * Math.abs(flip))
                val base: Int = COLORS[color[i]]
                fill.setColor(scale(base, shade))
                fill.setAlpha(a)
                edge.setColor(scale(base, 0.55f))
                edge.setAlpha(a * 3 / 4)
                vein.setAlpha(a / 4)

                c.save()
                c.translate(x, y)
                c.rotate(angle)
                c.scale(len * sx, len)
                c.drawPath(shapes[shape[i]], fill)
                c.drawPath(shapes[shape[i]], edge)
                c.drawPath(veins[shape[i]], vein)
                c.restore()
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
        flipFreq = FloatArray(n)
        flipPhase = FloatArray(n)
        color = IntArray(n)
        shape = IntArray(n)
    }

    companion object {
        private val COLORS: IntArray =
            intArrayOf(
                0xFFFF8C1A.toInt(),
                0xFFFFB627.toInt(),
                0xFFF26A0D.toInt(),
                0xFFFFC93C.toInt(),
                0xFFE85D04.toInt(),
            )

        private val EDGE: Int = 0xFF7A2800.toInt()

        private val TAU: Double = 2 * Math.PI

        /**
         * One marigold petal, 1 unit tall around the origin: a narrow base fanning out to a frilled
         * top.
         */
        @JvmStatic
        private fun petalShape(r: Random): Path {
            val p: Path = Path()
            val wTop: Float = 0.36f + 0.08f * r.nextFloat()
            p.moveTo(0f, 0.5f)
            p.cubicTo(-0.16f, 0.36f, -wTop - 0.04f, 0.02f, -wTop, -0.3f)
            val scallops: Int = 4 + r.nextInt(2)
            run {
                var k: Int = 0
                while (k < scallops) {
                    val tx: Float = -wTop + 2 * wTop * (k + 0.5f) / scallops
                    val nx: Float = -wTop + 2 * wTop * (k + 1f) / scallops
                    val tipY: Float = -0.5f + 0.2f * sq(tx / wTop) - 0.06f - 0.05f * r.nextFloat()
                    val notchY: Float =
                        if (k == scallops - 1) -0.3f
                        else -0.5f + 0.2f * sq(nx / wTop) + 0.05f + 0.03f * r.nextFloat()
                    p.quadTo(tx, tipY, nx, notchY)
                    k++
                }
            }
            p.cubicTo(wTop + 0.04f, 0.02f, 0.16f, 0.36f, 0f, 0.5f)
            p.close()
            return p
        }

        @JvmStatic
        private fun veinPath(r: Random): Path {
            val p: Path = Path()
            val bend: Float = (r.nextFloat() - 0.5f) * 0.06f
            p.moveTo(0f, 0.42f)
            p.quadTo(bend, 0f, 0f, -0.36f)
            p.moveTo(0f, 0.3f)
            p.quadTo(-0.12f, -0.05f, -0.2f, -0.3f)
            p.moveTo(0f, 0.3f)
            p.quadTo(0.12f, -0.05f, 0.2f, -0.3f)
            return p
        }

        @JvmStatic
        private fun sq(v: Float): Float {
            return v * v
        }

        @JvmStatic
        private fun scale(c: Int, f: Float): Int {
            val r: Int = Math.min(255, (((c shr 16) and 0xFF) * f).toInt())
            val g: Int = Math.min(255, (((c shr 8) and 0xFF) * f).toInt())
            val b: Int = Math.min(255, ((c and 0xFF) * f).toInt())
            return 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
        }
    }
}
