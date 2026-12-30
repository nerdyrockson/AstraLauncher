package com.gathin.tvhome

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class OptionalConfigTest {
    @Test
    fun emptyThemeUsesDefaultFestival() {
        assertEquals("", Config.festivalName(JSONObject()))
    }

    @Test
    fun missingFestivalAllowsSeasonalFallback() {
        val theme = JSONObject().put("seasonal_skin", "  christmas ")
        assertEquals("christmas", Config.festivalName(theme))
    }
}
