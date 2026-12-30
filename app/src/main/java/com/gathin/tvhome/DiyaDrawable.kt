package com.gathin.tvhome

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.SystemClock
import java.util.Random

/**
 * A clay diya whose flame shows the network: the flame's height follows the signal level (1 to 4),
 * it goes out with a wisp of smoke when the level drops to 0, and relights with a spark when it
 * comes back. Ethernet gets a calm, steady flame. Drawn in a 24 x 24 unit box scaled into the
 * bounds, with a dark outline so it reads on the frosted and on the white (focused) pill. The flame
 * flickers only while started, at about 15 fps; nothing is allocated per frame. The first
 * {@link #setFlame} call applies its level without an animation.
 */
public final class DiyaDrawable : Drawable, FestiveLamp {

    private val density: Float

    private val noise: FloatArray = FloatArray(256)

    private val body: Path = Path()
    private val opening: Path = Path()
    private val rimLip: Path = Path()
    private val sheen: Path = Path()

    private val flame: Path = Path()
    private val core: Path = Path()
    private val smoke: Path = Path()

    private val foot: RectF = RectF(7.2f, 20.0f, 12.4f, 22.4f)

    private val oval: RectF = RectF()

    private val matrix: Matrix = Matrix()

    private val footPaint: Paint
    private val bodyPaint: Paint
    private val warmPaint: Paint
    private val openingPaint: Paint
    private val openingEdge: Paint
    private val dotPaint: Paint
    private val lipPaint: Paint
    private val sheenPaint: Paint

    private val outlinePaint: Paint
    private val wickPaint: Paint
    private val glowPaint: Paint
    private val flamePaint: Paint
    private val edgePaint: Paint
    private val corePaint: Paint
    private val smokePaint: Paint
    private val emberPaint: Paint
    private val sparkPaint: Paint

    private val rayPaint: Paint

    private val paints: Array<Paint>

    private val glowShader: Shader
    private val flameShader: Shader
    private val coreShader: Shader
    private val smokeShader: Shader
    private val sparkShader: Shader

    private var level: Int = 4

    private var primed: Boolean = false

    private var scaleFrom: Float = 1f
    private var scaleTo: Float = 1f

    private var scaleStart: Long = 0L

    private var phase: Int = IDLE

    private var phaseStart: Long = 0L

    private var outFrom: Float = 0.0f

    private var running: Boolean = false
    private var steady: Boolean = false
    private var reduced: Boolean = false

    private var alpha: Int = 255

    private val epoch: Long = SystemClock.uptimeMillis()

    private val tick: Runnable =
        object : Runnable {

            public override fun run() {
                val now: Long = SystemClock.uptimeMillis()
                update(now)
                invalidateSelf()
                if (wantsFrames()) scheduleSelf(this, now + FRAME_MS)
            }
        }

