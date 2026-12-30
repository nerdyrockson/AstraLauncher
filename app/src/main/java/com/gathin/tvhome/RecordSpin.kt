package com.gathin.tvhome

// Advance only between visible playing frames. Pausing retains the last drawn angle.
final internal class RecordSpin {

    private var phase: Long = 0L
    private var lastFrame: Long = (-1).toLong()

    internal fun angle(now: Long, moving: Boolean): Float {
        if (moving && lastFrame >= 0) phase = (phase + now - lastFrame) % REVOLUTION_MS
        lastFrame = if (moving) now else -1
        return phase * 360f / REVOLUTION_MS
    }

    internal fun pause() {
        lastFrame = (-1).toLong()
    }

    internal fun reset() {
        pause()
        phase = 0
    }

    companion object {
        private val REVOLUTION_MS: Long = 8000
    }
}
