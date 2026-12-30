package com.gathin.tvhome

import org.junit.Assert.*
import org.junit.Test

public open class LaunchActionsTest {
    @Test
    public open fun configuredActionOverridesDefaultOnlyForItsPackage() {
        val normal: Any = Any()
        val featured: Any = Any()
        val result: Any =
            LaunchActions.select(
                "store",
                mapOf("store" to "FEATURED_LAUNCH"),
                normal,
                { pkg, action ->
                    run {
                        assertEquals("store", pkg)
                        assertEquals("FEATURED_LAUNCH", action)
                        return@run featured
                    }
                },
            )
        assertSame(featured, result)
    }

    @Test
    public open fun unresolvedActionRetainsNormalEntry() {
        val normal: Any = Any()
        assertSame(
            normal,
            LaunchActions.select(
                "store",
                mapOf("store" to "MISSING"),
                normal,
                { pkg, action -> null },
            ),
        )
    }

    @Test
    public open fun unconfiguredPackageDoesNotTryOtherAppsAction() {
        val normal: Any = Any()
        assertSame(
            normal,
            LaunchActions.select(
                "other",
                mapOf("store" to "FEATURED_LAUNCH"),
                normal,
                { pkg, action ->
                    run { throw AssertionError("No action configured for this package") }
                },
            ),
        )
    }

    @Test
    public open fun viewPrefixGivesTheUri() {
        assertEquals("bbox://live", LaunchActions.viewUri("view:bbox://live"))
        assertEquals("bbox://live?a=b", LaunchActions.viewUri("view: bbox://live?a=b "))
    }

    @Test
    public open fun plainActionOrEmptyViewHasNoUri() {
        assertNull(LaunchActions.viewUri("com.telekom.onetv.tv.pl.action.PROGRAM_GUIDE"))
        assertNull(LaunchActions.viewUri("view:"))
        assertNull(LaunchActions.viewUri(null))
    }

    @Test
    public open fun emptyConfigurationRetainsNormalEntryWithoutResolving() {
        val normal: Any = Any()
        assertSame(
            normal,
            LaunchActions.select(
                "store",
                mapOf(),
                normal,
                { pkg, action -> run { throw AssertionError("Unnecessary resolution") } },
            ),
        )
    }

    @Test
    public open fun inputIdStripsThePrefixAndTrimsTheId() {
        assertEquals(
            "com.mediatek.tvinput/.hdmi.HDMIInputService/HW5",
            LaunchActions.inputId("input:com.mediatek.tvinput/.hdmi.HDMIInputService/HW5"),
        )
        assertEquals("HW5", LaunchActions.inputId("input: HW5 "))
    }

    @Test
    public open fun inputIdIsNullForEverythingElse() {
        assertNull(LaunchActions.inputId(null))
        assertNull(LaunchActions.inputId("FEATURED_LAUNCH"))
        assertNull(LaunchActions.inputId("INPUT:HW5"))
        assertNull(LaunchActions.inputId("not-input:HW5"))
    }

    @Test
    public open fun emptyInputIdFallsBackToANormalLaunchInsteadOfAnEmptySwitch() {
        assertNull(LaunchActions.inputId("input:"))
        assertNull(LaunchActions.inputId("input:   "))
    }
}
