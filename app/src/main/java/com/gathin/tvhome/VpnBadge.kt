package com.gathin.tvhome

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.style.ReplacementSpan

/**
 * The green "VPN" capsule drawn inside the network pill while a VPN is up: a lock and the word VPN,
 * dark on green, so it reads on both the frosted and the focused (white) pill. With a VPN app
 * configured and no VPN up, the same capsule turns red, without the lock, so a dropped VPN is
 * noticed.
 */
final internal class VpnBadge : ReplacementSpan {

    private val lock: Drawable?

    private val density: Float

    private val fill: Int
    private val ink: Int

    private val rect: RectF = RectF()

    /** @param lock the lock icon for the "up" badge, or null for the red "off" badge */
    internal constructor(lock: Drawable?, density: Float) {
        this.fill = if (lock != null) GREEN else RED
        this.ink = if (lock != null) INK else INK_OFF
        this.lock = if (lock != null) lock.mutate() else null
        if (this.lock != null) this.lock.setTint(ink)
        this.density = density
    }

    private fun textSize(p: Paint): Float {
        return p.getTextSize() * 0.78f
    }

    private fun lockSize(p: Paint): Float {
        return if (lock != null) p.getTextSize() * 0.8f else 0f
    }

    private fun lockGap(): Float {
        return if (lock != null) 4 * density else 2 * density
    }

    public override fun getSize(
        paint: Paint,
        text: CharSequence,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?,
    ): Int {
        val old: Float = paint.getTextSize()
        paint.setTextSize(textSize(paint))
        val w: Float = paint.measureText(text, start, end)
        paint.setTextSize(old)
        // margin + left pad + lock + gap + text + right pad
        return (8 * density + 7 * density + lockSize(paint) + lockGap() + w + 9 * density).toInt()
    }

    public override fun draw(
        c: Canvas,
        text: CharSequence,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint,
    ) {
        val base: Float = paint.getTextSize()
        val lockPx: Float = lockSize(paint)
        val h: Float = base * 1.3f
        val cy: Float = (top + bottom) / 2f
        val left: Float = x + 8 * density
        val right: Float = x + getSize(paint, text, start, end, null)
        rect.set(left, cy - h / 2f, right, cy + h / 2f)

        val oldColor: Int = paint.getColor()
        paint.setColor(fill)
        c.drawRoundRect(rect, h / 2f, h / 2f, paint)

        val lx: Int = (left + 7 * density).toInt()
        if (lock != null) {
            lock.setBounds(
                lx,
                (cy - lockPx / 2f).toInt(),
                (lx + lockPx).toInt(),
                (cy + lockPx / 2f).toInt(),
            )
            lock.draw(c)
        }

        paint.setColor(ink)
        paint.setTextSize(textSize(paint))
        val fm: Paint.FontMetrics = paint.getFontMetrics()
        val ty: Float = cy - (fm.ascent + fm.descent) / 2f
        c.drawText(text, start, end, lx + lockPx + lockGap(), ty, paint)
        paint.setTextSize(base)
        paint.setColor(oldColor)
    }

    companion object {
        @JvmField internal val GREEN: Int = 0xFF30D158.toInt()

        @JvmField internal val INK: Int = 0xFF06290F.toInt()

        @JvmField internal val RED: Int = 0xFFFF453A.toInt()

        @JvmField internal val INK_OFF: Int = 0xFFFFFFFF.toInt()

        /** vpn_pill: what the VPN pill shows, from {@link #pillState}. */
        @JvmField internal val PILL_HIDDEN: Int = 0
        @JvmField internal val PILL_UP: Int = 1
        @JvmField internal val PILL_OFF: Int = 2

        /**
         * vpn_pill: green while any VPN is up, red "VPN off" while none is but the configured VPN
         * app is installed (so a dropped VPN is noticed), hidden while neither is true: no pill on
         * a TV without a VPN.
         */
        @JvmStatic
        internal fun pillState(vpnUp: Boolean, vpnAppInstalled: Boolean): Int {
            return if (vpnUp) PILL_UP else if (vpnAppInstalled) PILL_OFF else PILL_HIDDEN
        }

        /** icon_only_vpn: the closed lock while a VPN is up, the open lock while none is. */
        @JvmStatic
        internal fun iconOnlyLock(up: Boolean): Int {
            return if (up) R.drawable.ic_lock else R.drawable.ic_lock_open
        }

        /**
         * vpn_pill: the pill's background. At rest it is dark glass outlined in the state colour
         * and only the focused state is filled solid with a white ring — a solid pill at rest read
         * as already selected, so OK pressed on a tile was taken for a press on the pill.
         */
        @JvmStatic
        internal fun pillBackground(up: Boolean, density: Float): StateListDrawable {
            val bg: StateListDrawable = StateListDrawable()
            val focused: GradientDrawable = pillShape(up, density)
            focused.setStroke(Math.round(3 * density), 0xFFFFFFFF.toInt())
            bg.addState(intArrayOf(android.R.attr.state_focused), focused)
            // Dark glass, so the state colour reads over a bright wallpaper as well as a dark one.
            val rest: GradientDrawable =
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0xA6000000.toInt(), 0x8C000000.toInt()),
                )
            rest.setCornerRadius(21 * density)
            rest.setStroke(Math.round(2 * density), if (up) GREEN else RED)
            bg.addState(IntArray(0), rest)
            return bg
        }

        /**
         * vpn_pill: the pill's text and icon colour. At rest the pill is an outline, so the ink is
         * the state colour; on the solid focused fill it is the contrasting ink.
         */
        @JvmStatic
        internal fun pillInkColor(up: Boolean, focused: Boolean): Int {
            if (up) return if (focused) INK else GREEN
            return if (focused) INK_OFF else RED
        }

        @JvmStatic
        private fun pillShape(up: Boolean, density: Float): GradientDrawable {
            val shape: GradientDrawable = GradientDrawable()
            shape.setColor(if (up) GREEN else RED)
            shape.setCornerRadius(21 * density)
            return shape
        }
    }
}
