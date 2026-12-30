package com.gathin.tvhome

import org.junit.Assert.*
import org.junit.Test

public open class LibraryLoadsTest {
    @Test
    public open fun aRefreshDuringTheOpeningStillRevealsOnce() {
        val loads: LibraryLoads = LibraryLoads()
        val opening: Int = loads.start(true)
        val refresh: Int = loads.start(false)
        // a package changed before the opening's result came back
        assertFalse(loads.isLatest(opening))
        assertTrue(loads.isLatest(refresh))
        assertTrue(loads.takeReveal())
        assertFalse(loads.takeReveal())
    }

    @Test
    public open fun aRefreshOnItsOwnNeverReveals() {
        val loads: LibraryLoads = LibraryLoads()
        assertTrue(loads.isLatest(loads.start(false)))
        assertFalse(loads.takeReveal())
    }

    @Test
    public open fun anOpeningAfterARefreshRevealsWithItsOwnLoad() {
        val loads: LibraryLoads = LibraryLoads()
        val refresh: Int = loads.start(false)
        val opening: Int = loads.start(true)
        assertFalse(loads.isLatest(refresh))
        assertTrue(loads.isLatest(opening))
        assertTrue(loads.takeReveal())
    }

    @Test
    public open fun refreshesAfterTheRevealDoNotRevealAgain() {
        val loads: LibraryLoads = LibraryLoads()
        loads.start(true)
        assertTrue(loads.takeReveal())
        loads.start(false)
        assertFalse(loads.takeReveal())
    }
}
