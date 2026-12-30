package com.gathin.tvhome

import org.junit.Assert.assertEquals
import org.junit.Test

/** The dock band's corners are concentric with its tiles' corners. */
public open class DockCornersTest {

    @Test
    public open fun bandRadiusIsTileRadiusPlusPadding() {
        assertEquals(77f, DockDecoration.radiusPx(25f, 52f), 0f)
    }

    @Test
    public open fun evenPaddingIsTheGapBetweenTilesUnlessTheEdgeIsTighter() {
        assertEquals(50f, DockDecoration.evenPaddingPx(1000, 4, 200, 80f), 0.001f)
        assertEquals(30f, DockDecoration.evenPaddingPx(1000, 4, 200, 30f), 0.001f)
        assertEquals(0f, DockDecoration.evenPaddingPx(1000, 0, 200, 30f), 0.001f)
    }

    @Test
    public open fun evenPaddingStaysPositiveAndBelowTheCellFromFourToSevenColumns() {
        run {
            var columns: Int = 4
            while (columns <= 7) {
                val tile: Int = AppAdapter.tileWidthPx(INNER, columns, DENSITY)
                val gap: Float = INNER / columns.toFloat() - tile
                val pad: Float = DockDecoration.evenPaddingPx(INNER, columns, tile, Float.MAX_VALUE)
                assertEquals("columns " + columns, gap, pad, 0.001f)
                val radius: Float =
                    DockDecoration.radiusPx(AppAdapter.cornerRadius(tile, DENSITY), pad)
                assertEquals(
                    "columns " + columns,
                    pad,
                    radius - AppAdapter.cornerRadius(tile, DENSITY),
                    0.001f,
                )
                columns++
            }
        }
    }

    companion object {
        private val DENSITY: Float = 2f
        // 1080p TV, 320 dpi
        /**
         * activity_main.xml: 56dp root padding and 10dp grid padding on each side of a 1920 px
         * screen.
         */
        private val INNER: Int = 1920 - 2 * 56 * 2 - 2 * 10 * 2
    }
}
