// Adapted from cookedzera/aura-tv 88f414b. Copyright (c) 2026 iravi. MIT, see
// assets/Aura-MIT-LICENSE.txt.
package com.gathin.tvhome.aurora

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils

/**
 * The identity layer only. The card supplies its surface and paints this once on the tile worker.
 */
final internal class AppLogo : Tiles.Painter {
    private val app: AppRepo.App

    private val logo: Tiles.Painter?

    private val span: Int
    private val color: Int

    private val adaptive: Boolean

    private val nativeIcon: Boolean

    internal constructor(app: AppRepo.App, span: Int, icon: Drawable?) {
        this.app = app
        this.span = span
        this.logo = if (icon == null) null else Tiles.Painter { c, w, h -> drawIcon(c, icon, w, h) }
        this.color = 0
        this.adaptive = false
        this.nativeIcon = true
    }

    internal constructor(app: AppRepo.App, span: Int, aurora: Boolean, adaptive: Boolean) {
        this.app = app
        this.span = span
        nativeIcon = false
        logo = GlassAppMark.forPackage(app.pkg)
        color = if (aurora) AuroraTiles.accent(app) else 0
        this.adaptive = adaptive && Build.VERSION.SDK_INT >= 33
    }

    public override fun paint(c: Canvas, w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val name: String = if (TextUtils.isEmpty(app.label)) app.pkg else app.label
        // a mark lifted from the app's own TV banner has its name in it already
        val lettering: Boolean =
            logo is GlassAppMark.Lettering || !nativeIcon && logo == null && app.hasBanner()
        // A live tile can reuse a large card's painter in a short header. Keep that a mark alone.
        val stack: Boolean = span == HomeGrid.LARGE && w < h * 2.15f
        val row: Boolean = span == HomeGrid.WIDE && w > h * 2.15f
        if (lettering || (!stack && !row) || TextUtils.isEmpty(name)) {
            if (!symbol(c, w, h) && !TextUtils.isEmpty(name)) {
                val p: TextPaint = type(name, h * .24f)
                caption(c, name, p, w * .5f, h * .5f, w * .82f)
            }
            return
        }

        val p: TextPaint = type(name, h * (if (row) .36f else .16f))
        val side: Float = h * (if (row) .91f else .65f)
        val gap: Float = h * .07f
        val max: Float = if (row) w * .86f - side - gap else w * .8f
        val label: String = fit(name, p, max)
        val width: Float = p.measureText(label)
        // Centre the group as a whole. A narrow N needs less room than the play button.
        val slot: Float = side * (if (netflix()) .58f else if (youtube()) .94f else .82f)
        val x: Float = if (row) (w - width - gap - slot) / 2f else w * .5f
        val save: Int = c.save()
        var drawn: Boolean
        try {
            c.translate(
                if (row) x + (slot - side) / 2 else x - side / 2,
                if (row) (h - side) / 2 else h * .045f,
            )
            drawn = symbol(c, Math.round(side), Math.round(side))
        } finally {
            c.restoreToCount(save)
        }
        if (!drawn) {
            caption(c, name, p, w * .5f, h * .5f, w * .82f)
        } else {
            val cx: Float = if (row) x + slot + gap + width * .5f else x
            text(c, label, p, cx, if (row) h * .5f else h * .755f)
        }
    }

    internal fun youtube(): Boolean {
        return "com.google.android.youtube.tv".equals(app.pkg) ||
            "com.amazon.firetv.youtube".equals(app.pkg) ||
            "com.google.android.youtube".equals(app.pkg)
    }

    internal fun vlc(): Boolean {
        return "org.videolan.vlc".equals(app.pkg)
    }

    internal fun prime(): Boolean {
        return "com.amazon.amazonvideo.livingroom".equals(app.pkg) ||
            "com.amazon.avod".equals(app.pkg) ||
            "com.amazon.avod.thirdpartyclient".equals(app.pkg)
    }

    internal fun hotstar(): Boolean {
        return "in.startv.hotstar".equals(app.pkg) || "in.startv.hotstartvonly".equals(app.pkg)
    }

    internal fun netflix(): Boolean {
        return "com.netflix.ninja".equals(app.pkg) || "com.netflix.mediaclient".equals(app.pkg)
    }

    private fun type(name: String, size: Float): TextPaint {
        var size = size
        val p: TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        p.setColor(0xFFFCFBF8.toInt())
        p.setTextAlign(Paint.Align.CENTER)
        if (youtube() && "YouTube".equals(name)) {
            p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD))
            p.setLetterSpacing(-.045f)
            size *= 1.2f
        } else {
            p.setTypeface(Ui.bold)
            if ("Spotify".equals(name)) p.setLetterSpacing(-.045f)
        }
        p.setTextSize(size)
        return p
    }

    private fun symbol(c: Canvas, w: Int, h: Int): Boolean {
        if (nativeIcon && logo == null) return false
        if (logo == null) {
            // TV banners are 16:9. Lifting one directly into a square clips both ends of the name.
            val mh: Int = if (w == h) h else Math.min(h, Math.round(w * 9 / 16f))
            val mw: Int = Math.min(w, Math.round(mh * 16 / 9f))
            val save: Int = c.save()
            try {
                c.translate((w - mw) / 2f, (h - mh) / 2f)
                return mh >= 2 && Tiles.mark(c, app, mw, mh, adaptive)
            } finally {
                c.restoreToCount(save)
            }
        }
        var side: Int = Math.min(w, h)
        if (logo is GlassAppMark.Lettering) {
            // A virtual square lets wide lettering use the available width without stretching it.
            val limit: Float = if (hotstar()) 1.89f else if (prime()) 1.65f else 1.18f
            side = Math.round(Math.min(w * .82f, h * limit))
        } else if (youtube()) {
            side = Math.round(Math.min(w * 1.07f, h * 1.14f))
        } else if (logo is GlassAppMark.Symbol) {
            side = Math.round(side * 1.04f)
        }
        val save: Int = c.save()
        try {
            c.translate((w - side) / 2f, (h - side) / 2f)
            if (color != 0 && logo is GlassAppMark.Symbol) {
                AuroraTiles.drawSymbol(c, logo as GlassAppMark.Symbol, side, side, color, this)
            } else {
                logo.paint(c, side, side)
            }
        } finally {
            c.restoreToCount(save)
        }
        return true
    }

    companion object {
        @JvmStatic
        internal fun drawIcon(c: Canvas, icon: Drawable, w: Int, h: Int) {
            val copy: Drawable =
                if (icon.getConstantState() != null)
                    icon.getConstantState()!!.newDrawable().mutate()
                else icon
            val size: Int = Math.round(Math.min(w, h) * .58f)
            copy.setBounds((w - size) / 2, (h - size) / 2, (w + size) / 2, (h + size) / 2)
            copy.draw(c)
        }

        @JvmStatic
        private fun fit(name: String, p: TextPaint, max: Float): String {
            val width: Float = p.measureText(name)
            if (width <= max) return name
            p.setTextSize(p.getTextSize() * Math.max(.72f, max / width))
            return TextUtils.ellipsize(name, p, max, TextUtils.TruncateAt.END).toString()
        }

        @JvmStatic
        private fun caption(c: Canvas, name: String, p: TextPaint, x: Float, y: Float, max: Float) {
            text(c, fit(name, p, max), p, x, y)
        }

        @JvmStatic
        private fun text(c: Canvas, label: String, p: TextPaint, x: Float, y: Float) {
            c.drawText(label, x, y - (p.ascent() + p.descent()) * .5f, p)
        }
    }
}
