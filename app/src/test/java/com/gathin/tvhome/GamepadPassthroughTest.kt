package com.gathin.tvhome

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class GamepadPassthroughTest {
    // Sources as dumpsys input reports them on a TCL G07.
    @Test
    public open fun xboxControllerIsAGamepad() {
        assertTrue(GamepadPassthrough.isGamepad(0x01000511))
    }

    @Test
    public open fun voiceRemoteWithJoystickIsNot() {
        assertFalse(GamepadPassthrough.isGamepad(0x01000311))
    }

    @Test
    public open fun virtualSearchKeyboardIsNot() {
        assertFalse(GamepadPassthrough.isGamepad(0x00000701))
    }

    @Test
    public open fun keypadIsNot() {
        assertFalse(GamepadPassthrough.isGamepad(0x00000101))
    }
}
