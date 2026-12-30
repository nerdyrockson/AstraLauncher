package com.gathin.tvhome

import java.util.Arrays
import java.util.HashSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class DockSlotsTest {
    @Test
    public open fun dockRowIsTheFirstColumnsTilesOrEveryTileOfASingleRow() {
        // #2428: the glass stays level with a dock tile, which advanced_effects no longer lifts.
        assertTrue(DockSlots.inDockRow(true, false, 0, 6))
        assertTrue(DockSlots.inDockRow(true, false, 5, 6))
        assertFalse(DockSlots.inDockRow(true, false, 6, 6))
        assertTrue(DockSlots.inDockRow(true, true, 40, 6))
        assertFalse(DockSlots.inDockRow(false, false, 0, 6))
        assertFalse(DockSlots.inDockRow(false, true, 0, 6))
    }

    @Test
    public open fun anAppCarriedIntoTheDockStaysThere() {
        // #499: Apple TV (not in dock_apps) carried into the 4th slot, YouTube carried out into the
        // grid.
        val keys: MutableList<String> =
            Arrays.asList("tivimate", "jellyfin", "iplayer", "appletv", "my5", "youtube")
        val dock: MutableSet<String> = set("tivimate", "jellyfin", "iplayer", "appletv")
        assertEquals(keys, DockSlots.dockFirst(keys, 4, dock))
        assertEquals(4, DockSlots.dockCount(keys, 4, dock))
    }

    @Test
    public open fun aGridAppThatOnlySlidIntoAFreeSlotGoesBackToTheGrid() {
        // #162: three dock apps and a free slot. Reorder mode shows no empty slot, so "my5" sits in
        // the 4th place
        // without the owner putting it there; only a grid tile moved.
        val keys: MutableList<String> =
            Arrays.asList("tivimate", "jellyfin", "iplayer", "my5", "vlc", "appletv")
        val dock: MutableSet<String> = set("tivimate", "jellyfin", "iplayer")
        assertEquals(keys, DockSlots.dockFirst(keys, 4, dock))
        assertEquals(3, DockSlots.dockCount(keys, 4, dock))
    }

    @Test
    public open fun aSlidInGridAppAheadOfADockAppMovesBehindTheDock() {
        // "tivimate" carried from the 1st place to the 4th: "my5" slid in at the 3rd and must not
        // split the dock.
        val keys: MutableList<String> =
            Arrays.asList("jellyfin", "iplayer", "my5", "tivimate", "vlc")
        val dock: MutableSet<String> = set("tivimate", "jellyfin", "iplayer")
        assertEquals(
            Arrays.asList("jellyfin", "iplayer", "tivimate", "my5", "vlc"),
            DockSlots.dockFirst(keys, 4, dock),
        )
        assertEquals(3, DockSlots.dockCount(keys, 4, dock))
    }

    @Test
    public open fun aDockAppPushedPastTheDockLeavesIt() {
        // An app carried into the 1st place pushes the 4th dock app into the grid.
        val keys: MutableList<String> =
            Arrays.asList("appletv", "tivimate", "jellyfin", "iplayer", "youtube")
        val dock: MutableSet<String> = set("appletv", "tivimate", "jellyfin", "iplayer", "youtube")
        assertEquals(keys, DockSlots.dockFirst(keys, 4, dock))
        assertEquals(4, DockSlots.dockCount(keys, 4, dock))
    }

    @Test
    public open fun anAppChosenForTheFreePlaceItAlreadySitsInJoinsTheDock() {
        // Reorder mode shows no empty slot, so "my5" sits in the free 4th place; Add to dock chose
        // it for that place.
        val keys: MutableList<String> =
            Arrays.asList("tivimate", "jellyfin", "iplayer", "my5", "vlc")
        assertEquals(4, DockSlots.dockCount(keys, 4, set("tivimate", "jellyfin", "iplayer", "my5")))
        assertEquals(0, DockSlots.empty(4, 4, 5, false))
    }

    @Test
    public open fun fewerTilesThanDockSlotsStillPutTheDockFirst() {
        val keys: MutableList<String> = Arrays.asList("a", "b")
        assertEquals(Arrays.asList("b", "a"), DockSlots.dockFirst(keys, 4, set("b")))
        assertEquals(1, DockSlots.dockCount(keys, 4, set("b")))
    }

    @Test
    public open fun threeDockAppsInFourColumnsLeaveOneSlotEmpty() {
        assertEquals(1, DockSlots.empty(3, 4, 20, false))
    }

    @Test
    public open fun fillDockKeepsTheOldBehaviour() {
        assertEquals(0, DockSlots.empty(3, 4, 20, true))
    }

    @Test
    public open fun aFullDockNeedsNoEmptySlot() {
        assertEquals(0, DockSlots.empty(4, 4, 20, false))
        assertEquals(0, DockSlots.empty(6, 6, 20, false))
    }

    @Test
    public open fun noInstalledDockAppFillsTheFirstRow() {
        assertEquals(0, DockSlots.empty(0, 4, 20, false))
    }

    @Test
    public open fun nothingAfterTheDockNeedsNoEmptySlot() {
        assertEquals(0, DockSlots.empty(2, 4, 2, false))
    }

    @Test
    public open fun focusOnAnEmptySlotGoesToTheLastDockApp() {
        assertEquals(2, DockSlots.focusable(3, 3, 1))
        assertEquals(1, DockSlots.focusable(2, 2, 2))
        assertEquals(1, DockSlots.focusable(3, 2, 2))
    }

    @Test
    public open fun focusOnATileStaysPut() {
        assertEquals(0, DockSlots.focusable(0, 3, 1))
        assertEquals(2, DockSlots.focusable(2, 3, 1))
        assertEquals(4, DockSlots.focusable(4, 3, 1))
        assertEquals(3, DockSlots.focusable(3, 4, 0))
    }

    companion object {
        @JvmStatic
        private fun set(vararg keys: String): MutableSet<String> {
            return HashSet(Arrays.asList(*keys))
        }
    }
}
