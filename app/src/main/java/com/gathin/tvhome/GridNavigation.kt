package com.gathin.tvhome

object GridNavigation {
    /** Physical left points toward the first column only in left-to-right layouts. */
    @JvmStatic
    fun atHorizontalEdge(
        position: Int,
        count: Int,
        columns: Int,
        rtl: Boolean,
        left: Boolean,
    ): Boolean {
        val column = position % columns
        return if (left != rtl) column == 0 else column == columns - 1 || position == count - 1
    }

    @JvmStatic
    fun idleAlpha(
        pos: Int,
        columns: Int,
        dockEditing: Boolean,
        dockEditSlot: Int,
        reordering: Boolean,
    ): Float {
        val dim =
            if (dockEditing) dockEditSlot >= 0 && pos in 0 until columns && pos != dockEditSlot
            else reordering
        return if (dim) .45f else 1f
    }
}
