package com.gathin.tvhome

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Plain JVM tests for fade_rows: how tall the fade at the grid's top edge is for a given scroll.
 */
public open class TopFadeTest {

    @Test
    public open fun theDockAtRestIsUntouched() {
        assertEquals(0f, TopFade.height(0, 72f), 0f)
        assertEquals(0f, TopFade.height(-5, 72f), 0f)
        // an overscroll never fades anything
    }

    @Test
    public open fun theFadeGrowsInWithTheFirstPixelsOfScrolling() {
        assertEquals(10f, TopFade.height(10, 72f), 0f)
        assertEquals(71f, TopFade.height(71, 72f), 0f)
    }

    @Test
    public open fun thenItStaysAtItsFullLength() {
        assertEquals(72f, TopFade.height(72, 72f), 0f)
        assertEquals(72f, TopFade.height(5000, 72f), 0f)
    }
}
