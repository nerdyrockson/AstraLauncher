package com.gathin.tvhome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class VolumeKeysTest {

    @Test
    public open fun volumeUpAndDownAreHandled() {
        assertEquals(ADJUST_RAISE, VolumeKeys.direction(KEYCODE_VOLUME_UP))
        assertEquals(ADJUST_LOWER, VolumeKeys.direction(KEYCODE_VOLUME_DOWN))
    }

    @Test
    public open fun otherKeysPassThrough() {
        // Mute is one press with nothing to repeat, and the firmware did not double it.
        assertEquals(0, VolumeKeys.direction(KEYCODE_VOLUME_MUTE))
        assertEquals(0, VolumeKeys.direction(KEYCODE_DPAD_UP))
    }

    @Test
    public open fun onlyTheFirstDownAndTheUpChangeThePress() {
        assertTrue(VolumeKeys.changesPress(ACTION_DOWN, 0))
        assertTrue(VolumeKeys.changesPress(ACTION_UP, 0))
        // A remote that sends its own repeats must not restart the 500 ms delay on every one.
        assertFalse(VolumeKeys.changesPress(ACTION_DOWN, 1))
        assertFalse(VolumeKeys.changesPress(ACTION_DOWN, 12))
    }

    companion object {
        // Android's values, written out: android.view.KeyEvent and AudioManager aren't available in
        // JVM tests.
        private val KEYCODE_VOLUME_UP: Int = 24

        private val KEYCODE_VOLUME_DOWN: Int = 25

        private val KEYCODE_VOLUME_MUTE: Int = 164

        private val KEYCODE_DPAD_UP: Int = 19

        private val ADJUST_RAISE: Int = 1

        private val ADJUST_LOWER: Int = -1

        private val ACTION_DOWN: Int = 0

        private val ACTION_UP: Int = 1
    }
}
