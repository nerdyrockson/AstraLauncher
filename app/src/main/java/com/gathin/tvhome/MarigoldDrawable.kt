package com.gathin.tvhome

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.animation.DecelerateInterpolator
import java.util.Random

/**
 * A marigold (genda phool) seen from the front: four rings of ruffled petals, deep saffron outside
 * to golden inside, around a dark centre. Petal shapes and colours come from a fixed seed and are
 * built once. Light comes from the top left and stays there while the flower turns, and each ring
 * shades the base of the one behind it. {@link #turn()} rotates the flower a further 60 degrees;
 * the inner rings turn slightly more than the outer ones. Drawn in a 24 x 24 unit box scaled into
 * the bounds.
 */
public final class MarigoldDrawable : Drawable {

    private val density: Float

    private val petals: Array<Array<Path>> =
        arrayOfNulls<Array<Path>>(COUNT.size) as Array<Array<Path>>

    private val angles: Array<FloatArray> =
        arrayOfNulls<FloatArray>(COUNT.size) as Array<FloatArray>

    private val colors: Array<IntArray> = arrayOfNulls<IntArray>(COUNT.size) as Array<IntArray>

    private val edges: Array<IntArray> = arrayOfNulls<IntArray>(COUNT.size) as Array<IntArray>

    private val shadowR: FloatArray = FloatArray(COUNT.size)

    private val shadowPaints: Array<Paint> = arrayOfNulls<Paint>(COUNT.size) as Array<Paint>

    private val core: Path = Path()

    private val seeds: FloatArray = FloatArray(18)

    private val fill: Paint
    private val edge: Paint
    private val coreFill: Paint
    private val coreEdge: Paint
    private val seedPaint: Paint

    private val paints: Array<Paint>

    private val animator: ValueAnimator

    private var rotation: Double = 0.0
    private var from: Double = 0.0
    private var target: Double = 0.0

    private var reduced: Boolean = false

    private var alpha: Int = 255

