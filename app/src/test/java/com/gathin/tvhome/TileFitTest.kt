package com.gathin.tvhome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AppAdapter.tileWidthPx with rows_below_dock: the dock, its title and the rows must fit the grid's
 * height.
 */
public open class TileFitTest {

    @Test
    public open fun noRowsBelowDockKeepsTheWidthOnlySize() {
        val widthOnly: Int = AppAdapter.tileWidthPx(INNER, 4, D)
        assertEquals(widthOnly, AppAdapter.tileWidthPx(INNER, GRID_H, 4, 0, true, true, D))
        assertEquals(widthOnly, AppAdapter.tileWidthPx(INNER, 0, 4, 3, true, true, D))
        // not laid out yet
    }

    @Test
    public open fun dockTitleAndRowsFitTheHeightUnlessThatMeansTinyTiles() {
        val floor: Int = Math.round(AppAdapter.tileWidthPx(INNER, 4, D) * AppAdapter.MIN_HEIGHT_FIT)
        run {
            var rows: Int = 1
            while (rows <= 3) {
                for (title: Boolean in booleanArrayOf(true, false)) {
                    val w: Int = AppAdapter.tileWidthPx(INNER, GRID_H, 4, rows, title, true, D)
                    assertTrue("rows " + rows + " title " + title + " below the floor", w >= floor)
                    if (w > floor)
                        assertTrue(
                            "rows " + rows + " title " + title,
                            height(w, rows, title) <= GRID_H + 2,
                        )
                }
                rows++
            }
        }
    }

    @Test
    public open fun oneRowUnderATitledDockFits() {
        val w: Int = AppAdapter.tileWidthPx(INNER, GRID_H, 4, 1, true, true, D)
        assertTrue(w < AppAdapter.tileWidthPx(INNER, 4, D))
        assertTrue(height(w, 1, true) <= GRID_H + 2)
    }

    @Test
    public open fun moreRowsStopAtTheFloorInsteadOfShrinkingTheTiles() {
        // Two or three rows under a titled dock would need tiles under half their size: they stop
        // at 85% and
        // the extra rows run off the bottom instead.
        val floor: Int = Math.round(AppAdapter.tileWidthPx(INNER, 4, D) * AppAdapter.MIN_HEIGHT_FIT)
        assertEquals(floor, AppAdapter.tileWidthPx(INNER, GRID_H, 4, 2, true, true, D))
        assertEquals(floor, AppAdapter.tileWidthPx(INNER, GRID_H, 4, 3, true, true, D))
    }

    @Test
    public open fun plainGridFitsFourRowsAtSixColumns() {
        // dock_row false, rows_below_dock 3: the first row and 3 more under a 12dp top margin.
        val w: Int = AppAdapter.tileWidthPx(INNER, GRID_H, 6, 3, true, false, D)
        val itemH: Int = AppAdapter.itemHeightPx(AppAdapter.tileHeightPx(w), false, D)
        val needed: Int =
            itemH * 4 + Math.round((AppAdapter.TOP_ROOM_DP + AppAdapter.COMPACT_BOTTOM_ROOM_DP) * D)
        assertTrue(needed.toString() + " > " + GRID_H, needed <= GRID_H + 2)
        // With the compact spacing the width limit decides, not the height: no extra whitespace
        // between tiles.
        assertEquals(AppAdapter.tileWidthPx(INNER, 6, D), w)
    }

    @Test
    public open fun droppingTheTitleGivesBiggerTiles() {
        assertTrue(
            AppAdapter.tileWidthPx(INNER, GRID_H, 4, 1, false, true, D) >
                AppAdapter.tileWidthPx(INNER, GRID_H, 4, 1, true, true, D)
        )
    }

    companion object {
        private val D: Float = 2f
        // 1080p TV: 2 px per dp
        private val INNER: Int = 1696
        // grid width minus padding at 1920 px
        private val GRID_H: Int = 846

        // grid height under the top bar
        @JvmStatic
        private fun height(tileW: Int, rows: Int, title: Boolean): Int {
            val itemH: Int = AppAdapter.itemHeightPx(AppAdapter.tileHeightPx(tileW), D)
            return itemH * (rows + 1) +
                Math.round(
                    (AppAdapter.DOCK_EXTRA_DP +
                        AppAdapter.BOTTOM_ROOM_DP +
                        (if (title) AppAdapter.TITLE_ROOM_DP else 0f)) * D
                )
        }
    }
}
