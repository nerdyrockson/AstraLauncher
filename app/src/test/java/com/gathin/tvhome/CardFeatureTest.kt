package com.gathin.tvhome

import java.util.ArrayList
import java.util.Collections
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** The guard that keeps a failing module card feature from taking the home screen down. */
public open class CardFeatureTest {

    private val reported: MutableList<Throwable> = ArrayList()

    @Before
    public open fun setUp() {
        CardFeature.reset()
        CardFeature.reporter = CardFeature.Reporter { reported.add(it) }
    }

    @After
    public open fun tearDown() {
        CardFeature.reset()
    }

    @Test
    public open fun aWorkingStepReturnsItsValue() {
        assertEquals("ok", CardFeature.run({ "ok" }, "fallback"))
        assertTrue(CardFeature.working())
        assertTrue(reported.isEmpty())
    }

    @Test
    public open fun anExceptionGivesTheFallbackAndSwitchesCardsOff() {
        val none: MutableList<String> = Collections.emptyList()
        val tiles: MutableList<String> =
            CardFeature.run({ run { throw IllegalStateException("bad store") } }, none)

        assertEquals(none, tiles)
        // the adapter gets no cards: ordinary tiles only
        assertFalse(CardFeature.working())
        assertEquals(1, reported.size)
        // From now on every step is skipped, even one that would work, and nothing more is logged.
        assertEquals("fallback", CardFeature.run({ "would work" }, "fallback"))
        assertEquals(1, reported.size)
    }

    @Test
    public open fun aClassThatFailsToInitialiseIsCaught() {
        assertEquals(
            "fallback",
            CardFeature.run(
                {
                    run {
                        throw ExceptionInInitializerError(
                            RuntimeException("regex rejected by this runtime")
                        )
                    }
                },
                "fallback",
            ),
        )
        assertFalse(CardFeature.working())
        CardFeature.reset()
        assertEquals(
            "fallback",
            CardFeature.run(
                { run { throw NoClassDefFoundError("com.gathin.tvhome.Cards") } },
                "fallback",
            ),
        )
        assertFalse(CardFeature.working())
        assertEquals(2, reported.size)
    }

    @Test
    public open fun outOfMemoryIsNotSwallowed() {
        try {
            CardFeature.run({ run { throw OutOfMemoryError() } }, "fallback")

            fail()
        } catch (expected: OutOfMemoryError) {}
        assertTrue(CardFeature.working())
    }

    @Test
    public open fun aFailingReporterDoesNotMatter() {
        CardFeature.reporter =
            CardFeature.Reporter { t -> run { throw RuntimeException("log unavailable") } }

        assertEquals("fallback", CardFeature.run({ run { throw RuntimeException() } }, "fallback"))

        assertFalse(CardFeature.working())
    }
}
