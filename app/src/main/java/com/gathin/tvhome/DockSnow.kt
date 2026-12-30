package com.gathin.tvhome

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import java.util.Random

/** Home-only snowfall. Heights and particle coordinates are measured in dp. */
final internal class DockSnow : View {

    private val rng: Random = Random()

    private val ink: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val crystal: Path = Path()
    private val bank: Path = Path()

    private val scale: Float

    private val depth: FloatArray = FloatArray(161)

    private val loc: IntArray = IntArray(2)
    private val origin: IntArray = IntArray(2)

    private val grid: View
    private val dashboard: View

    private val dock: DockDecoration?

    private var running: Boolean = false

    private var last: Long = 0L

    private var time: Float = 0.0f

    private class Flake {
        @JvmField internal var x: Float = 0f
        @JvmField internal var y: Float = 0f
        @JvmField internal var r: Float = 0f
        @JvmField internal var speed: Float = 0f
        @JvmField internal var phase: Float = 0.0f
    }

    private val flakes: Array<Flake> = arrayOfNulls<Flake>(104) as Array<Flake>

    internal constructor(
        ctx: Context,
        grid: View,
        dashboard: View,
        dock: DockDecoration?,
    ) : super(ctx) {

        this.grid = grid
        this.dashboard = dashboard
        this.dock = dock
        scale = getResources().getDisplayMetrics().density
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)
        ink.setStrokeCap(Paint.Cap.ROUND)
        run {
            var i: Int = 0
            while (i < 6) {
                val a: Double = i * Math.PI / 3
                val x: Float = Math.cos(a).toFloat()
                val y: Float = Math.sin(a).toFloat()
                crystal.moveTo(0f, 0f)
                crystal.lineTo(x, y)
                run {
                    var sign: Int = -1
                    while (sign <= 1) {
                        crystal.moveTo(.54f * x, .54f * y)
                        crystal.lineTo(.78f * x - sign * .2f * y, .78f * y + sign * .2f * x)
                        sign += 2
                    }
                }
                i++
            }
        }
        run {
            var i: Int = 0
            while (i < flakes.size) {
                flakes[i] = Flake()
                i++
            }
        }
    }

    internal fun running(on: Boolean) {
        running = on
        last = 0
        invalidate()
    }

    public override fun onWindowFocusChanged(focus: Boolean) {
        super.onWindowFocusChanged(focus)
        last = 0
        invalidate()
    }

    private fun reset(f: Flake, w: Float, y: Float) {
        f.x = rng.nextFloat() * w
        f.y = y
        val z: Float = rng.nextFloat()
        f.r = .8f + 1.65f * z * z
        f.speed = 24 + 40 * z
        f.phase = rng.nextFloat() * 6.28f
    }

    private fun settle(i: Int, r: Float) {
        run {
            var j: Int = Math.max(0, i - 5)
            while (j <= Math.min(160, i + 5)) {
                val limit: Float =
                    8 + 2 * Math.sin(j * .24).toFloat() + 1.4f * Math.sin(j * .58).toFloat()
                val t: Float = 1 - Math.abs(j - i) / 6f
                depth[j] += r * .62f * t * t * Math.max(0f, 1f - depth[j] / limit)
                j++
            }
        }
    }

    private fun height(i: Int): Float {
        return (1.3f + depth[i]) * Math.min(1f, Math.min(i, 160 - i) / 4f)
    }

    protected override fun onDraw(c: Canvas) {
        if (!running || !isShown()) return
        val now: Long = SystemClock.uptimeMillis()
        val dt: Float = if (last == 0.toLong()) 0f else Math.min(.10f, (now - last) * .001f)
        last = now
        time += dt
        val w: Float = getWidth() / scale
        val h: Float = getHeight() / scale
        c.scale(scale, scale)
        var shelf: Boolean =
            dock != null && !dock.snowBounds.isEmpty() && dashboard.isShown() && grid.isShown()
        var left: Float = 0.toFloat()
        var right: Float = 0.toFloat()
        var top: Float = 0.toFloat()
        if (shelf) {
            grid.getLocationInWindow(loc)
            getLocationInWindow(origin)
            left = (dock!!.snowBounds.left + loc[0] - origin[0]) / scale + 17
            right = (dock!!.snowBounds.right + loc[0] - origin[0]) / scale - 17
            top = (dock!!.snowBounds.top + loc[1] - origin[1]) / scale
            shelf = right > left && top > 0 && top < h
        }
        for (f: Flake in flakes) {
            if (f.r == 0.toFloat()) reset(f, w, rng.nextFloat() * (if (shelf) top else h))
            f.y += dt * f.speed
            f.x +=
                dt *
                    (6 +
                        12 * Math.sin(time * 1.35 + f.phase).toFloat() +
                        6 * Math.sin(time * .6).toFloat())
            if (f.x > w + 5) f.x = (-5).toFloat()
            if (f.x < -5) f.x = w + 5
            if (shelf && f.x >= left && f.x <= right && f.y < top + 6) {
                val i: Int = Math.round(160 * (f.x - left) / (right - left))
                if (f.y + f.r >= top - height(i)) {
                    settle(i, f.r)
                    reset(f, w, -5f)
                    continue
                }
            }
            if (f.y > h + 6) {
                reset(f, w, -5f)
                continue
            }
            ink.setColor(Color.WHITE)
            ink.setAlpha(((50 + 68 * f.r) * (if (f.y > h * .72f) .32f else 1f)).toInt())
            if (f.r > 2.12f) {
                c.save()
                c.translate(f.x, f.y)
                c.rotate(time * 27 + f.phase * 57)
                c.scale(1.95f * f.r, 1.95f * f.r)
                ink.setStyle(Paint.Style.STROKE)
                ink.setStrokeWidth(.25f)
                c.drawPath(crystal, ink)
                c.restore()
                ink.setStyle(Paint.Style.FILL)
            } else c.drawCircle(f.x, f.y, f.r, ink)
        }
        if (shelf) {
            bank.rewind()
            bank.moveTo(left, top + 1)
            val step: Float = (right - left) / 160
            run {
                var j: Int = 1
                while (j < 160) {
                    bank.quadTo(
                        left + j * step,
                        top - height(j),
                        left + (j + .5f) * step,
                        top - (height(j) + height(j + 1)) * .5f,
                    )
                    j++
                }
            }
            bank.lineTo(right, top + 1)
            bank.close()
            c.save()
            c.translate(0f, 1.6f)
            ink.setColor(0x9ab8e0ff.toInt())
            c.drawPath(bank, ink)
            c.restore()
            ink.setColor(0xf4f5fbff.toInt())
            c.drawPath(bank, ink)
        }
        if (hasWindowFocus()) postInvalidateDelayed(32)
    }

    companion object {
        @JvmField internal val KEY: String = "dock_snow"
    }
}