    public constructor(density: Float) {
        this.density = density
        val rnd: Random = Random(0x6E7DAL)
        run {
            var i: Int = 0
            while (i < COUNT.size) {
                buildRing(i, rnd)
                i++
            }
        }
        buildCore(rnd)

        fill = Paint(Paint.ANTI_ALIAS_FLAG)
        edge = Paint(Paint.ANTI_ALIAS_FLAG)
        edge.setStyle(Paint.Style.STROKE)
        edge.setStrokeWidth(0.3f)
        edge.setStrokeJoin(Paint.Join.ROUND)
        run {
            var i: Int = 0
            while (i < COUNT.size) {
                val inner: Float = if (i + 1 < COUNT.size) RADIUS[i + 1] else CORE_R
                val sr: Float = inner + 0.6f * (RADIUS[i] - inner)
                val q: Float = inner / sr
                shadowR[i] = sr
                val p: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
                p.setShader(
                    RadialGradient(
                        C + SHADOW_DX,
                        C + SHADOW_DY,
                        sr,
                        intArrayOf(0x805A1E00.toInt(), 0x805A1E00.toInt(), 0x665A1E00, 0x005A1E00),
                        floatArrayOf(0f, q * 0.9f, q, 1f),
                        Shader.TileMode.CLAMP,
                    )
                )
                shadowPaints[i] = p
                i++
            }
        }
        coreFill = Paint(Paint.ANTI_ALIAS_FLAG)
        coreFill.setShader(
            RadialGradient(
                C - 0.7f,
                C - 0.7f,
                3.6f,
                intArrayOf(0xFFE0821A.toInt(), 0xFFB04E08.toInt(), 0xFF7A3004.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        )
        coreEdge = Paint(Paint.ANTI_ALIAS_FLAG)
        coreEdge.setStyle(Paint.Style.STROKE)
        coreEdge.setStrokeWidth(0.3f)
        coreEdge.setStrokeJoin(Paint.Join.ROUND)
        coreEdge.setColor(0xFF5C2403.toInt())
        seedPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        seedPaint.setColor(0xFFFFB84A.toInt())

        paints = arrayOfNulls<Paint>(COUNT.size + 5) as Array<Paint>
        System.arraycopy(shadowPaints, 0, paints, 0, COUNT.size)
        paints[COUNT.size] = fill
        paints[COUNT.size + 1] = edge
        paints[COUNT.size + 2] = coreFill
        paints[COUNT.size + 3] = coreEdge
        paints[COUNT.size + 4] = seedPaint

        animator = ValueAnimator.ofFloat(0f, 1f)
        animator.setDuration(TURN_MS)
        animator.setInterpolator(DecelerateInterpolator(1.6f))
        animator.addUpdateListener({ a ->
            run {
                rotation = from + (target - from) * a.getAnimatedValue() as Float
                invalidateSelf()
            }
        })
    }

    /** Turns the flower a further 60 degrees, easing to a stop. Repeated calls add up smoothly. */
    public fun turn() {
        if (reduced) return
        from = rotation
        target += 60.0
        animator.cancel()
        animator.start()
    }

    /** With reduced motion {@link #turn()} does nothing; a turn in progress jumps to its end. */
    public fun setReducedMotion(reducedMotion: Boolean) {
        reduced = reducedMotion
        if (reduced && animator.isRunning()) animator.end()
    }

    // ---- geometry, built once ----

    private fun buildRing(ring: Int, rnd: Random) {
        val n: Int = COUNT[ring]
        petals[ring] = arrayOfNulls<Path>(n) as Array<Path>
        angles[ring] = FloatArray(n)
        colors[ring] = IntArray(n)
        edges[ring] = IntArray(n)
        val offset: Float = ring * (180f / n) + (rnd.nextFloat() - 0.5f) * 8f
        val edgeDepth: Float = if (ring == 0) 0.55f else 0.45f
        run {
            var j: Int = 0
            while (j < n) {
                val deg: Float = offset + j * 360f / n + (rnd.nextFloat() - 0.5f) * 10f
                val r: Float = RADIUS[ring] * (0.96f + 0.04f * rnd.nextFloat())
                val hw: Float = (Math.PI / n).toFloat() * (1.18f + 0.15f * rnd.nextFloat())
                val scallops: Int = 3 + rnd.nextInt(2)
                petals[ring][j] =
                    petal(
                        Math.toRadians((deg).toDouble()).toFloat(),
                        hw,
                        r * 0.25f,
                        r,
                        scallops,
                        rnd,
                    )
                angles[ring][j] = deg
                val base: Int = lerp(SHADES[ring][0], SHADES[ring][1], rnd.nextFloat())
                colors[ring][j] = base
                edges[ring][j] = lerp(base, EDGE, edgeDepth)
                j++
            }
        }
    }

    private fun buildCore(rnd: Random) {
        val bumps: Int = 18
        run {
            var k: Int = 0
            while (k <= bumps * 2) {
                val a: Float = (Math.PI * k / bumps).toFloat()
                val r: Float =
                    if ((k % 2 == 1)) CORE_R * (1.0f + 0.06f * rnd.nextFloat()) else CORE_R * 0.84f
                if (k == 0) core.moveTo(px(r, a), py(r, a))
                else if (k % 2 == 1) {
                    val na: Float = (Math.PI * (k + 1) / bumps).toFloat()
                    val nr: Float = CORE_R * 0.84f
                    core.quadTo(px(r, a), py(r, a), px(nr, na), py(nr, na))
                }
                k++
            }
        }
        core.close()
        // tiny florets in a sunflower spiral
        val golden: Double = Math.PI * (3 - Math.sqrt(5.0))
        run {
            var k: Int = 0
            while (k < seeds.size / 2) {
                val r: Float = 0.62f * Math.sqrt(k + 0.5).toFloat()
                val a: Float = (k * golden).toFloat()
                seeds[k * 2] = px(r, a)
                seeds[k * 2 + 1] = py(r, a)
                k++
            }
        }
    }

    // ---- drawing ----

    public override fun draw(c: Canvas) {
        val b: Rect = getBounds()
        if (b.isEmpty()) return
        val s: Float = Math.min(b.width(), b.height()) / BOX
        val save: Int =
            if (alpha < 255)
                c.saveLayerAlpha(
                    (b.left).toFloat(),
                    (b.top).toFloat(),
                    (b.right).toFloat(),
                    (b.bottom).toFloat(),
                    alpha,
                )
            else c.save()
        c.clipRect(b)
        c.translate(b.exactCenterX() - C * s, b.exactCenterY() - C * s)
        c.scale(s, s)

        run {
            var i: Int = 0
            while (i < COUNT.size) {
                val rot: Float = ((rotation * SPIN[i]) % 360.0).toFloat()
                c.save()
                c.rotate(rot, C, C)
                val ring: Array<Path> = petals[i]
                run {
                    var j: Int = 0
                    while (j < ring.size) {
                        val l: Float =
                            Math.cos(Math.toRadians((angles[i][j] + rot - LIGHT_DEG).toDouble()))
                                .toFloat()
                        val base: Int = colors[i][j]
                        fill.setColor(
                            if (l >= 0f) lerp(base, LIT, 0.3f * l)
                            else lerp(base, SHADOWED, -0.24f * l)
                        )
                        c.drawPath(ring[j], fill)
                        edge.setColor(edges[i][j])
                        c.drawPath(ring[j], edge)
                        j++
                    }
                }
                c.restore()
                c.drawCircle(C + SHADOW_DX, C + SHADOW_DY, shadowR[i], shadowPaints[i])
                i++
            }
        }

        c.save()
        c.rotate(((rotation * CORE_SPIN) % 360.0).toFloat(), C, C)
        c.drawPath(core, coreFill)
        c.drawPath(core, coreEdge)
        run {
            var k: Int = 0
            while (k < seeds.size) {
                c.drawCircle(seeds[k], seeds[k + 1], 0.26f, seedPaint)
                k += 2
            }
        }
        c.restore()

        c.restoreToCount(save)
    }

    // ---- helpers ----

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
        private val C: Float = 12f

        private val COUNT: IntArray = intArrayOf(13, 11, 9, 7)

        private val RADIUS: FloatArray = floatArrayOf(11.6f, 9.4f, 7.2f, 5.0f)

        /**
         * How much faster each ring turns than the outer one, so a turn ruffles the flower a
         * little.
         */
        private val SPIN: FloatArray = floatArrayOf(1f, 1.04f, 1.09f, 1.15f)

        private val CORE_SPIN: Float = 1.2f

        private val SHADES: Array<IntArray> =
            arrayOf(
                intArrayOf(0xFFE5600A.toInt(), 0xFFF0800E.toInt()),
                intArrayOf(0xFFF0800E.toInt(), 0xFFF79A16.toInt()),
                intArrayOf(0xFFF9A31B.toInt(), 0xFFFFB524.toInt()),
                intArrayOf(0xFFFFB524.toInt(), 0xFFFFC63E.toInt()),
            )

        private val CORE_R: Float = 2.9f

        /** Direction the light comes from (top left), in degrees with y pointing down. */
        private val LIGHT_DEG: Float = 225f

        private val LIT: Int = 0xFFFFE9A6.toInt()
        private val SHADOWED: Int = 0xFFA43E00.toInt()
        private val EDGE: Int = 0xFF6E2400.toInt()

        /** Shadows fall a little down and right of each ring, away from the light. */
        private val SHADOW_DX: Float = 0.35f
        private val SHADOW_DY: Float = 0.45f

        private val TURN_MS: Long = 900

        /** One petal: narrow at the base, fanning out to a frilled, notched edge. */
        @JvmStatic
        private fun petal(
            a: Float,
            hw: Float,
            r0: Float,
            r: Float,
            scallops: Int,
            rnd: Random,
        ): Path {
            val p: Path = Path()
            val a0: Float = a - hw
            val a1: Float = a + hw
            p.moveTo(px(r0, a - hw * 0.35f), py(r0, a - hw * 0.35f))
            val sideA: Float = a0 - hw * 0.08f
            p.quadTo(
                px(r * 0.62f, sideA),
                py(r * 0.62f, sideA),
                px(r * 0.86f, a0),
                py(r * 0.86f, a0),
            )
            val steps: Int = scallops * 2
            run {
                var k: Int = 1
                while (k < steps) {
                    val ta: Float =
                        a0 + (a1 - a0) * k / steps + (rnd.nextFloat() - 0.5f) * hw * 0.12f
                    val na: Float = a0 + (a1 - a0) * (k + 1) / steps
                    val tr: Float = r * (1.0f + 0.06f * rnd.nextFloat())
                    val nr: Float =
                        if (k + 1 >= steps) r * 0.86f else r * (0.83f + 0.06f * rnd.nextFloat())
                    p.quadTo(px(tr, ta), py(tr, ta), px(nr, na), py(nr, na))
                    k += 2
                }
            }
            val sideB: Float = a1 + hw * 0.08f
            val endA: Float = a + hw * 0.35f
            p.quadTo(px(r * 0.62f, sideB), py(r * 0.62f, sideB), px(r0, endA), py(r0, endA))
            p.close()
            return p
        }

        @JvmStatic
        private fun px(r: Float, a: Float): Float {
            return C + r * Math.cos((a).toDouble()).toFloat()
        }

        @JvmStatic
        private fun py(r: Float, a: Float): Float {
            return C + r * Math.sin((a).toDouble()).toFloat()
        }

        @JvmStatic
        private fun lerp(a: Int, b: Int, t: Float): Int {
            val ar: Int = (a shr 16) and 0xFF
            val ag: Int = (a shr 8) and 0xFF
            val ab: Int = a and 0xFF
            val br: Int = (b shr 16) and 0xFF
            val bg: Int = (b shr 8) and 0xFF
            val bb: Int = b and 0xFF
            return 0xFF000000.toInt() or
                ((ar + (br - ar) * t).toInt() shl 16) or
                ((ag + (bg - ag) * t).toInt() shl 8) or
                (ab + (bb - ab) * t).toInt()
        }
    }
}
