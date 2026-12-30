package com.gathin.tvhome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

public open class LauncherLocaleTest {
    @Test
    public open fun plainTagsBecomeLocales() {
        assertEquals("vi", LauncherLocale.parse("vi")!!.getLanguage())
        assertEquals("BR", LauncherLocale.parse("pt-BR")!!.getCountry())
        assertEquals("fil", LauncherLocale.parse(" fil ")!!.getLanguage())
    }

    @Test
    public open fun tagsWithScriptsAndExtensionsBecomeLocales() {
        assertEquals("Latn", LauncherLocale.parse("sr-Latn")!!.getScript())
        assertEquals("ar", LauncherLocale.parse("ar-EG-u-nu-latn")!!.getLanguage())
        assertEquals("latn", LauncherLocale.parse("ar-EG-u-nu-latn")!!.getUnicodeLocaleType("nu"))
    }

    @Test
    public open fun emptyOrMalformedTagsFollowTheTv() {
        assertNull(LauncherLocale.parse(""))
        assertNull(LauncherLocale.parse(null))
        assertNull(LauncherLocale.parse("Vietnamese"))
        assertNull(LauncherLocale.parse("vi_VN"))
        assertNull(LauncherLocale.parse("../vi"))
        assertNull(LauncherLocale.parse("vi-"))
        assertNull(LauncherLocale.parse("vi--VN"))
    }
}
