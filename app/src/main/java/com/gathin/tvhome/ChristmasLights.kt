package com.gathin.tvhome

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View

final internal class ChristmasLights : View {

    private val p: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val wire: Path = Path()

    private val halo: Array<Shader> = arrayOfNulls<Shader>(4) as Array<Shader>

    private val motion: Boolean

    private var running: Boolean = false

    internal constructor(context: Context, reduced: Boolean) : super(context) {

        motion = !reduced && android.animation.ValueAnimator.areAnimatorsEnabled()
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)
        wire.moveTo(-2f, 2f)
        wire.quadTo(240f, 41f, 480f, 5f)
        wire.quadTo(720f, 41f, 962f, 2f)
        run {
            var i: Int = 0
            while (i < 4) {
                halo[i] =
                    RadialGradient(
                        0f,
                        0f,
                        24f,
                        intArrayOf(COLORS[i], COLORS[i] and 0x77ffffff, COLORS[i] and 0xffffff),
                        floatArrayOf(0f, .44f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                i++
            }
        }
    }

    internal fun running(on: Boolean) {
        running = on
        if (on) invalidate()
    }

    private fun bulb(c: Canvas, index: Int, power: Float) {
        val shade: Int = index % 4
        p.setShader(halo[shade])
        p.setAlpha((220 * power).toInt())
        c.drawCircle(0f, 0f, 24f, p)
        p.setShader(null)
        p.setColor(0xff191f27.toInt())
        p.setStrokeWidth(1.45f)
        run {
            var sign: Int = -1
            while (sign <= 1) {
                c.drawLine(sign * 4.6f, -14f, sign * 1.6f, -7f, p)
                c.drawCircle(sign * 4.6f, -14f, 1.55f, p)
                c.drawCircle((sign * 6).toFloat(), 7.8f, 1.45f, p)
                sign += 2
            }
        }
        c.drawRoundRect(-11.8f, -8.7f, 11.8f, 8.7f, 3.8f, 3.8f, p)
        p.setColor(COLORS[shade])
        p.setAlpha((100 + 155 * power).toInt())
        c.drawRoundRect(-10.4f, -7.3f, 10.4f, 7.3f, 2.9f, 2.9f, p)
        p.setColor(Color.WHITE)
        p.setAlpha((38 + 102 * power).toInt())
        c.drawRoundRect(-8.1f, -5.1f, 8.1f, 5.1f, 2.1f, 2.1f, p)
        p.setAlpha((100 + 150 * power).toInt())
        c.drawRoundRect(-6.6f, -4f, -2.5f, -2.3f, .85f, .85f, p)
    }

    protected override fun onDraw(c: Canvas) {
        c.scale(getWidth() / 960f, getHeight() / 62f)
        p.setColor(0xff19382e.toInt())
        p.setStyle(Paint.Style.STROKE)
        p.setStrokeWidth(1.4f)
        c.drawPath(wire, p)
        p.setStyle(Paint.Style.FILL)
        val animate: Boolean = running && motion && isShown() && hasWindowFocus()
        val time: Double = SystemClock.uptimeMillis() * .001
        run {
            var i: Int = 0
            while (i <= 20) {
                val x: Float = 6 + 47.4f * i
                val u: Float = if (x <= 480) x / 480f else (960 - x) / 480f
                val y: Float = 2 + 78 * u - 75 * u * u
                val tilt: Float = (if (x <= 480) 1 else -1) * (78 - 150 * u) * .12f
                val pulse: Double =
                    .5 + .5 * Math.cos(time * 2.7 - i * 1.67 + .55 * Math.sin(time + i))
                val power: Float = if (animate) (.36 + .64 * pulse).toFloat() else .9f
                c.save()
                c.translate(x, y)
                c.rotate(tilt)
                c.translate(0f, 14f)
                bulb(c, i, power)
                c.restore()
                i++
            }
        }
        if (animate) postInvalidateDelayed(65)
    }

    public override fun onWindowFocusChanged(focus: Boolean) {
        super.onWindowFocusChanged(focus)
        invalidate()
    }

    companion object {
        @JvmField internal val KEY: String = "christmas_lights"

        private val COLORS: IntArray =
            intArrayOf(
                0xffff414b.toInt(),
                0xffffc53c.toInt(),
                0xff38df75.toInt(),
                0xff469fff.toInt(),
            )
    }
}
