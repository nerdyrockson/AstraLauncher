package com.gathin.tvhome

import org.junit.Assert.*
import org.junit.Test

public open class ReleaseVersionTest {
    @Test
    public open fun stableVersions() {
        assertTrue(ReleaseVersion.newer("3.9.13", "3.9.12"))
        assertTrue(ReleaseVersion.newer("3.10.0", "3.9.99"))
        assertTrue(ReleaseVersion.newer("4.0.0", "3.99.99"))
        assertFalse(ReleaseVersion.newer("3.9.13", "3.9.13"))
        assertFalse(ReleaseVersion.newer("3.9.9", "3.9.13"))
    }

    @Test(expected = IllegalArgumentException::class)
    public open fun rejectPreview() {
        ReleaseVersion.newer("4.0.0-beta", "3.9.13")
    }
}
