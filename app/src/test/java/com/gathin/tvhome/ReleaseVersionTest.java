package com.gathin.tvhome;

import static org.junit.Assert.*;
import org.junit.Test;

public class ReleaseVersionTest {
    @Test public void stableVersions() {
        assertTrue(ReleaseVersion.newer("3.9.13", "3.9.12"));
        assertTrue(ReleaseVersion.newer("3.10.0", "3.9.99"));
        assertTrue(ReleaseVersion.newer("4.0.0", "3.99.99"));
        assertFalse(ReleaseVersion.newer("3.9.13", "3.9.13"));
        assertFalse(ReleaseVersion.newer("3.9.9", "3.9.13"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectPreview() {
        ReleaseVersion.newer("4.0.0-beta", "3.9.13");
    }
}
