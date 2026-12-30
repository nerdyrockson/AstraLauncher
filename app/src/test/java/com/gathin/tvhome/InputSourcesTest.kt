package com.gathin.tvhome

import java.util.Arrays
import java.util.Collections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

public open class InputSourcesTest {
    @Test
    public open fun mapsTheLastInputComponent() {
        assertEquals(
            Integer.valueOf(25),
            InputSources.mapped(Collections.singletonList("HW7=25"), "service/.Hdmi/HW7"),
        )
    }

    @Test
    public open fun trimsMappingWhitespace() {
        assertEquals(
            Integer.valueOf(25),
            InputSources.mapped(Collections.singletonList(" HW7 = 25 "), "service/.Hdmi/HW7"),
        )
    }

    @Test
    public open fun aDashHidesAnInput() {
        assertEquals(
            Integer.valueOf(-1),
            InputSources.mapped(Collections.singletonList("HW8=-"), "service/.Hdmi/HW8"),
        )
    }

    @Test
    public open fun anUnknownOrMalformedInputIsNotMapped() {
        assertNull(InputSources.mapped(Arrays.asList("HW5=23", "HW7=nope"), "service/.Hdmi/HW6"))
        assertNull(InputSources.mapped(Collections.singletonList("HW7=nope"), "service/.Hdmi/HW7"))
        assertNull(InputSources.mapped(null, "service/.Hdmi/HW7"))
    }

    @Test
    public open fun anActivityIsAComponentAndAnActionIsNot() {
        assertTrue(InputSources.isComponent("com.xiaomi.mitv.tvplayer/.ExternalSourceActivity"))
        assertTrue(
            InputSources.isComponent(
                "com.xiaomi.mitv.tvplayer/com.xiaomi.mitv.tvplayer.ExternalSourceActivity"
            )
        )
        assertFalse(InputSources.isComponent("com.xgimi.action.hdmiPlayer"))
        assertFalse(InputSources.isComponent("com.xiaomi.mitv.tvplayer.EXTSRC_PLAY"))
        assertFalse(InputSources.isComponent(""))
        assertFalse(InputSources.isComponent(null))
        assertFalse(InputSources.isComponent("/.Activity"))
        assertFalse(InputSources.isComponent("com.example/"))
        assertFalse(InputSources.isComponent("a/b/c"))
    }
}
