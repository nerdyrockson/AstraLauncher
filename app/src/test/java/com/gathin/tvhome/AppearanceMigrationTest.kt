package com.gathin.tvhome

import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceMigrationTest {
    @Test
    fun legacyAndCurrentPackSelections() {
        assertEquals(IconPack.AURORA, IconPack.resolve(null, true))
        assertEquals(IconPack.ORIGINAL, IconPack.resolve(null, false))
        assertEquals(IconPack.ORIGINAL, IconPack.resolve("UNKNOWN", true))
        for (pack in IconPack.entries) assertEquals(pack, IconPack.resolve(pack.name, true))
    }

    @Test
    fun splitLayoutOnlyAppearsForContinueWatching() {
        assertEquals(WidgetStyle.SPLIT, WidgetStyle.SPOTLIGHT.next(true))
        assertEquals(WidgetStyle.STUDIO, WidgetStyle.SPOTLIGHT.next(false))
        assertEquals(WidgetStyle.STUDIO, WidgetStyle.SPLIT.next(true))
        assertEquals(WidgetStyle.ORIGINAL, WidgetStyle.STUDIO.next(false))
        assertEquals(WidgetStyle.SPOTLIGHT, WidgetStyle.ORIGINAL.next(true))
    }
}
