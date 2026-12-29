package com.gathin.tvhome

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/** Keep lower rows available to D-pad navigation even when only the dock is painted. */
class DockGrid(context: Context, attrs: AttributeSet?) : RecyclerView(context, attrs) {
    private var limit = Int.MAX_VALUE

    fun visibleLimit(count: Int) {
        if (limit == count) return
        limit = count
        invalidate()
    }

    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean {
        if (limit != Int.MAX_VALUE) {
            val position = getChildAdapterPosition(child)
            val index = if (position == NO_POSITION) getChildLayoutPosition(child) else position
            if (index >= limit) return false
        }
        return super.drawChild(canvas, child, drawingTime)
    }
}
