package com.gathin.tvhome

import java.util.Arrays
import java.util.Collections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

public open class PackageMapTest {
    @Test
    public open fun anEntryMapsItsPackageToItsAction() {
        val m: MutableMap<String, String> =
            Config.packageMap(
                Collections.singletonList(
                    "com.telekom.onetv.tv.pl=com.telekom.onetv.tv.pl.action.PROGRAM_GUIDE"
                )
            )
        assertEquals(
            "com.telekom.onetv.tv.pl.action.PROGRAM_GUIDE",
            m.get("com.telekom.onetv.tv.pl"),
        )
    }

    @Test
    public open fun spacesAroundTheHalvesAreTrimmed() {
        assertEquals(
            "a.ACTION",
            Config.packageMap(Collections.singletonList(" a.pkg = a.ACTION ")).get("a.pkg"),
        )
    }

    @Test
    public open fun entriesWithoutBothHalvesAreSkipped() {
        assertTrue(Config.packageMap(Arrays.asList("a.pkg", "=a.ACTION", "a.pkg=", "")).isEmpty())
    }

    @Test
    public open fun aValueMayContainAnEqualsSign() {
        assertEquals("a=b", Config.packageMap(Collections.singletonList("a.pkg=a=b")).get("a.pkg"))
    }

    @Test
    public open fun aLaterEntryForAPackageWins() {
        assertEquals(
            "second",
            Config.packageMap(Arrays.asList("a.pkg=first", "a.pkg=second")).get("a.pkg"),
        )
    }
}
