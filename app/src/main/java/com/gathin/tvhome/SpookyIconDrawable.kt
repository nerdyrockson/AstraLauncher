package com.gathin.tvhome

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator

/**
 * A Halloween pill icon from a picture (Microsoft's Fluent Emoji 3D, MIT): a bat for Inputs that
 * flaps its wings twice when focused, or a ghost for Settings that drifts up and settles. The
 * motion is a short scale or offset of the same picture, played once per {@link #nudge()}; reduced
 * motion leaves it still.
 */
public final class SpookyIconDrawable : Drawable {

    private val kind: Int

    private val density: Float

    private val bitmap: Bitmap

    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val dst: Rect = Rect()

    private val animator: ValueAnimator

    private var t: Float = -1f

    private var reduced: Boolean = false

    private var alpha: Int = 255

    public constructor(res: Resources, density: Float, kind: Int) {
        this.kind = kind
        this.density = density
        bitmap =
            BitmapFactory.decodeResource(
                res,
                if (kind == BAT) R.drawable.halloween_bat else R.drawable.halloween_ghost,
            )
        animator = ValueAnimator.ofFloat(0f, 1f)
        animator.setDuration(if (kind == BAT) BAT_MS else GHOST_MS)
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

    /** The focus motion: two wing beats for the bat, a float up and back for the ghost. */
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

    public override fun draw(canvas: Canvas) {
        val b: Rect = getBounds()
        var sx: Float = 1f
        var sy: Float = 1f
        var dy: Float = 0f
        var rot: Float = 0f
        if (t >= 0f) {
            if (kind == BAT) {
                // two beats: the wings fold (the picture squeezes vertically) and open again
                val beat: Float = Math.sin(t * 2 * Math.PI * 2).toFloat()
                sy = 1f - 0.28f * Math.abs(beat)
                sx = 1f + 0.06f * Math.abs(beat)
                dy = -1.5f * density * Math.sin(t * Math.PI).toFloat()
            } else {
                // drifts up about 3 dp, tilting slightly, then sinks back
                val up: Float = Math.sin(t * Math.PI).toFloat()
                dy = -3f * density * up
                rot = 6f * Math.sin(t * 2 * Math.PI).toFloat() * (1f - t)
            }
        }
        val save: Int = canvas.save()
        canvas.translate(b.exactCenterX(), b.exactCenterY() + dy)
        canvas.rotate(rot)
        canvas.scale(sx, sy)
        val hw: Int = b.width() / 2
        val hh: Int = b.height() / 2
        dst.set(-hw, -hh, b.width() - hw, b.height() - hh)
        paint.setAlpha(alpha)
        canvas.drawBitmap(bitmap, null, dst, paint)
        canvas.restoreToCount(save)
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
        @JvmField internal val BAT: Int = 0
        @JvmField internal val GHOST: Int = 1

        private val BOX_DP: Float = 24f

        private val BAT_MS: Long = 520
        private val GHOST_MS: Long = 900
    }
}