    public constructor(density: Float) {
        this.density = density
        val rnd: Random = Random(0xD1A5L)
        run {
            var i: Int = 0
            while (i < noise.size) {
                noise[i] = rnd.nextFloat() * 2f - 1f
                i++
            }
        }
        buildLamp()

        footPaint = fill(0xFF8E3E1E.toInt())
        bodyPaint = fill(0xFFC4612F.toInt())
        bodyPaint.setShader(
            RadialGradient(
                7.5f,
                14.5f,
                13f,
                intArrayOf(
                    0xFFE58C57.toInt(),
                    0xFFC4612F.toInt(),
                    0xFF9A4220.toInt(),
                    0xFF6E2C14.toInt(),
                ),
                floatArrayOf(0f, 0.35f, 0.7f, 1f),
                Shader.TileMode.CLAMP,
            )
        )
        warmPaint = fill(0xFFFFB347.toInt())
        val warm: RadialGradient =
            RadialGradient(
                0f,
                0f,
                1f,
                intArrayOf(0xA6FFB347.toInt(), 0x40FF9A2A, 0x00FF8A1A),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        matrix.setScale(9f, 9f)
        matrix.postTranslate(WICK_X, WICK_Y)
        warm.setLocalMatrix(matrix)
        warmPaint.setShader(warm)
        openingPaint = fill(0xFF4A1E0E.toInt())
        openingPaint.setShader(
            LinearGradient(
                2.6f,
                0f,
                19f,
                0f,
                intArrayOf(0xFF3B170A.toInt(), 0xFF5A2A10.toInt(), 0xFF7A4416.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        )
        openingEdge = stroke(0xFF4A1A0A.toInt(), 0.3f)
        dotPaint = fill(0xFFFFE0A3.toInt())
        lipPaint = stroke(0xFFEE9A68.toInt(), 0.6f)
        sheenPaint = stroke(0x73FFE8D2, 0.75f)
        outlinePaint = stroke(0xFF3D1408.toInt(), 0.7f)
        wickPaint = stroke(0xFF2B140A.toInt(), 0.6f)

        glowPaint = fill(0xFFFFB040.toInt())
        glowShader =
            RadialGradient(
                0f,
                0f,
                1f,
                intArrayOf(0x99FFC45A.toInt(), 0x44FF9A2A, 0x00FF8A1A),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        glowPaint.setShader(glowShader)
        flamePaint = fill(0xFFFF9A2A.toInt())
        flameShader =
            LinearGradient(
                0f,
                0f,
                0f,
                1f,
                intArrayOf(
                    0xFFD9430B.toInt(),
                    0xFFFF7A14.toInt(),
                    0xFFFFA62B.toInt(),
                    0xFFFFB83F.toInt(),
                    0xFFF08A24.toInt(),
                ),
                floatArrayOf(0f, 0.22f, 0.55f, 0.85f, 1f),
                Shader.TileMode.CLAMP,
            )
        flamePaint.setShader(flameShader)
        edgePaint = stroke(0xFFB8400A.toInt(), 0.28f)
        corePaint = fill(0xFFFFF0B8.toInt())
        coreShader =
            LinearGradient(
                0f,
                0f,
                0f,
                1f,
                intArrayOf(
                    0xFFFFD25A.toInt(),
                    0xFFFFF0B8.toInt(),
                    0xFFFFF8E1.toInt(),
                    0xFFFFE9A6.toInt(),
                ),
                floatArrayOf(0f, 0.35f, 0.7f, 1f),
                Shader.TileMode.CLAMP,
            )
        corePaint.setShader(coreShader)

        smokePaint = stroke(0xFFA0A0A0.toInt(), 0.6f)
        smokeShader =
            LinearGradient(
                0f,
                0f,
                0f,
                1f,
                intArrayOf(0x00A0A0A0, 0xB09A9A9A.toInt(), 0xFF8E8E8E.toInt()),
                floatArrayOf(0f, 0.4f, 1f),
                Shader.TileMode.CLAMP,
            )
        smokePaint.setShader(smokeShader)
        emberPaint = fill(0xFFFF5A1A.toInt())
        sparkPaint = fill(0xFFFFF4C8.toInt())
        sparkShader =
            RadialGradient(
                0f,
                0f,
                1f,
                intArrayOf(0xFFFFF4C8.toInt(), 0xCCFFC24A.toInt(), 0x00FF9A20),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        sparkPaint.setShader(sparkShader)
        rayPaint = stroke(0xFFF2A12E.toInt(), 0.35f)

        paints =
            arrayOf<Paint>(
                footPaint,
                bodyPaint,
                warmPaint,
                openingPaint,
                openingEdge,
                dotPaint,
                lipPaint,
                sheenPaint,
                outlinePaint,
                wickPaint,
                glowPaint,
                flamePaint,
                edgePaint,
                corePaint,
                smokePaint,
                emberPaint,
                sparkPaint,
                rayPaint,
            )
    }

    // ---- public API ----

    /** 0 puts the flame out; 1 to 4 is the signal strength, which sets the flame's height. */
    public override fun setFlame(newLevel: Int) {
        val lvl: Int = Math.max(0, Math.min(4, newLevel))
        if (!primed) {
            primed = true
            level = lvl
            snap()
            kick()
            return
        }
        if (lvl == level) return
        val now: Long = SystemClock.uptimeMillis()
        update(now)
        val current: Float = flameScale(now)
        val old: Int = level
        level = lvl
        if (!animates()) {
            snap()
        } else if (lvl == 0) {
            outFrom = current
            phase = OUT
            phaseStart = now
        } else if (old == 0) {
            phase = RELIGHT
            phaseStart = now
            scaleFrom = (LEVEL_SCALE[lvl]).also { scaleTo = it }
            scaleStart = now
        } else {
            scaleFrom = baseScale(now)
            scaleTo = LEVEL_SCALE[lvl]
            scaleStart = now
        }
        kick()
    }

    /** A steady flame (Ethernet) only breathes slowly and does not sway. */
    public override fun setSteady(steady: Boolean) {
        if (this.steady == steady) return
        this.steady = steady
        invalidateSelf()
    }

    /**
     * With reduced motion the flame is still, there is no smoke or spark, and level changes are
     * instant.
     */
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

    private fun wantsFrames(): Boolean {
        return running && isVisible() && ((level > 0 && !reduced) || phase != IDLE)
    }

    private fun kick() {
        unscheduleSelf(tick)
        if (wantsFrames()) scheduleSelf(tick, SystemClock.uptimeMillis() + FRAME_MS)
        invalidateSelf()
    }

    /** Jumps to the end state of whatever is playing. */
    private fun snap() {
        phase = IDLE
        scaleFrom = (LEVEL_SCALE[level]).also { scaleTo = it }
    }

    private fun update(now: Long) {
        if (phase == OUT && now - phaseStart >= OUT_END_MS) phase = IDLE
        else if (phase == RELIGHT && now - phaseStart >= GROW_DELAY_MS + GROW_MS) phase = IDLE
    }

    private fun baseScale(now: Long): Float {
        val p: Float = clamp01((now - scaleStart) / LEVEL_MS.toFloat())
        return scaleFrom + (scaleTo - scaleFrom) * decel(p)
    }

    private fun flameScale(now: Long): Float {
        when (phase) {
            OUT -> {
                val e: Float = (now - phaseStart) / OUT_MS.toFloat()
                return if (e >= 1f) 0f else outFrom * (1f - e * e)
            }

            RELIGHT -> {
                val g: Float = (now - phaseStart - GROW_DELAY_MS) / GROW_MS.toFloat()
                return if (g <= 0f) 0f else baseScale(now) * backOut(Math.min(1f, g))
            }

            else -> {
                return if (level == 0) 0f else baseScale(now)
            }
        }
    }

    private fun flameBright(now: Long): Float {
        if (phase != OUT) return 1f
        val e: Float = clamp01((now - phaseStart) / OUT_MS.toFloat())
        return 1f - e * Math.sqrt((e).toDouble()).toFloat()
    }

    // ---- drawing ----

    public override fun draw(c: Canvas) {
        val b: Rect = getBounds()
        if (b.isEmpty()) return
        val now: Long = SystemClock.uptimeMillis()
        update(now)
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
        c.translate(b.exactCenterX() - 12f * s, b.exactCenterY() - 12f * s)
        c.scale(s, s)

        val scale: Float = flameScale(now)
        val bright: Float = flameBright(now)
        var hMul: Float = 1f
        var wMul: Float = 1f
        var sway: Float = 0f
        if (running && !reduced && isVisible()) {
            val t: Float = (now - epoch) / 1000f
            if (steady) {
                val breath: Float = sin(t / 4.2f)
                hMul = 1f + 0.035f * breath
                wMul = 1f + 0.02f * breath
            } else {
                hMul =
                    1f +
                        0.055f * sin(0.83f * t) +
                        0.035f * sin(1.71f * t + 0.21f) +
                        0.025f * sin(2.63f * t + 0.33f) +
                        0.03f * noise(t * 1.9f)
                wMul = 1f + 0.045f * sin(1.37f * t + 0.14f) + 0.03f * noise(t * 2.2f + 31f)
                sway =
                    0.45f * sin(0.47f * t + 0.1f) +
                        0.28f * sin(1.13f * t + 0.38f) +
                        0.2f * noise(t * 1.3f + 17f)
            }
        }
        val h: Float = FLAME_H * scale * hMul
        val w: Float = FLAME_W * Math.min(1f, scale * 2.2f) * (0.5f + 0.5f * scale) * wMul
        val lean: Float = sway * scale
        val vis: Float = scale * bright

        if (vis > 0.01f) {
            val cx: Float = WICK_X + lean * 0.4f
            val cy: Float = WICK_Y - h * 0.45f
            val rx: Float = 2.6f + 3.4f * scale
            val ry: Float = rx * 1.2f
            matrix.setScale(rx, ry)
            matrix.postTranslate(cx, cy)
            glowShader.setLocalMatrix(matrix)
            glowPaint.setAlpha((255 * bright * (0.5f + 0.5f * scale)).toInt())
            oval.set(cx - rx, cy - ry, cx + rx, cy + ry)
            c.drawOval(oval, glowPaint)
        }

        drawLamp(c, vis)

        if (phase == OUT) drawSmoke(c, now)
        if (phase == RELIGHT) drawSpark(c, now)

        if (h > 0.15f && bright > 0.01f) {
            val by: Float = WICK_Y + 0.2f
            teardrop(flame, WICK_X, by, h, w, lean)
            matrix.setScale(1f, h)
            matrix.postTranslate(0f, by - h)
            flameShader.setLocalMatrix(matrix)
            flamePaint.setAlpha((255 * bright).toInt())
            c.drawPath(flame, flamePaint)
            edgePaint.setAlpha((150 * bright).toInt())
            c.drawPath(flame, edgePaint)

            val cby: Float = WICK_Y - h * 0.06f
            val ch: Float = h * 0.58f
            val cw: Float = w * 0.5f
            teardrop(core, WICK_X + lean * 0.05f, cby, ch, cw, lean * 0.55f)
            matrix.setScale(1f, ch)
            matrix.postTranslate(0f, cby - ch)
            coreShader.setLocalMatrix(matrix)
            corePaint.setAlpha((255 * bright * bright).toInt())
            c.drawPath(core, corePaint)
        }
        c.restoreToCount(save)
    }

    private fun drawLamp(c: Canvas, warmth: Float) {
        c.drawOval(foot, footPaint)
        c.drawOval(foot, outlinePaint)
        c.drawPath(body, bodyPaint)
        if (warmth > 0.01f) {
            warmPaint.setAlpha((190 * warmth).toInt())
            c.drawPath(body, warmPaint)
        }
        c.drawPath(opening, openingPaint)
        if (warmth > 0.01f) {
            warmPaint.setAlpha((255 * warmth).toInt())
            c.drawPath(opening, warmPaint)
        }
        c.drawPath(opening, openingEdge)
        run {
            var i: Int = 0
            while (i < DOTS.size) {
                c.drawCircle(DOTS[i], DOTS[i + 1], 0.42f, dotPaint)
                i += 2
            }
        }
        c.drawPath(rimLip, lipPaint)
        c.drawPath(sheen, sheenPaint)
        c.drawPath(body, outlinePaint)
        c.drawLine(WICK_X - 0.9f, WICK_Y + 0.7f, WICK_X, WICK_Y, wickPaint)
    }

    private fun drawSmoke(c: Canvas, now: Long) {
        val since: Long = now - phaseStart
        // the wick glows for a moment after the flame dies
        val ember: Float = 1f - since / (SMOKE_DELAY_MS + SMOKE_MS * 0.6f).toFloat()
        if (ember > 0f) {
            emberPaint.setAlpha((255 * ember).toInt())
            c.drawCircle(WICK_X, WICK_Y, 0.5f, emberPaint)
        }
        if (reduced) return
        val sp: Float = (since - SMOKE_DELAY_MS) / SMOKE_MS.toFloat()
        if (sp <= 0f || sp >= 1f) return
        val head: Float = 10.5f * decel(sp)
        val tp: Float = (sp - 0.3f) / 0.7f
        val tail: Float = if (tp <= 0f) 0f else Math.min(head - 0.6f, 8.5f * tp * tp)
        if (head - tail < 0.3f) return
        smoke.reset()
        run {
            var i: Int = 0
            while (i < SMOKE_POINTS) {
                val d: Float = tail + (head - tail) * i / (SMOKE_POINTS - 1)
                val curl: Float =
                    (0.2f + 0.17f * d) * Math.sin((d * 0.9f - sp * 5.5f).toDouble()).toFloat()
                val x: Float = WICK_X - 0.28f * d + curl
                val y: Float = WICK_Y - 0.3f - d
                if (i == 0) smoke.moveTo(x, y) else smoke.lineTo(x, y)

                i++
            }
        }
        val top: Float = WICK_Y - 0.3f - head
        matrix.setScale(1f, head - tail)
        matrix.postTranslate(0f, top)
        smokeShader.setLocalMatrix(matrix)
        smokePaint.setStrokeWidth(0.55f + 0.35f * sp)
        smokePaint.setAlpha((230 * (1f - sp)).toInt())
        c.drawPath(smoke, smokePaint)
    }

    private fun drawSpark(c: Canvas, now: Long) {
        val k: Float = (now - phaseStart) / SPARK_MS.toFloat()
        if (k >= 1.5f) return
        val r: Float = 0.5f + 2.8f * decel(Math.min(1f, k))
        val a: Float = if (k < 0.25f) k / 0.25f else 1f - (k - 0.25f) / 1.25f
        val cx: Float = WICK_X
        val cy: Float = WICK_Y - 0.5f
        matrix.setScale(r, r)
        matrix.postTranslate(cx, cy)
        sparkShader.setLocalMatrix(matrix)
        sparkPaint.setAlpha((255 * a).toInt())
        c.drawCircle(cx, cy, r, sparkPaint)
        rayPaint.setAlpha((255 * a).toInt())
        run {
            var i: Int = 0
            while (i < 4) {
                val ang: Double = Math.toRadians((45 + 90 * i + 30 * k).toDouble())
                val cs: Float = Math.cos(ang).toFloat()
                val sn: Float = Math.sin(ang).toFloat()
                c.drawLine(
                    cx + cs * r * 0.55f,
                    cy + sn * r * 0.55f,
                    cx + cs * r * 1.15f,
                    cy + sn * r * 1.15f,
                    rayPaint,
                )
                i++
            }
        }
    }

    private fun buildLamp() {
        body.moveTo(1.6f, 14.2f)
        body.cubicTo(1.8f, 18.6f, 5.4f, 21.0f, 9.6f, 21.0f)
        body.cubicTo(13.2f, 21.0f, 15.6f, 19.4f, 16.8f, 16.6f)
        body.cubicTo(17.6f, 15.0f, 18.6f, 13.6f, 20.2f, 12.4f)
        body.quadTo(20.5f, 12.0f, 19.9f, 11.9f)
        body.cubicTo(18.2f, 12.1f, 16.8f, 12.6f, 15.4f, 13.0f)
        body.cubicTo(12.0f, 11.6f, 5.0f, 11.8f, 1.6f, 14.2f)
        body.close()

        opening.moveTo(2.6f, 14.2f)
        opening.cubicTo(5.6f, 12.6f, 11.8f, 12.5f, 15.2f, 13.4f)
        opening.cubicTo(16.6f, 13.0f, 17.8f, 12.7f, 19.2f, 12.4f)
        opening.cubicTo(17.6f, 13.4f, 16.6f, 14.0f, 15.4f, 14.6f)
        opening.cubicTo(11.6f, 16.4f, 5.0f, 16.2f, 2.6f, 14.2f)
        opening.close()

        rimLip.moveTo(2.7f, 14.65f)
        rimLip.cubicTo(5.1f, 16.65f, 11.6f, 16.85f, 15.5f, 15.0f)
        rimLip.cubicTo(16.7f, 14.4f, 17.7f, 13.8f, 19.4f, 12.75f)

        sheen.moveTo(3.2f, 15.4f)
        sheen.quadTo(4.0f, 18.4f, 6.9f, 19.7f)
    }

    // ---- helpers ----

    private fun noise(x: Float): Float {
        val i: Int = Math.floor((x).toDouble()).toInt()
        val f: Float = x - i
        val s: Float = f * f * (3f - 2f * f)
        val a: Float = noise[i and 255]
        val b: Float = noise[(i + 1) and 255]
        return a + (b - a) * s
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

        private val LEVEL_MS: Long = 300
        private val OUT_MS: Long = 350
        private val SMOKE_DELAY_MS: Long = 260
        private val SMOKE_MS: Long = 900

        private val OUT_END_MS: Long = Math.max(OUT_MS, SMOKE_DELAY_MS + SMOKE_MS)

        private val SPARK_MS: Long = 200
        private val GROW_DELAY_MS: Long = 110
        private val GROW_MS: Long = 500

        private val IDLE: Int = 0
        private val OUT: Int = 1
        private val RELIGHT: Int = 2

        /** Flame size for each level; index 0 is out. */
        private val LEVEL_SCALE: FloatArray = floatArrayOf(0f, 0.46f, 0.64f, 0.82f, 1f)

        /** Where the flame stands: the wick at the tip of the spout. */
        private val WICK_X: Float = 18.5f
        private val WICK_Y: Float = 12.1f

        /** Full flame height and half width, in box units. */
        private val FLAME_H: Float = 10f
        private val FLAME_W: Float = 2f

        private val SMOKE_POINTS: Int = 16

        /** Painted dots on the bowl, x/y pairs. */
        private val DOTS: FloatArray =
            floatArrayOf(5.0f, 17.6f, 7.4f, 18.5f, 9.9f, 18.8f, 12.4f, 18.4f, 14.6f, 17.3f)

        /**
         * A candle-flame teardrop standing on (bx, by): round bulb low down, pointed tip leaning by
         * {@code lean}.
         */
        @JvmStatic
        private fun teardrop(p: Path, bx: Float, by: Float, h: Float, w: Float, lean: Float) {
            val tx: Float = bx + lean
            val ty: Float = by - h
            val ml: Float = lean * 0.35f
            val wy: Float = by - Math.max(w * 1.1f, h * 0.24f)
            val up: Float = (wy - ty) * 0.35f
            val down: Float = (by - wy) * 0.55f
            p.reset()
            p.moveTo(tx, ty)
            p.cubicTo(tx + w * 0.25f, ty + h * 0.3f, bx + ml + w, wy - up, bx + w, wy)
            p.cubicTo(bx + w, wy + down, bx + w * 0.55f, by, bx, by)
            p.cubicTo(bx - w * 0.55f, by, bx - w, wy + down, bx - w, wy)
            p.cubicTo(bx + ml - w, wy - up, tx - w * 0.25f, ty + h * 0.3f, tx, ty)
            p.close()
        }

        /** sin of a phase given in turns. */
        @JvmStatic
        private fun sin(turns: Float): Float {
            return Math.sin(turns * 2.0 * Math.PI).toFloat()
        }

        @JvmStatic
        private fun clamp01(v: Float): Float {
            return if (v < 0f) 0f else (if (v > 1f) 1f else v)
        }

        @JvmStatic
        private fun decel(p: Float): Float {
            val q: Float = 1f - p
            return 1f - q * q
        }

        @JvmStatic
        private fun backOut(x: Float): Float {
            val s: Float = 1.4f
            val q: Float = x - 1f
            return 1f + (s + 1f) * q * q * q + s * q * q
        }

        @JvmStatic
        private fun fill(color: Int): Paint {
            val p: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
            p.setColor(color)
            return p
        }

        @JvmStatic
        private fun stroke(color: Int, width: Float): Paint {
            val p: Paint = fill(color)
            p.setStyle(Paint.Style.STROKE)
            p.setStrokeWidth(width)
            p.setStrokeCap(Paint.Cap.ROUND)
            p.setStrokeJoin(Paint.Join.ROUND)
            return p
        }
    }
}
