package com.gathin.tvhome

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public open class HomeKeyServiceTest {

    @Test
    public open fun aKeyOnHomeWithNoHelperBoundDoesNothing() {
        HomeKeyService.running = null
        HomeKeyService.keyOnHome()
    }

    @Test
    public open fun aTapIsAShortPress() {
        assertTrue(HomeKeyService.isShortPress(1_000, 1_120, 400))
    }

    @Test
    public open fun holdingPastTheTimeoutIsALongPress() {
        assertFalse(HomeKeyService.isShortPress(1_000, 1_400, 400))
        assertFalse(HomeKeyService.isShortPress(1_000, 3_000, 400))
    }

    // home_long_press_home with "hold:KEYCODE_HOME:notifications" in app_keys and no tap entry for
    // Home.
    @Test
    public open fun aHoldOnlyHomeEntryLeavesTheTapToHome() {
        assertTrue(HomeKeyService.holdOnlyHome(true, KeyEvent.KEYCODE_HOME, null, "notifications"))
    }

    @Test
    public open fun aHomeEntryWithATapTargetIsRemoteKeysOwn() {
        assertFalse(
            HomeKeyService.holdOnlyHome(
                true,
                KeyEvent.KEYCODE_HOME,
                "com.netflix.ninja",
                "notifications",
            )
        )
    }

    @Test
    public open fun aHoldOnlyEntryOnAnotherKeyStillSwallowsItsTap() {
        assertFalse(HomeKeyService.holdOnlyHome(true, KeyEvent.KEYCODE_PROG_YELLOW, null, "sleep"))
    }

    @Test
    public open fun withoutTheSwitchAHoldOnlyHomeEntryIsRemoteKeysOwn() {
        assertFalse(
            HomeKeyService.holdOnlyHome(false, KeyEvent.KEYCODE_HOME, null, "notifications")
        )
    }

    @Test
    public open fun homeWithNoHoldEntryIsNotHoldOnly() {
        assertFalse(HomeKeyService.holdOnlyHome(true, KeyEvent.KEYCODE_HOME, null, null))
    }

    @Test
    public open fun firstBindOfANewBootProbes() {
        assertTrue(HomeKeyService.firstBindAfterBoot(12, 11, SOON))
        assertTrue(HomeKeyService.firstBindAfterBoot(1, -1, SOON))
    }

    @Test
    public open fun aRebindInTheSameBootDoesNot() {
        assertFalse(HomeKeyService.firstBindAfterBoot(12, 12, SOON))
    }

    @Test
    public open fun aBindLongAfterBootDoesNot() {
        assertFalse(HomeKeyService.firstBindAfterBoot(12, 11, HomeKeyService.BOOT_WINDOW_MS))
    }

    @Test
    public open fun noBootCountMeansNoProbe() {
        assertFalse(HomeKeyService.firstBindAfterBoot(-1, -1, SOON))
    }

    @Test
    public open fun liveTvBeforeAnyKeyGoesHome() {
        assertTrue(HomeKeyService.powerOnRedirect(TV, TV, SOON, HomeKeyService.BOOT_WINDOW_MS))
    }

    @Test
    public open fun otherAppsAndInputsAreLeftAlone() {
        assertFalse(
            HomeKeyService.powerOnRedirect(
                TV,
                "com.netflix.ninja",
                SOON,
                HomeKeyService.BOOT_WINDOW_MS,
            )
        )
        assertFalse(HomeKeyService.powerOnRedirect(TV, null, SOON, HomeKeyService.BOOT_WINDOW_MS))
    }

    @Test
    public open fun afterAKeyOrTheWindowLiveTvStays() {
        assertFalse(HomeKeyService.powerOnRedirect(TV, TV, SOON, 0))
        assertFalse(
            HomeKeyService.powerOnRedirect(
                TV,
                TV,
                HomeKeyService.BOOT_WINDOW_MS,
                HomeKeyService.BOOT_WINDOW_MS,
            )
        )
    }

    @Test
    public open fun offMeansNothing() {
        assertFalse(HomeKeyService.powerOnRedirect("", TV, SOON, HomeKeyService.BOOT_WINDOW_MS))
    }

    @Test
    public open fun alwaysGoesHomeAfterScreenOnUntilAKey() {
        assertTrue(HomeKeyService.stillArmed(SOON, SOON + HomeKeyService.SCREEN_ON_WINDOW_MS))
        assertFalse(HomeKeyService.stillArmed(SOON, 0))
    }

    @Test
    public open fun stockHomeLookupCoversVendorHomeCategories() {
        // Coocaa OS declares its home under HOME.CC / HOME.CC_MAIN and never under CATEGORY_HOME
        // (#1351).
        assertEquals(3, HomeKeyService.STOCK_HOME_CATEGORIES.size)
        assertEquals("android.intent.category.HOME", HomeKeyService.STOCK_HOME_CATEGORIES[0])
        assertEquals("android.intent.category.HOME.CC", HomeKeyService.STOCK_HOME_CATEGORIES[1])
        assertEquals(
            "android.intent.category.HOME.CC_MAIN",
            HomeKeyService.STOCK_HOME_CATEGORIES[2],
        )
    }

    @Test
    public open fun bootHomeComesFromTheHomepagePackageNotTheClassPrefix() {
        // #1351: the boot activity com.coocaa.homepage.vast.HomePageActivity does not start with
        // the
        // stock package com.tianci.movieplatform, yet persist.service.homepage.pkg names that
        // package.
        assertEquals(
            "com.coocaa.homepage.vast.HomePageActivity",
            HomeKeyService.bootHomeActivity(
                "com.tianci.movieplatform",
                "com.coocaa.homepage.vast.HomePageActivity",
                "com.tianci.movieplatform",
            ),
        )
    }

    @Test
    public open fun aBootHomeForAnotherPackageIsLeftOut() {
        assertEquals(
            "",
            HomeKeyService.bootHomeActivity(
                "com.other.stuff",
                "com.coocaa.homepage.vast.HomePageActivity",
                "com.tianci.movieplatform",
            ),
        )
    }

    @Test
    public open fun noHomepagePairNamesNoBootHome() {
        assertEquals(
            "",
            HomeKeyService.bootHomeActivity(
                "",
                "com.coocaa.homepage.vast.HomePageActivity",
                "com.tianci.movieplatform",
            ),
        )
        assertEquals(
            "",
            HomeKeyService.bootHomeActivity(
                "com.tianci.movieplatform",
                "",
                "com.tianci.movieplatform",
            ),
        )
        assertEquals("", HomeKeyService.bootHomeActivity(null, null, "com.tianci.movieplatform"))
    }

    @Test
    public open fun looksAgainOnlyWhileTheStockHomeKeptTheScreen() {
        assertTrue(HomeKeyService.redirectAgain(false, false, 2))
        assertFalse(HomeKeyService.redirectAgain(true, false, 2))
        assertFalse(HomeKeyService.redirectAgain(false, true, 2))
        assertFalse(HomeKeyService.redirectAgain(false, false, 0))
    }

    @Test
    public open fun voiceSearchResultsInTheStockHomeStay() {
        val stock: String = "com.google.android.apps.tv.launcherx"
        assertTrue(HomeKeyService.opensStockHome(HomeKeyService.ASSISTANT_PACKAGE, stock))
        assertTrue(HomeKeyService.opensStockHome(stock, stock))
        assertFalse(HomeKeyService.opensStockHome("com.google.android.youtube.tv", stock))
        assertTrue(HomeKeyService.deepLinked(SOON, SOON + HomeKeyService.DEEP_LINK_WINDOW_MS))
    }

    @Test
    public open fun aStockHomeLongAfterADeepLinkIsSentBack() {
        assertFalse(
            HomeKeyService.deepLinked(
                SOON + HomeKeyService.DEEP_LINK_WINDOW_MS,
                SOON + HomeKeyService.DEEP_LINK_WINDOW_MS,
            )
        )
        assertFalse(HomeKeyService.deepLinked(SOON, 0))
    }

    @Test
    public open fun theBurstIsShorterThanTheDeepLinkWindow() {
        assertTrue(HomeKeyService.DEEP_LINK_BURST_MS < HomeKeyService.DEEP_LINK_WINDOW_MS)
        assertTrue(HomeKeyService.STOCK_HOME_DELAY_MS < 500)
    }

    companion object {
        private val SOON: Long = 45_000L

        private val TV: String = "com.mediatek.wwtv.tvcenter"
    }
}
