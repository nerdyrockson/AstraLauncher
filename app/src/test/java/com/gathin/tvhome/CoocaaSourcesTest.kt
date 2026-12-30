package com.gathin.tvhome

import java.util.ArrayList
import java.util.Arrays
import java.util.Collections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

public open class CoocaaSourcesTest {

    @Test
    public open fun primaryEmptyFallsBackToSdkRows() {
        // The Coocaa 70A9 answers nothing on the primary authority; the list must come from the
        // sdk.provider rows instead of being dropped (#1351).
        val sdk: MutableList<Array<Any>> =
            Arrays.asList(row("HDMI", 0, "STB"), row("AV", -1, "Video"))
        val out: MutableList<CoocaaSources.Source> =
            CoocaaSources.parseAndSort(CoocaaSources.firstNonEmpty(Collections.emptyList(), sdk))
        assertEquals(2, out.size)
        assertEquals("HDMI", out.get(0).name)
        assertEquals("AV", out.get(1).name)
    }

    @Test
    public open fun nullPrimaryFallsBackToSdkRows() {
        val sdk: MutableList<Array<Any>> = Collections.singletonList(row("VOD", -1, "TV"))
        assertSame(sdk, CoocaaSources.firstNonEmpty(null, sdk))
    }

    @Test
    public open fun primaryRowsWinWhenPresent() {
        val primary: MutableList<Array<Any>> = Collections.singletonList(row("HDMI", 1, "Console"))
        val sdk: MutableList<Array<Any>> = Collections.singletonList(row("AV", -1, "Video"))
        assertSame(primary, CoocaaSources.firstNonEmpty(primary, sdk))
    }

    @Test
    public open fun bothEmptyIsEmptyNotNull() {
        assertTrue(CoocaaSources.firstNonEmpty(null, null).isEmpty())
        assertTrue(CoocaaSources.parseAndSort(CoocaaSources.firstNonEmpty(null, null)).isEmpty())
    }

    @Test
    public open fun parseAndSortOrdersHdmiThenAvThenTuner() {
        val rows: MutableList<Array<Any>> =
            ArrayList(
                Arrays.asList(
                    row("VOD", -1, "TV"),
                    row("HDMI", 2, "HDMI2"),
                    row("AV", -1, "Video"),
                    row("HDMI", 1, "HDMI1"),
                )
            )
        val out: MutableList<CoocaaSources.Source> = CoocaaSources.parseAndSort(rows)
        assertEquals(
            Arrays.asList("HDMI", "HDMI", "AV", "VOD"),
            Arrays.asList(out.get(0).name, out.get(1).name, out.get(2).name, out.get(3).name),
        )
        // HDMI ports stay in port order.
        assertEquals(1, out.get(0).index)
        assertEquals(2, out.get(1).index)
    }

    @Test
    public open fun namelessRowsAreSkipped() {
        val rows: MutableList<Array<Any>> =
            Arrays.asList(row(null, 0, "ignored"), row("HDMI", 0, "HDMI1"))
        val out: MutableList<CoocaaSources.Source> = CoocaaSources.parseAndSort(rows)
        assertEquals(1, out.size)
        assertEquals("HDMI", out.get(0).name)
    }

    @Test
    public open fun emptyOrNullLabelDefaultsToName() {
        val out: MutableList<CoocaaSources.Source> =
            CoocaaSources.parseAndSort(Arrays.asList(row("HDMI", 0, ""), row("AV", -1, null)))
        assertEquals("HDMI", out.get(0).label)
        assertEquals("AV", out.get(1).label)
    }

    companion object {
        @JvmStatic
        private fun row(name: String?, index: Int, label: String?): Array<Any> {
            return arrayOf<Any?>(name, index, label) as Array<Any>
        }
    }
}
