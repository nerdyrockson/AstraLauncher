package com.gathin.tvhome;

// Advance only between visible playing frames. Pausing retains the last drawn angle.
final class RecordSpin {
    private static final long REVOLUTION_MS=8000;
    private long phase, lastFrame=-1;

    float angle(long now, boolean moving){
        if(moving && lastFrame>=0)phase=(phase+now-lastFrame)%REVOLUTION_MS;
        lastFrame=moving?now:-1;
        return phase*360f/REVOLUTION_MS;
    }

    void pause(){lastFrame=-1;}
    void reset(){pause();phase=0;}
}
