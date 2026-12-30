package com.gathin.tvhome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When Home rebuilds its tiles and when it only puts the focus back. */
public open class TileRefreshTest {

    @Test
    public open fun firstResumeBuildsTheTiles() {
        val r: TileRefresh = TileRefresh()
        r.onStart()
        assertEquals(TileRefresh.Action.REBUILD, r.onResume(false))
    }

    @Test
    public open fun backFromAnAppWithNothingChangedOnlyRefocuses() {
        val r: TileRefresh = shown()
        r.onStop()
        r.onStart()
        assertEquals(TileRefresh.Action.REFOCUS, r.onResume(false))
    }

    @Test
    public open fun anAppChangedInTheBackgroundRebuildsOnceOnReturn() {
        val r: TileRefresh = shown()
        r.onStop()
        assertFalse(r.onPackagesChanged())
        assertFalse(r.onPackagesChanged())
        r.onStart()
        assertEquals(TileRefresh.Action.REBUILD, r.onResume(false))
        r.onStop()
        r.onStart()
        assertEquals(TileRefresh.Action.REFOCUS, r.onResume(false))
    }

    @Test
    public open fun aMissedBroadcastStillRebuilds() {
        val r: TileRefresh = shown()
        r.onStop()
        r.onStart()
        assertEquals(TileRefresh.Action.REBUILD, r.onResume(true))
    }

    @Test
    public open fun anAppChangedWhileHomeIsShownRebuildsAtOnce() {
        val r: TileRefresh = shown()
        assertTrue(r.onPackagesChanged())
        assertEquals(TileRefresh.Action.NOTHING, r.onResume(false))
    }

    @Test
    public open fun homeOnHomeGoesBackToTheFirstTileWithoutRebuilding() {
        val r: TileRefresh = shown()
        r.onHomeAgain()
        assertEquals(TileRefresh.Action.REFOCUS, r.onResume(false))
    }

    @Test
    public open fun homePressedInAnAppRefocusesWithoutRebuilding() {
        // onNewIntent calls onHomeAgain only while Home is stopped; on screen (#552) it just
        // focuses the first tile.
        val r: TileRefresh = shown()
        r.onStop()
        r.onHomeAgain()
        r.onStart()
        assertEquals(TileRefresh.Action.REFOCUS, r.onResume(false))
    }

    @Test
    public open fun tilesDroppedForMemoryAreRebuiltOnReturn() {
        val r: TileRefresh = shown()
        r.onStop()
        r.invalidate()
        r.onStart()
        assertEquals(TileRefresh.Action.REBUILD, r.onResume(false))
    }

    @Test
    public open fun pauseWithoutStopChangesNothing() {
        val r: TileRefresh = shown()
        assertEquals(TileRefresh.Action.NOTHING, r.onResume(false))
    }

    companion object {
        @JvmStatic
        private fun shown(): TileRefresh {
            val r: TileRefresh = TileRefresh()
            r.onStart()
            r.onResume(false)
            return r
        }
    }
}
