package com.gathin.tvhome

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class ClockFormatTest {

    @Test
    public open fun aChosenFormatWinsWithoutAskingTheTv() {
        // A null context would throw if the TV's own setting were read.
        assertTrue(ClockFormat.is24(null, "24"))
        assertFalse(ClockFormat.is24(null, "12"))
    }
}
