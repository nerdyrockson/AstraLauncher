package com.gathin.tvhome

import java.util.Arrays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class WallpaperCaptionsTest {

    @Test
    public open fun readsFilenameTabName() {
        val names: MutableMap<String, String> =
            WallpaperCaptions.parse(
                Arrays.asList(
                    "001.jpg\tRed Spider Nebula · Hubble",
                    "002.jpg\t  Falcon 9 at sunset  ",
                )
            )
        assertEquals("Red Spider Nebula · Hubble", names.get("001.jpg"))
        assertEquals("Falcon 9 at sunset", names.get("002.jpg"))
    }

    @Test
    public open fun skipsCommentsBlankAndMalformedLines() {
        val names: MutableMap<String, String> =
            WallpaperCaptions.parse(
                Arrays.asList(
                    "# captions for the collection",
                    "",
                    "   ",
                    "no-tab-here.jpg Dusk",
                    "\tno file",
                    "003.jpg\t",
                    null,
                )
            )
        assertTrue(names.isEmpty())
    }

    @Test
    public open fun cutsVeryLongNames() {
        val longName: StringBuilder = StringBuilder()
        run {
            var i: Int = 0
            while (i < 30) {
                longName.append("word ")
                i++
            }
        }
        val names: MutableMap<String, String> =
            WallpaperCaptions.parse(Arrays.asList("004.jpg\t" + longName))
        assertTrue(names.get("004.jpg")!!.length <= WallpaperCaptions.MAX_LENGTH)
    }

    @Test
    public open fun laterLineWinsForTheSameFile() {
        val names: MutableMap<String, String> =
            WallpaperCaptions.parse(Arrays.asList("005.jpg\tOld", "005.jpg\tNew"))
        assertEquals("New", names.get("005.jpg"))
        assertFalse(names.containsKey("006.jpg"))
    }

    @Test
    public open fun aByteOrderMarkBeforeTheFirstLineIsDropped() {
        val names: MutableMap<String, String> =
            WallpaperCaptions.parse(Arrays.asList("\uFEFF001.jpg\tDusk", "002.jpg\tDawn"))
        assertEquals("Dusk", names.get("001.jpg"))
        assertEquals("Dawn", names.get("002.jpg"))
    }

    @Test
    public open fun missingFolderHasNoNames() {
        assertTrue(WallpaperCaptions.read(null).isEmpty())
    }
}
