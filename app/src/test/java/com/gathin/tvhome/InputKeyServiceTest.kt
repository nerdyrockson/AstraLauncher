package com.gathin.tvhome

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class InputKeyServiceTest {
    @Test
    public open fun noConfiguredPanelOpensTheStockSwitcherWithoutTryingAPanel() {
        assertTrue(
            InputKeyService.needsInputsFallback(
                "",
                { run { throw AssertionError("panel must not be tried") } },
            )
        )
    }

    @Test
    public open fun aPanelThatFailsToStartFallsBackToTheStockSwitcher() {
        assertTrue(InputKeyService.needsInputsFallback("com.tv/.Panel", { false }))
    }

    @Test
    public open fun aPanelThatStartsLeavesTheStockSwitcherClosed() {
        assertFalse(InputKeyService.needsInputsFallback("com.tv/.Panel", { true }))
    }
}
