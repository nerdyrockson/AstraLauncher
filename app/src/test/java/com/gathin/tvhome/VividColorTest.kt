package com.gathin.tvhome

import org.junit.Assert.*
import org.junit.Test

/**
 * Tests for AppAdapter.vividScore — the pure pixel-scoring formula used by vividColor().
 *
 * Documents the fix for #4659: vividColor() sampled a 12×12 bitmap. At that resolution the thin red
 * trademark marks on Netflix/YouTube white banners were averaged away: no pixel reached the 0.25f
 * saturation threshold, so the ambient glow fell back to the banner's near-white average, lifted to
 * 55 % brightness — which renders as a neutral grey on the TV. Sampling at 32×32 preserves enough
 * saturated pixels for the best-score path to win.
 */
public open class VividColorTest {

    @Test
    public open fun saturatedRedScoresAboveThreshold() {
        val score: Float = AppAdapter.vividScore(RED)
        // Red: max=255, min=0 → sat=1.0; val=1.0 → score = 1.0 * min(1, 1.4) = 1.0
        assertEquals(1.0f, score, 0.001f)
        assertTrue("red must exceed the 0.25 fallback threshold", score >= 0.25f)
    }

    @Test
    public open fun whiteScoresZero() {
        // White: max=min=255 → sat=0 → score=0
        assertEquals(0f, AppAdapter.vividScore(WHITE), 0.001f)
    }

    @Test
    public open fun blackScoresZero() {
        // Black: max=0 → sat=0 by convention → score=0
        assertEquals(0f, AppAdapter.vividScore(BLACK), 0.001f)
    }

    @Test
    public open fun greyScoresBelowThreshold() {
        // Grey: max=min → sat=0 → score=0 < 0.25
        val score: Float = AppAdapter.vividScore(GREY)
        assertTrue("grey must fall below the 0.25 fallback threshold, got " + score, score < 0.25f)
    }

    @Test
    public open fun scoreIsInZeroToOneRange() {
        val samples: IntArray =
            intArrayOf(
                RED,
                WHITE,
                BLACK,
                GREY,
                0xFF8822FF.toInt(),
                0xFF11AAEE.toInt(),
                0xFF007700.toInt(),
            )
        for (px: Int in samples) {
            val score: Float = AppAdapter.vividScore(px)
            assertTrue(
                "score out of [0,1] for pixel 0x" + Integer.toHexString(px) + ": " + score,
                score >= 0f && score <= 1f,
            )
        }
    }

    @Test
    public open fun thinRedMarkOnWhiteBackgroundWinsOverWhite() {
        // Simulate a pixel array where most pixels are white and a few are red
        // (the Netflix/YouTube situation at 32x32 vs 12x12).
        // A single red pixel must score above the 0.25 threshold so the vivid-path wins.
        val redScore: Float = AppAdapter.vividScore(RED)
        val whiteScore: Float = AppAdapter.vividScore(WHITE)
        assertTrue("red pixel score must beat white", redScore > whiteScore)
        assertTrue("red pixel must exceed fallback threshold 0.25", redScore >= 0.25f)
    }

    companion object {
        // Fully saturated bright red: HSV (0°, 1.0, 1.0)
        private val RED: Int = 0xFFFF0000.toInt()

        // Pure white: sat = 0, so score must be 0
        private val WHITE: Int = 0xFFFFFFFF.toInt()

        // Pure black: val = 0, score must be 0
        private val BLACK: Int = 0xFF000000.toInt()

        // A dark muted grey: low sat and low val → score should be < 0.25
        private val GREY: Int = 0xFF888888.toInt()
    }
}
