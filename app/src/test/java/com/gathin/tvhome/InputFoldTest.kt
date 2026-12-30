package com.gathin.tvhome

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class InputFoldTest {
    // TvInputManager's INPUT_STATE_* values: CONNECTED 0, CONNECTED_STANDBY 1, DISCONNECTED 2.
    @Test
    public open fun aConnectedHdmiPortStays() {
        assertFalse(InputFold.folds(true, 0))
    }

    @Test
    public open fun anEmptyPortReportingStandbyFolds() {
        assertTrue(InputFold.folds(true, 1))
    }

    @Test
    public open fun aDisconnectedPortFolds() {
        assertTrue(InputFold.folds(true, 2))
    }

    @Test
    public open fun anHdmiRowWithNoStateStays() {
        assertFalse(InputFold.folds(true, -1))
    }

    @Test
    public open fun anAvJackAlwaysFolds() {
        assertTrue(InputFold.folds(false, -1))
        assertTrue(InputFold.folds(false, 0))
    }
}
