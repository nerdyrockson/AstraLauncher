package com.gathin.tvhome

object DockSlots {
    @JvmStatic
    fun empty(docked: Int, dockSize: Int, tiles: Int, fill: Boolean): Int =
        if (!fill && docked in 1 until dockSize && tiles > docked) dockSize - docked else 0

    /** Reordering hides gaps. An app sliding into a gap must not silently become pinned. */
    @JvmStatic
    fun dockFirst(keys: List<String>, dockSize: Int, dock: Set<String>): List<String> {
        val head = ArrayList<String>()
        val tail = ArrayList<String>()
        keys.forEachIndexed { index, key ->
            if (index < dockSize && key in dock) head.add(key) else tail.add(key)
        }
        head.addAll(tail)
        return head
    }

    @JvmStatic
    fun dockCount(keys: List<String>, dockSize: Int, dock: Set<String>): Int {
        var count = 0
        for (index in 0 until minOf(dockSize, keys.size)) if (keys[index] in dock) count++
        return count
    }

    @JvmStatic
    fun inDockRow(dockRow: Boolean, singleRow: Boolean, position: Int, dockSize: Int) =
        dockRow && (singleRow || position < dockSize)

    @JvmStatic
    fun focusable(position: Int, docked: Int, empty: Int) =
        if (empty > 0 && position >= docked && position < docked + empty) docked - 1 else position
}
