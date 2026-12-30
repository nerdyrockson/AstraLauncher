package com.gathin.tvhome

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackLyricsTest {
    @Test
    fun keepsEachLineSeparateAcrossLineEndings() {
        for (separator in listOf("\n", "\r\n", "\r")) {
            val input = listOf("[00:01]A", "[00:02.30]B", "[00:03.456]C").joinToString(separator)
            val actual = TrackLyrics.parse(input, "test")
            assertEquals(mapOf(1000L to "A", 2300L to "B", 3456L to "C"), actual.lines)
        }
    }

    @Test
    fun acceptsMultipleMarkersAndEmptyCues() {
        val actual = TrackLyrics.parse("[01:00.1][02:00:12]A\n[03:00]\n[ar:test]", "test")
        assertEquals(mapOf(60100L to "A", 120120L to "A", 180000L to "♪"), actual.lines)
    }
}
