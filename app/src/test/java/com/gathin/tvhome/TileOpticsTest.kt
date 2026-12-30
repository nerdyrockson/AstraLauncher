package com.gathin.tvhome

import org.junit.Assert.*
import org.junit.Test

class TileOpticsTest {
    @Test
    fun focusRingKeepsAccentAndRestoresWhite() {
        assertEquals(-1, TileOptics.accent(0))
        assertEquals(0xffffaaaa.toInt(), TileOptics.accent(0xffff0000.toInt()))
        assertEquals(0xffaaffaa.toInt(), TileOptics.accent(0xff00ff00.toInt()))
    }

    @Test
    fun fluxUsesBrandHueAndStableFallback() {
        assertEquals(355f, TileOptics.hue("com.google.android.youtube.tv", 12f, .8f, .9f), 0f)
        assertEquals(78f, TileOptics.hue("example", 78f, .8f, .9f), 0f)
        val fallback = TileOptics.hue("example", 45f, 0f, 1f)
        assertTrue(fallback >= 0f && fallback < 360f)
        assertEquals(fallback, TileOptics.hue("example", 170f, .9f, .1f), 0f)
    }

    @Test
    fun labelSpaceIsReservedForWideAndTallArtwork() {
        assertEquals(0f, TileOptics.markScale(0, 20), 0f)
        for (w in 1..320 step 5) for (h in 1..180 step 5) {
            val scale = TileOptics.markScale(w, h)
            assertTrue(w * scale <= 168.001f && h * scale <= 80.001f)
            assertTrue(w * scale >= 167.999f || h * scale >= 79.999f)
        }
    }

    @Test
    fun splashProgressIsBoundedAndMonotone() {
        assertEquals(0f, TileOptics.smooth(-1f), 0f)
        assertEquals(.5f, TileOptics.smooth(.5f), 0f)
        assertEquals(1f, TileOptics.smooth(2f), 0f)
        for (i in 1..100) assertTrue(
            TileOptics.smooth(i / 100f) >= TileOptics.smooth((i - 1) / 100f)
        )
    }
}
