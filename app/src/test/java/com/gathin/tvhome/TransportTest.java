package com.gathin.tvhome;

import static android.media.session.PlaybackState.*;
import static org.junit.Assert.*;
import org.junit.Test;

public class TransportTest {
    @Test public void playAndPauseUseCurrentState() {
        assertTrue(NowPlaying.supportsAction(ACTION_PLAY,1,false));
        assertFalse(NowPlaying.supportsAction(ACTION_PLAY,1,true));
        assertTrue(NowPlaying.supportsAction(ACTION_PAUSE,1,true));
        assertFalse(NowPlaying.supportsAction(ACTION_PAUSE,1,false));
    }
    @Test public void toggleOnlyPlayer() {
        assertTrue(NowPlaying.supportsAction(ACTION_PLAY_PAUSE,1,false));
        assertTrue(NowPlaying.supportsAction(ACTION_PLAY_PAUSE,1,true));
        assertFalse(NowPlaying.supportsAction(ACTION_PLAY_PAUSE,2,false));
    }
    @Test public void skipsAreIndependent() {
        assertTrue(NowPlaying.supportsAction(ACTION_SKIP_TO_PREVIOUS,0,true));
        assertFalse(NowPlaying.supportsAction(ACTION_SKIP_TO_NEXT,0,false));
        assertTrue(NowPlaying.supportsAction(ACTION_SKIP_TO_NEXT,2,false));
        assertTrue(NowPlaying.supportsAction(0,1,false));
    }
}
