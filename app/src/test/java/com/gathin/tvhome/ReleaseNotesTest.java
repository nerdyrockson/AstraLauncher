package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class ReleaseNotesTest {
    @Test public void showsHighlightsAndMigrationButSkipsInstallGuide(){
        assertEquals("• Motion\n\nUpdating from v1\n\nKeep settings",
            ReleaseNotes.clean("## Astra Launcher 2.0\r\n- **Motion**\n### Updating from v1\nKeep settings\n### Install\nADB"));
    }
    @Test public void stripsMediaAndLinkTargets(){
        assertEquals("View changes",ReleaseNotes.clean("![shot](url)\n[View changes](https://example.com)"));
    }
    @Test public void handlesAbsentNotes(){
        assertEquals(ReleaseNotes.EMPTY,ReleaseNotes.clean(null));
        assertEquals(ReleaseNotes.EMPTY,ReleaseNotes.clean("### Verify\nsha"));
    }
    @Test public void limitsLargeBodies(){
        assertTrue(ReleaseNotes.clean("a".repeat(9000)).length()<=6001);
    }
}
