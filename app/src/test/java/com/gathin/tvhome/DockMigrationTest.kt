package com.gathin.tvhome

import org.junit.Assert.*
import org.junit.Test

class DockMigrationTest {
    @Test
    fun reorderKeepsAllTilesAndOnlyPinsEligibleKeys() {
        val keys = (0..8).map { "app$it" }
        for (size in 4..7) for (mask in 0 until (1 shl keys.size)) {
            val pinned = keys.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.toSet()
            val expected = keys.take(size).filter { it in pinned }
            val count = DockSlots.dockCount(keys, size, pinned)
            val order = DockSlots.dockFirst(keys, size, pinned)
            assertEquals(expected, order.take(count))
            assertEquals(keys.filterNot { it in expected }, order.drop(count))
        }
    }

    @Test
    fun incompleteRowsMirrorAtBothEdges() {
        for (columns in 4..7) for (size in 1..21) for (index in 0 until size) {
            val first = index / columns * columns
            val last = minOf(first + columns, size) - 1
            for (rtl in listOf(false, true)) {
                assertEquals(
                    index == first,
                    GridNavigation.atHorizontalEdge(index, size, columns, rtl, !rtl),
                )
                assertEquals(
                    index == last,
                    GridNavigation.atHorizontalEdge(index, size, columns, rtl, rtl),
                )
            }
        }
    }

    @Test
    fun lastOpenedKeepsLocalizedDatesAndMonthNames() {
        assertEquals("today", LastOpened.dayLabel("Today", "en"))
        assertEquals("yesterday", LastOpened.dayLabel("Yesterday", "en"))
        assertEquals("Oct 12", LastOpened.dayLabel("Oct 12", "en"))
        assertEquals("Heute", LastOpened.dayLabel("Heute", "de"))
    }
}
