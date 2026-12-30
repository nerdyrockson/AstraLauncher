package com.gathin.tvhome

import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class ClockSceneTest {
    @Test
    fun startsCenteredAndDriftsWithinSafeArea() {
        fun position(i: Int) = ClockScene.offset(i, 1920f, 1080f, 800, 360)
        assertEquals(0f to 0f, position(0))
        for (i in 1..1440) {
            val (x, y) = position(i)
            assertNotEquals(position(i - 1), position(i))
            assertTrue(abs(x) <= 397f && abs(y) <= 274f)
        }
    }

    @Test
    fun noDriftWhenContentFillsScreen() {
        val (x, y) = ClockScene.offset(17, 1280f, 720f, 1290, 720)
        assertEquals(0f, x, 0f)
        assertEquals(0f, y, 0f)
    }

    @Test
    fun refreshFollowsWallClockWithQuarterSecondMargin() {
        assertEquals(60250L, ClockRefresh.delayUntilTick(120000))
        assertEquals(251L, ClockRefresh.delayUntilTick(179999))
    }

    @Test
    fun invalidScreenSizeCannotHangDecoder() {
        assertEquals(1, WallpaperSize.sampleSize(3840, 2160, 0, 0))
        assertEquals(1 shl 30, WallpaperSize.sampleSize(Int.MAX_VALUE, Int.MAX_VALUE, 1, 1))
    }
}
