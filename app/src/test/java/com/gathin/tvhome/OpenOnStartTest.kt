package com.gathin.tvhome

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class OpenOnStartTest {

    @Test
    public open fun firstHomeOfANewBootOpensTheApp() {
        assertTrue(OpenOnStart.due(12, 11, YOUTUBE, SELF))
        assertTrue(OpenOnStart.due(0, -1, YOUTUBE, SELF))
    }

    @Test
    public open fun laterHomeOfTheSameBootStaysHome() {
        assertFalse(OpenOnStart.due(12, 12, YOUTUBE, SELF))
    }

    @Test
    public open fun unknownBootCountStaysHome() {
        assertFalse(OpenOnStart.due(-1, -1, YOUTUBE, SELF))
    }

    @Test
    public open fun offStaysHome() {
        assertFalse(OpenOnStart.due(12, 11, "", SELF))
        assertFalse(OpenOnStart.due(12, 11, null, SELF))
    }

    @Test
    public open fun theLauncherItselfIsNeverOpened() {
        assertFalse(OpenOnStart.due(12, 11, SELF, SELF))
    }

    @Test
    public open fun onlineTheAppOpensAtOnce() {
        assertTrue(OpenOnStart.opensNow(true, 1_000, 60_000))
    }

    @Test
    public open fun offlineTheAppWaitsUntilTheEndOfTheWait() {
        assertFalse(OpenOnStart.opensNow(false, 59_999, 60_000))
        assertTrue(OpenOnStart.opensNow(false, 60_000, 60_000))
    }

    @Test
    public open fun wakeNeedsBothTheRowAndTheSwitch() {
        assertTrue(OpenOnStart.onWake(true, true))
        assertFalse(OpenOnStart.onWake(true, false))
        assertFalse(OpenOnStart.onWake(false, true))
    }

    companion object {
        private val SELF: String = "com.gathin.tvhome"

        private val YOUTUBE: String = "com.google.android.youtube.tv"
    }
}
