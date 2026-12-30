package com.gathin.tvhome

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.view.View
import androidx.recyclerview.widget.RecyclerView

class TopFade private constructor(private val length: Float) : RecyclerView.ItemDecoration() {
    private val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
    private var shaderHeight = -1f

    override fun onDrawOver(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val fade = height(parent.computeVerticalScrollOffset(), length)
        if (fade <= 0f) return
        if (fade != shaderHeight) {
            paint.shader =
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    fade,
                    Color.BLACK,
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            shaderHeight = fade
        }
        c.drawRect(0f, 0f, parent.width.toFloat(), fade, paint)
    }

    companion object {
        @JvmStatic
        fun attach(grid: RecyclerView, length: Float) {
            // Isolate DST_OUT so the fade reveals the wallpaper instead of erasing the window.
            grid.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            grid.addItemDecoration(TopFade(length))
        }

        @JvmStatic
        fun height(scrolled: Int, length: Float) =
            minOf(length, scrolled.toFloat()).coerceAtLeast(0f)
    }
}
