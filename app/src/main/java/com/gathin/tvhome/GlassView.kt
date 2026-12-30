package com.gathin.tvhome

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/** A single hardware layer follows focus without tinting or redrawing the tile artwork. */
class GlassView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private var radius = 20f * density
    private val rect = RectF()
    private val rim =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.35f * density
            color = -1
        }
    private val glow =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x50101624
            strokeWidth = 5f * density
        }

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    fun setAccent(argb: Int) {
        rim.color = TileOptics.accent(argb)
        invalidate()
    }

    fun setRadius(px: Float) {
        radius = px
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val inset = 6f * density
        rect.set(inset, inset, width - inset, height - inset)
        canvas.drawRoundRect(rect, radius, radius, glow)
        canvas.drawRoundRect(rect, radius, radius, rim)
    }
}
