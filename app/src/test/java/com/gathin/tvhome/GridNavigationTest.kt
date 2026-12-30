package com.gathin.tvhome

import java.util.ArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class GridNavigationTest {
    @Test
    public open fun hebrewDockStartsOnTheRightAndStopsAtTheLeft() {
        assertTrue(GridNavigation.atHorizontalEdge(0, 11, 4, true, false))
        assertFalse(GridNavigation.atHorizontalEdge(0, 11, 4, true, true))
        assertTrue(GridNavigation.atHorizontalEdge(3, 11, 4, true, true))
        assertFalse(GridNavigation.atHorizontalEdge(3, 11, 4, true, false))
    }

    @Test
    public open fun incompleteHebrewLastRowDoesNotWrapIntoEmptySpace() {
        assertTrue(GridNavigation.atHorizontalEdge(8, 11, 4, true, false))
        assertTrue(GridNavigation.atHorizontalEdge(10, 11, 4, true, true))
        assertFalse(GridNavigation.atHorizontalEdge(9, 11, 4, true, true))
        assertFalse(GridNavigation.atHorizontalEdge(9, 11, 4, true, false))
    }

    @Test
    public open fun originalLeftToRightBoundariesArePreserved() {
        assertTrue(GridNavigation.atHorizontalEdge(0, 11, 4, false, true))
        assertTrue(GridNavigation.atHorizontalEdge(3, 11, 4, false, false))
        assertTrue(GridNavigation.atHorizontalEdge(10, 11, 4, false, false))
        assertFalse(GridNavigation.atHorizontalEdge(1, 11, 4, false, true))
        assertFalse(GridNavigation.atHorizontalEdge(1, 11, 4, false, false))
    }

    @Test
    public open fun singleColumnHasBothHorizontalEdges() {
        assertTrue(GridNavigation.atHorizontalEdge(1, 3, 1, true, true))
        assertTrue(GridNavigation.atHorizontalEdge(1, 3, 1, true, false))
        assertTrue(GridNavigation.atHorizontalEdge(1, 3, 1, false, true))
        assertTrue(GridNavigation.atHorizontalEdge(1, 3, 1, false, false))
    }

    @Test
    public open fun horizontalEdgesMatchExplicitRowsAcrossColumnCountsAndDirections() {
        for (grid: GridCase in grids()) {
            for (rtl: Boolean in booleanArrayOf(false, true)) {
                run {
                    var position: Int = 0
                    while (position < grid.count) {
                        for (left: Boolean in booleanArrayOf(false, true)) {
                            val expected: Boolean = isPhysicalEdge(grid.rows, position, rtl, left)
                            val message: String =
                                "count=" +
                                    grid.count +
                                    ", columns=" +
                                    grid.columns +
                                    ", position=" +
                                    position +
                                    ", rtl=" +
                                    rtl +
                                    ", direction=" +
                                    (if (left) "left" else "right")
                            assertEquals(
                                message,
                                expected,
                                GridNavigation.atHorizontalEdge(
                                    position,
                                    grid.count,
                                    grid.columns,
                                    rtl,
                                    left,
                                ),
                            )
                        }
                        position++
                    }
                }
            }
        }
    }

    @Test
    public open fun sparseDockRedirectsEmptySlotsAndKeepsGridRowBoundary() {
        val dockApps: Int = 2
        val columns: Int = 6
        val gridApps: Int = 12
        val emptySlots: Int = DockSlots.empty(dockApps, columns, dockApps + gridApps, false)
        val totalSlots: Int = dockApps + gridApps + emptySlots
        assertEquals("two occupied dock slots leave four empty slots", 4, emptySlots)
        run {
            var position: Int = dockApps
            while (position < dockApps + emptySlots) {
                assertEquals(
                    "empty dock position=" + position,
                    dockApps - 1,
                    DockSlots.focusable(position, dockApps, emptySlots),
                )
                position++
            }
        }
        assertEquals(
            "occupied dock position remains focused",
            0,
            DockSlots.focusable(0, dockApps, emptySlots),
        )
        assertEquals(
            "first grid app remains focused",
            dockApps + emptySlots,
            DockSlots.focusable(dockApps + emptySlots, dockApps, emptySlots),
        )

        for (rtl: Boolean in booleanArrayOf(false, true)) {
            val dockStartIsLeft: Boolean = !rtl
            assertTrue(
                "dock count=" +
                    dockApps +
                    ", columns=" +
                    columns +
                    ", position=0, rtl=" +
                    rtl +
                    ", direction=" +
                    (if (dockStartIsLeft) "left" else "right"),
                GridNavigation.atHorizontalEdge(0, dockApps, columns, rtl, dockStartIsLeft),
            )
            assertFalse(
                "dock count=" +
                    dockApps +
                    ", columns=" +
                    columns +
                    ", position=0, rtl=" +
                    rtl +
                    ", direction=" +
                    (if (dockStartIsLeft) "right" else "left"),
                GridNavigation.atHorizontalEdge(0, dockApps, columns, rtl, !dockStartIsLeft),
            )
            assertTrue(
                "dock count=" +
                    dockApps +
                    ", columns=" +
                    columns +
                    ", position=1, rtl=" +
                    rtl +
                    ", direction=" +
                    (if (dockStartIsLeft) "right" else "left"),
                GridNavigation.atHorizontalEdge(1, dockApps, columns, rtl, !dockStartIsLeft),
            )
            assertFalse(
                "dock count=" +
                    dockApps +
                    ", columns=" +
                    columns +
                    ", position=1, rtl=" +
                    rtl +
                    ", direction=" +
                    (if (dockStartIsLeft) "left" else "right"),
                GridNavigation.atHorizontalEdge(1, dockApps, columns, rtl, dockStartIsLeft),
            )

            // MainActivity must pass the reduced dock count to keep the outward dock edge here.
            // This helper contract does not exercise that wiring.
            assertTrue(
                "grid count=" +
                    totalSlots +
                    ", columns=" +
                    columns +
                    ", position=" +
                    columns +
                    ", rtl=" +
                    rtl +
                    ", direction=" +
                    (if (dockStartIsLeft) "left" else "right"),
                GridNavigation.atHorizontalEdge(columns, totalSlots, columns, rtl, dockStartIsLeft),
            )
            assertFalse(
                "grid count=" +
                    totalSlots +
                    ", columns=" +
                    columns +
                    ", position=" +
                    columns +
                    ", rtl=" +
                    rtl +
                    ", direction=" +
                    (if (dockStartIsLeft) "right" else "left"),
                GridNavigation.atHorizontalEdge(columns, totalSlots, columns, rtl, !dockStartIsLeft),
            )
        }
    }

    /** Row lengths declare the expected groups; positions are assigned in reading order. */
    private final class GridCase {
        @JvmField internal val columns: Int

        @JvmField internal val count: Int

        @JvmField internal val rows: MutableList<MutableList<Int>> = ArrayList()

        internal constructor(columns: Int, vararg rowLengths: Int) {
            this.columns = columns
            var nextPosition: Int = 0
            for (rowLength: Int in rowLengths) {
                val row: MutableList<Int> = ArrayList()
                run {
                    var i: Int = 0
                    while (i < rowLength) {
                        row.add(nextPosition++)
                        i++
                    }
                }
                rows.add(row)
            }
            count = nextPosition
        }
    }

    @Test
    public open fun editDockDimsOnlyTheOtherDockPlaces() {
        assertEquals(1f, GridNavigation.idleAlpha(1, 4, true, 1, true), 0f)
        assertEquals(0.45f, GridNavigation.idleAlpha(2, 4, true, 1, true), 0f)
        assertEquals(1f, GridNavigation.idleAlpha(6, 4, true, 1, true), 0f)
        assertEquals(1f, GridNavigation.idleAlpha(2, 4, true, -1, true), 0f)
    }

    @Test
    public open fun moveModeDimsEveryTile() {
        assertEquals(0.45f, GridNavigation.idleAlpha(1, 4, false, -1, true), 0f)
        assertEquals(0.45f, GridNavigation.idleAlpha(6, 4, false, -1, true), 0f)
        assertEquals(1f, GridNavigation.idleAlpha(6, 4, false, -1, false), 0f)
    }

    companion object {
        @JvmStatic
        private fun grids(): MutableList<GridCase> {
            val grids: MutableList<GridCase> = ArrayList()
            run {
                var columns: Int = 1
                while (columns <= 8) {
                    grids.add(GridCase(columns, 1))
                    grids.add(GridCase(columns, columns))
                    grids.add(GridCase(columns, columns, 1))
                    grids.add(GridCase(columns, columns, columns))
                    columns++
                }
            }
            return grids
        }

        @JvmStatic
        private fun isPhysicalEdge(
            rows: MutableList<MutableList<Int>>,
            position: Int,
            rtl: Boolean,
            left: Boolean,
        ): Boolean {
            for (row: MutableList<Int> in rows) {
                val leftEdge: Int = if (rtl) row.get(row.size - 1) else row.get(0)
                val rightEdge: Int = if (rtl) row.get(0) else row.get(row.size - 1)
                if (position == (if (left) leftEdge else rightEdge)) return true
            }
            return false
        }
    }
}
