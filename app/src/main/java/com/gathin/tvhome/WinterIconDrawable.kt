package com.gathin.tvhome

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator

/**
 * The Settings pill's icon for the winter skins: a Christmas tree (three tiers, a trunk, a gold
 * star and a few baubles) that sways on its trunk when focused, or for New Year a gold star that
 * turns a fifth of a turn and sparkles. Drawn in a 24 x 24 unit box with dark outlines, so it reads
 * on the frosted and on the white (focused) pill. The motion plays once per {@link #nudge()};
 * reduced motion leaves it still.
 */
public final class WinterIconDrawable : Drawable {

    private val kind: Int

    private val density: Float

    private val tree: Path = Path()
    private val star: Path = Path()
    private val bigStar: Path = Path()

    private val treePaint: Paint
    private val trunkPaint: Paint
    private val starPaint: Paint
    private val edgePaint: Paint
    private val baublePaint: Paint
    private val sparklePaint: Paint

    private val paints: Array<Paint>

    private val animator: ValueAnimator

    private var t: Float = -1f

    private var reduced: Boolean = false

    private var alpha: Int = 255

    public constructor(density: Float, kind: Int) {
        this.kind = kind
        this.density = density
        // three tiers, each a triangle with a slightly curved hem, overlapping into one outline
        tierInto(tree, 12f, 3.6f, 4.2f, 10.2f)
        tierInto(tree, 12f, 6.4f, 5.8f, 14.6f)
        tierInto(tree, 12f, 9.6f, 7.6f, 19.4f)
        starInto(star, 12f, 3.4f, 2.6f, 1.1f)
        starInto(bigStar, 12f, 12.4f, 9.6f, 4.0f)

        treePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        treePaint.setShader(
            LinearGradient(
                4f,
                0f,
                20f,
                0f,
                intArrayOf(0xFF3FAE5A.toInt(), 0xFF23853F.toInt(), 0xFF16602C.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        )
        trunkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        trunkPaint.setColor(0xFF7A4A26.toInt())
        starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        starPaint.setShader(
            LinearGradient(
                0f,
                2f,
                0f,
                22f,
                intArrayOf(0xFFFFE28A.toInt(), GOLD, 0xFFE89A12.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        )
        edgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        edgePaint.setStyle(Paint.Style.STROKE)
        edgePaint.setStrokeWidth(0.7f)
        edgePaint.setStrokeJoin(Paint.Join.ROUND)
        edgePaint.setColor(OUTLINE)
        baublePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        sparklePaint.setStyle(Paint.Style.STROKE)
        sparklePaint.setStrokeCap(Paint.Cap.ROUND)
        sparklePaint.setStrokeWidth(0.8f)
        sparklePaint.setColor(0xFFFFF4C8.toInt())
        paints =
            arrayOf<Paint>(treePaint, trunkPaint, starPaint, edgePaint, baublePaint, sparklePaint)

        animator = ValueAnimator.ofFloat(0f, 1f)
        animator.setDuration(if (kind == TREE) TREE_MS else STAR_MS)
        animator.setInterpolator(LinearInterpolator())
        animator.addUpdateListener({ a ->
            run {
                t = a.getAnimatedValue() as Float
                invalidateSelf()
            }
        })
        animator.addListener(
            object : AnimatorListenerAdapter() {

                public override fun onAnimationEnd(a: Animator) {
                    t = -1f
                    invalidateSelf()
                }
            }
        )
    }

    /** The focus motion: the tree sways on its trunk and settles; the star turns and sparkles. */
    public fun nudge() {
        if (reduced) return
        animator.cancel()
        animator.start()
    }

    /** With reduced motion {@link #nudge()} does nothing and a motion in progress stops at rest. */
    public fun setReducedMotion(reducedMotion: Boolean) {
        reduced = reducedMotion
        if (reduced && animator.isRunning()) animator.cancel()
    }

    public override fun draw(c: Canvas) {
        val b: Rect = getBounds()
        if (b.isEmpty()) return
        val save: Int = c.save()
        c.translate((b.left).toFloat(), (b.top).toFloat())
        c.scale(b.width() / BOX, b.height() / BOX)
        for (p: Paint in paints) p.setAlpha(alpha)
        if (kind == TREE) drawTree(c) else drawStar(c)
        c.restoreToCount(save)
    }

    private fun drawTree(c: Canvas) {
        var sway: Float = 0f
        var glow: Float = 0f
        if (t >= 0f) {
            // a damped sway of about 7 degrees about the foot of the trunk; the star brightens and
            // fades
            sway = 7f * (Math.sin(t * 2 * Math.PI * 2) * Math.exp(-3.2 * t)).toFloat()
            glow = Math.sin(t * Math.PI).toFloat()
        }
        c.drawRect(10.6f, 19f, 13.4f, 22.4f, trunkPaint)
        c.drawRect(10.6f, 19f, 13.4f, 22.4f, edgePaint)
        c.save()
        c.rotate(sway, 12f, 22.4f)
        c.drawPath(tree, treePaint)
        c.drawPath(tree, edgePaint)
        run {
            var i: Int = 0
            while (i < BAUBLE_COLORS.size) {
                baublePaint.setColor(BAUBLE_COLORS[i])
                baublePaint.setAlpha(alpha)
                c.drawCircle(BAUBLES[2 * i], BAUBLES[2 * i + 1], 0.95f, baublePaint)
                i++
            }
        }
        if (glow > 0f) drawSparkle(c, 12f, 3.4f, 3.4f + 1.6f * glow, glow)
        c.drawPath(star, starPaint)
        c.drawPath(star, edgePaint)
        c.restore()
    }

    private fun drawStar(c: Canvas) {
        var turn: Float = 0f
        var glow: Float = 0f
        if (t >= 0f) {
            val e: Float = 1f - (1f - t) * (1f - t) * (1f - t)
            // ease out
            turn = 72f * e
            glow = Math.sin(t * Math.PI).toFloat()
        }
        if (glow > 0f) drawSparkle(c, 12f, 12.4f, 10.4f + 1.2f * glow, glow)
        c.save()
        c.rotate(turn, 12f, 12.4f)
        c.drawPath(bigStar, starPaint)
        c.drawPath(bigStar, edgePaint)
        c.restore()
    }

    /** Four short rays around a point, between the star's points. */
    private fun drawSparkle(c: Canvas, cx: Float, cy: Float, r: Float, strength: Float) {
        sparklePaint.setAlpha((alpha * strength).toInt())
        run {
            var k: Int = 0
            while (k < 4) {
                val a: Double = Math.PI / 4 + k * Math.PI / 2
                val dx: Float = Math.cos(a).toFloat()
                val dy: Float = Math.sin(a).toFloat()
                c.drawLine(
                    cx + dx * r * 0.7f,
                    cy + dy * r * 0.7f,
                    cx + dx * r,
                    cy + dy * r,
                    sparklePaint,
                )
                k++
            }
        }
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
        @JvmField internal val TREE: Int = 0
        @JvmField internal val STAR: Int = 1

        private val BOX: Float = 24f

        private val TREE_MS: Long = 900
        private val STAR_MS: Long = 650

        private val GOLD: Int = 0xFFFFC53D.toInt()
        private val OUTLINE: Int = 0xFF1C1F24.toInt()

        /** Bauble x/y pairs and colours on the tree. */
        private val BAUBLES: FloatArray =
            floatArrayOf(9.6f, 9.6f, 14.2f, 12.6f, 8.4f, 15.6f, 12.6f, 17.2f, 16.2f, 17.4f)

        private val BAUBLE_COLORS: IntArray =
            intArrayOf(
                0xFFFF4040.toInt(),
                0xFF4DA3FF.toInt(),
                0xFFFFC53D.toInt(),
                0xFFFF4040.toInt(),
                0xFFE8EEF7.toInt(),
            )

        /**
         * A tier: apex at (cx, top), hem at y {@code bottom}, half width {@code half}, the hem
         * bowing down a little.
         */
        @JvmStatic
        private fun tierInto(p: Path, cx: Float, top: Float, half: Float, bottom: Float) {
            val tier: Path = Path()
            tier.moveTo(cx, top)
            tier.lineTo(cx + half, bottom)
            tier.quadTo(cx, bottom + 1.2f, cx - half, bottom)
            tier.close()
            p.op(tier, Path.Op.UNION)
        }

        /** A five-point star centred on (cx, cy), one point up. */
        @JvmStatic
        private fun starInto(p: Path, cx: Float, cy: Float, outer: Float, inner: Float) {
            run {
                var k: Int = 0
                while (k < 10) {
                    val a: Double = -Math.PI / 2 + k * Math.PI / 5
                    val r: Float = if ((k % 2 == 0)) outer else inner
                    val x: Float = cx + r * Math.cos(a).toFloat()
                    val y: Float = cy + r * Math.sin(a).toFloat()
                    if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    k++
                }
            }
            p.close()
        }
    }
}
