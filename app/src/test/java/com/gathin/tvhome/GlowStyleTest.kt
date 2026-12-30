package com.gathin.tvhome

import org.junit.Assert.assertEquals
import org.junit.Test

/** glow_style from config.xml or a theme: horizon by name, radial for anything else. */
public open class GlowStyleTest {

    @Test
    public open fun horizonByNameAnyCase() {
        assertEquals(Config.GLOW_HORIZON, Config.glowStyle("horizon"))
        assertEquals(Config.GLOW_HORIZON, Config.glowStyle(" Horizon "))
    }

    @Test
    public open fun anythingElseIsRadial() {
        assertEquals(Config.GLOW_RADIAL, Config.glowStyle("radial"))
        assertEquals(Config.GLOW_RADIAL, Config.glowStyle(""))
        assertEquals(Config.GLOW_RADIAL, Config.glowStyle(null))
        assertEquals(Config.GLOW_RADIAL, Config.glowStyle("aurora"))
    }
}
