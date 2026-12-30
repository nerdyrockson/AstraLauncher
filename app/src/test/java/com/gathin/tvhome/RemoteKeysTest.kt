package com.gathin.tvhome

import android.accessibilityservice.AccessibilityService
import java.util.ArrayList
import java.util.Arrays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

public open class RemoteKeysTest {

    @Test
    public open fun inFrontMatchesTheTargetsPackageOnly() {
        assertTrue(RemoteKeys.inFront("com.vt.tv.tvcenter", "com.vt.tv.tvcenter"))
        assertTrue(
            RemoteKeys.inFront(
                "io.github.maxhayim.brightness/.QuickActivity",
                "io.github.maxhayim.brightness",
            )
        )
        assertFalse(RemoteKeys.inFront("com.vt.tv.tvcenter", "com.gathin.tvhome"))
        assertFalse(RemoteKeys.inFront("com.vt.tv.tvcenter", ""))
        assertFalse(RemoteKeys.inFront(null, "com.vt.tv.tvcenter"))
        assertFalse(
            RemoteKeys.inFront(
                "input:com.vt.source.external/.HdmiInputService/HW2",
                "com.vt.source.external",
            )
        )
    }

    // Both helpers pick a tap's target here, so InputKeyService cannot open the usual app over a
    // "front:" entry.
    @Test
    public open fun tapPicksTheFrontEntryOnlyWhileTheButtonsAppIsInFront() {
        val before: String = RemoteKeys.frontPackage
        try {
            RemoteKeys.frontPackage = "com.vt.tv.tvcenter"
            assertEquals(
                "guide:com.vt.tv.tvcenter",
                RemoteKeys.tap("com.vt.tv.tvcenter", "guide:com.vt.tv.tvcenter"),
            )
            assertEquals("com.vt.tv.tvcenter", RemoteKeys.tap("com.vt.tv.tvcenter", null))
            RemoteKeys.frontPackage = "com.gathin.tvhome"
            assertEquals(
                "com.vt.tv.tvcenter",
                RemoteKeys.tap("com.vt.tv.tvcenter", "guide:com.vt.tv.tvcenter"),
            )
            RemoteKeys.frontPackage = ""
            assertEquals(
                "com.vt.tv.tvcenter",
                RemoteKeys.tap("com.vt.tv.tvcenter", "guide:com.vt.tv.tvcenter"),
            )
            assertNull(RemoteKeys.tap(null, "guide:com.vt.tv.tvcenter"))
        } finally {
            RemoteKeys.frontPackage = before
        }
    }

    @Test
    public open fun frontEntriesAreReadApartFromTheRest() {
        val entries: MutableList<String> =
            Arrays.asList(
                "172:com.vt.tv.tvcenter",
                "front:172:guide:com.vt.tv.tvcenter",
                "front:scan:490:com.wbd.hbomax",
                "hold:172:a.b",
            )
        assertEquals(
            "com.vt.tv.tvcenter",
            RemoteKeys.parseAppKeys(entries, RemoteKeysTest::keyCode).get(172),
        )
        val front: MutableMap<Int, String> =
            RemoteKeys.parseFrontAppKeys(entries, RemoteKeysTest::keyCode)
        assertEquals(1, front.size)
        assertEquals("guide:com.vt.tv.tvcenter", front.get(172))
        assertEquals("com.wbd.hbomax", RemoteKeys.parseFrontAppScancodes(entries).get(490))
        assertTrue(RemoteKeys.parseAppScancodes(entries).isEmpty())
    }

    @Test
    public open fun guideTargetNamesItsPackage() {
        assertEquals("com.vt.tv.tvcenter", RemoteKeys.guidePackage("guide:com.vt.tv.tvcenter"))
        assertNull(RemoteKeys.guidePackage("guide:"))
        assertNull(RemoteKeys.guidePackage("com.vt.tv.tvcenter"))
        assertNull(RemoteKeys.guidePackage(null))
    }

    @Test
    public open fun keyNamesWorkLikeNumbers() {
        val keys: MutableMap<Int, String> =
            parse("KEYCODE_BUTTON_3:com.google.android.youtube.tv", "KEYCODE_NOT_A_KEY:a.b")
        assertEquals(1, keys.size)
        assertEquals("com.google.android.youtube.tv", keys.get(190))
    }

    @Test
    public open fun keycodeAndPackage() {
        val keys: MutableMap<Int, String> =
            parse("190:com.google.android.youtube.tv", " 193 : com.netflix.ninja ")
        assertEquals(2, keys.size)
        assertEquals("com.google.android.youtube.tv", keys.get(190))
        assertEquals("com.netflix.ninja", keys.get(193))
    }

    @Test
    public open fun badEntriesAreSkipped() {
        val keys: MutableMap<Int, String> =
            parse(
                "com.google.android.youtube.tv",
                "youtube:com.google.android.youtube.tv",
                "190:",
                "",
            )
        assertTrue(keys.isEmpty())
    }

    @Test
    public open fun theLastEntryForAKeycodeWins() {
        val keys: MutableMap<Int, String> = parse("190:a.b", "190:c.d")
        assertEquals("c.d", keys.get(190))
    }

    @Test
    public open fun scancodeEntries() {
        val entries: MutableList<String> =
            Arrays.asList(
                "scan:490:com.wbd.hbomax",
                " scan : 491 : a.b ",
                "scan:x:a.b",
                "scan:12:",
                "190:c.d",
                "scan:491:e.f",
            )
        val scans: MutableMap<Int, String> = RemoteKeys.parseAppScancodes(entries)
        assertEquals(2, scans.size)
        assertEquals("com.wbd.hbomax", scans.get(490))
        assertEquals("e.f", scans.get(491))
        // scancodes are decimal: getevent's hex form is skipped
        assertTrue(RemoteKeys.parseAppScancodes(Arrays.asList("scan:1ea:a.b")).isEmpty())
        // and the keycode parser leaves scancode entries alone
        assertEquals(1, parse(*entries.toTypedArray()).size)
    }

    @Test
    public open fun inputTargets() {
        val hdmi: String = "com.tcl.tvinput/.passthroughinput.TvPassThroughService/HW1413743104"
        val keys: MutableMap<Int, String> = parse("4062:input:" + hdmi)
        assertEquals(hdmi, RemoteKeys.inputId(keys.get(4062)))
        assertEquals(
            hdmi,
            RemoteKeys.inputId(
                RemoteKeys.parseAppScancodes(java.util.Arrays.asList("scan:586:input:" + hdmi))
                    .get(586)
            ),
        )
        assertEquals(null, RemoteKeys.inputId("com.netflix.ninja"))
        assertEquals(null, RemoteKeys.inputId("input: "))
    }

    @Test
    public open fun holdEntriesGetTheirOwnMap() {
        val holds: MutableMap<Int, String> =
            parseHold(
                "hold:KEYCODE_BUTTON_8:org.xbmc.kodi",
                " hold:190:a.b ",
                "hold:KEYCODE_NOT_A_KEY:x.y",
                "hold:195:",
                "190:c.d",
                "hold:scan:490:d.e",
                "hold:",
            )
        assertEquals(2, holds.size)
        assertEquals("org.xbmc.kodi", holds.get(195))
        assertEquals("a.b", holds.get(190))
        // the normal parser leaves hold entries alone
        assertTrue(parse("hold:190:a.b").isEmpty())
    }

    @Test
    public open fun holdScancodeEntries() {
        val scans: MutableMap<Int, String> =
            RemoteKeys.parseHoldAppScancodes(
                Arrays.asList(
                    "hold:scan:490:com.wbd.hbomax",
                    "hold:scan:491:",
                    "hold:190:a.b",
                    "scan:492:c.d",
                )
            )
        assertEquals(1, scans.size)
        assertEquals("com.wbd.hbomax", scans.get(490))
    }

    @Test
    public open fun holdTimePicksTheHoldApp() {
        assertEquals("hold.app", RemoteKeys.target("app", "hold.app", RemoteKeys.HOLD_MS))
        assertEquals("hold.app", RemoteKeys.target("app", "hold.app", 5000))
        assertEquals("app", RemoteKeys.target("app", "hold.app", RemoteKeys.HOLD_MS - 1))
        assertEquals("app", RemoteKeys.target("app", null, 5000))
        assertNull(RemoteKeys.target(null, "hold.app", 0))
    }

    @Test
    public open fun inputsTargetKeptForAScancode() {
        val scans: MutableMap<Int, String> =
            RemoteKeys.parseAppScancodes(Arrays.asList("scan:365:inputs"))
        assertEquals(RemoteKeys.INPUTS, scans.get(365))
        assertNull(RemoteKeys.inputId(RemoteKeys.INPUTS))
    }

    @Test
    public open fun actionWordsAreTargets() {
        val keys: MutableMap<Int, String> = parse("190:mute", "KEYCODE_BUTTON_8:screensaver")
        assertEquals("mute", keys.get(190))
        assertEquals("screensaver", keys.get(195))
        assertEquals("sleep", parseHold("hold:190:sleep").get(190))
        for (word: String in
            arrayOf<String>(
                "back",
                "home",
                "recents",
                "mute",
                "sleep",
                "screensaver",
                "settings",
                "wifi",
                "library",
                "ignore",
                "notifications",
            )) {
            assertTrue(word, RemoteKeys.isAction(word))
        }
        assertFalse(RemoteKeys.isAction("com.netflix.ninja"))
        assertFalse(
            RemoteKeys.isAction("input:com.tcl.tvinput/.passthroughinput.TvPassThroughService/HW1")
        )
        assertFalse(RemoteKeys.isAction("Mute"))
    }

    @Test
    public open fun globalActions() {
        assertEquals(AccessibilityService.GLOBAL_ACTION_BACK, RemoteKeys.globalAction("back", 26))
        assertEquals(AccessibilityService.GLOBAL_ACTION_HOME, RemoteKeys.globalAction("home", 26))
        assertEquals(
            AccessibilityService.GLOBAL_ACTION_RECENTS,
            RemoteKeys.globalAction("recents", 26),
        )
        // The system opens its own notification panel (the Google TV dashboard): an app may not
        // start that activity.
        assertEquals(
            AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS,
            RemoteKeys.globalAction("notifications", 26),
        )
        assertEquals(
            AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN,
            RemoteKeys.globalAction("sleep", 28),
        )
        // No lock-screen action before Android 9: the key is consumed and nothing happens.
        assertEquals(0, RemoteKeys.globalAction("sleep", 27))
        assertEquals(0, RemoteKeys.globalAction("mute", 34))
        assertEquals(0, RemoteKeys.globalAction("com.netflix.ninja", 34))
    }

    @Test
    public open fun anInputTargetIsNotAnActivity() {
        // Its id has slashes, but it must reach the passthrough branch, not
        // ComponentName.unflattenFromString().
        assertFalse(
            RemoteKeys.isActivity(
                "input:com.tcl.tvinput/.passthroughinput.TvPassThroughService/HW1413744640"
            )
        )
        assertTrue(RemoteKeys.isActivity("io.github.maxhayim.brightness/.QuickActivity"))
        assertFalse(RemoteKeys.isActivity("com.netflix.ninja"))
        assertFalse(RemoteKeys.isActivity("/.QuickActivity"))
        assertFalse(RemoteKeys.isActivity(null))
    }

    /** Presses with a timer the test runs by hand, and the targets they open. */
    private final class Remote {
        @JvmField internal val holds: MutableList<Runnable> = ArrayList()

        @JvmField internal val opened: MutableList<String> = ArrayList()

        @JvmField
        internal val presses: RemoteKeys.Presses =
            RemoteKeys.Presses(
                object : RemoteKeys.Presses.Timer {
                    public override fun post(hold: Runnable, delayMs: Long) {
                        holds.add(hold)
                    }

                    public override fun cancel(hold: Runnable) {
                        holds.remove(hold)
                    }
                }
            )

        internal fun down(button: String, at: Long, holdApp: String) {
            presses.down(button, at, 0, holdApp, this, opened::add)
        }

        /** A DOWN as one of the two helpers sees it; what it opens is noted with its name. */
        internal fun down(helper: String, button: String, at: Long, holdApp: String) {
            presses.down(
                button,
                at,
                0,
                holdApp,
                helper,
                { target -> opened.add(helper + ": " + target) },
            )
        }

        internal fun up(button: String, at: Long, downTime: Long, app: String?, holdApp: String?) {
            presses.up(button, at, downTime, false, app, holdApp, opened::add)
        }

        /** HOLD_MS has passed: every hold still pending fires. */
        internal fun holdTimeout() {
            for (hold: Runnable in ArrayList(holds)) hold.run()
            holds.clear()
        }
    }

    @Test
    public open fun chordedKeysKeepTheirOwnHold() {
        val remote: Remote = Remote()
        remote.down("1:190:0", 1000, "a.hold")
        remote.down("1:191:0", 1100, "b.hold")
        // A is released reporting B's down time; it is still A's tap, and only A's hold is
        // cancelled.
        remote.up("1:190:0", 1200, 1100, "a.tap", "a.hold")
        remote.holdTimeout()
        remote.up("1:191:0", 1700, 1100, "b.tap", "b.hold")
        assertEquals(Arrays.asList("a.tap", "b.hold"), remote.opened)
    }

    @Test
    public open fun holdsOnTwoDevicesStayApart() {
        val remote: Remote = Remote()
        remote.down("1:190:0", 1000, "hold")
        remote.holdTimeout()
        remote.down("2:190:0", 1000, "hold")
        remote.holdTimeout()
        remote.up("1:190:0", 1800, 1000, "tap", "hold")
        remote.up("2:190:0", 1900, 1000, "tap", "hold")
        assertEquals(Arrays.asList("hold", "hold"), remote.opened)
    }

    @Test
    public open fun bothServicesAnswerEachPressOnce() {
        val remote: Remote = Remote()
        // A tap, each event delivered to both services, in either order.
        remote.down("1:190:0", 1000, "hold")
        remote.down("1:190:0", 1000, "hold")
        remote.up("1:190:0", 1100, 1000, "tap", "hold")
        remote.up("1:190:0", 1100, 1000, "tap", "hold")
        // A hold, with the second service's DOWN arriving after the hold fired.
        remote.down("1:190:0", 2000, "hold")
        remote.holdTimeout()
        remote.down("1:190:0", 2000, "hold")
        remote.up("1:190:0", 2800, 2000, "tap", "hold")
        remote.up("1:190:0", 2800, 2000, "tap", "hold")
        assertEquals(Arrays.asList("tap", "hold"), remote.opened)
        assertTrue(remote.holds.isEmpty())
    }

    @Test
    public open fun aCanceledUpOpensNothingAndDropsTheHold() {
        val remote: Remote = Remote()
        remote.down("1:190:0", 1000, "hold")
        remote.presses.up("1:190:0", 1200, 1000, true, "tap", "hold", remote.opened::add)
        remote.holdTimeout()
        assertTrue(remote.opened.isEmpty())
    }

    @Test
    public open fun aTapIsNotHeld() {
        val remote: Remote = Remote()
        remote.down("1:3:0", 1000, "hold")
        remote.up("1:3:0", 1217, 1000, null, "hold")
        assertFalse(remote.presses.held("1:3:0"))
    }

    @Test
    public open fun aPressIsHeldOnceItsHoldRanWhateverItsReleaseReports() {
        // Home held, its hold runs, then a D-pad key goes down at 1550: Home's UP can report that
        // down time.
        val chorded: Remote = Remote()
        chorded.down("1:3:0", 1000, "hold")
        assertFalse(chorded.presses.held("1:3:0"))
        chorded.holdTimeout()
        assertTrue(chorded.presses.held("1:3:0"))
        chorded.up("1:3:0", 1600, 1550, null, "hold")
        assertTrue(chorded.presses.held("1:3:0"))
        // Released after 490 ms, but the timer ran before that UP was delivered.
        val late: Remote = Remote()
        late.down("1:3:0", 1000, "hold")
        late.holdTimeout()
        late.up("1:3:0", 1490, 1000, null, "hold")
        assertTrue(late.presses.held("1:3:0"))
        assertEquals(Arrays.asList("hold"), late.opened)
    }

    @Test
    public open fun aReleaseAtTheDeadlineAheadOfTheTimerIsHeld() {
        val remote: Remote = Remote()
        remote.down("1:3:0", 1000, "hold")
        remote.up("1:3:0", 1000 + RemoteKeys.HOLD_MS, 1000, null, "hold")
        assertTrue(remote.presses.held("1:3:0"))
        assertEquals(Arrays.asList("hold"), remote.opened)
    }

    @Test
    public open fun theNextPressStartsUnheld() {
        val remote: Remote = Remote()
        remote.down("1:3:0", 1000, "hold")
        remote.holdTimeout()
        remote.up("1:3:0", 1800, 1000, null, "hold")
        remote.down("1:3:0", 2000, "hold")
        assertFalse(remote.presses.held("1:3:0"))
        remote.up("1:3:0", 2100, 2000, null, "hold")
        assertFalse(remote.presses.held("1:3:0"))
    }

    @Test
    public open fun aReleaseWithoutItsDownIsHeldByTheEventsDownTime() {
        val remote: Remote = Remote()
        assertFalse(remote.presses.held("1:3:0"))
        remote.up("1:3:0", 1700, 1000, null, "hold")
        assertTrue(remote.presses.held("1:3:0"))
        // The earlier held press must not make this tap read as held.
        remote.up("1:3:0", 2100, 2000, null, "hold")
        assertFalse(remote.presses.held("1:3:0"))
    }

    @Test
    public open fun aHelperUnboundBeforeTheHoldCancelsIt() {
        val remote: Remote = Remote()
        remote.down("home", "1:190:0", 1000, "hold")
        remote.presses.release("home")
        remote.presses.release("home")
        // onUnbind, then onDestroy
        remote.holdTimeout()
        assertTrue(remote.opened.isEmpty())
        assertTrue(remote.holds.isEmpty())
    }

    @Test
    public open fun losingOneHelperLeavesTheHoldWithTheOther() {
        val remote: Remote = Remote()
        remote.down("home", "1:190:0", 1000, "hold")
        remote.down("input", "1:190:0", 1000, "hold")
        remote.presses.release("home")
        remote.holdTimeout()
        remote.up("1:190:0", 1800, 1000, "tap", "hold")
        assertEquals(Arrays.asList("input: hold"), remote.opened)
    }

    @Test
    public open fun losingOneHelperKeepsTheOthersTap() {
        val remote: Remote = Remote()
        remote.down("home", "1:190:0", 1000, "hold")
        remote.down("input", "1:190:0", 1000, "hold")
        remote.presses.release("input")
        remote.up("1:190:0", 1200, 1000, "tap", "hold")
        remote.holdTimeout()
        assertEquals(Arrays.asList("tap"), remote.opened)
    }

    @Test
    public open fun aHelperThatStopsFilteringReleasesItsHold() {
        // gamepad_passthrough drops the key filter when a controller connects: the UP never reaches
        // that helper.
        val remote: Remote = Remote()
        remote.down("home", "1:190:0", 1000, "hold")
        remote.down("input", "1:190:0", 1000, "hold")
        remote.presses.release("home")
        remote.presses.release("input")
        remote.holdTimeout()
        assertTrue(remote.opened.isEmpty())
    }

    @Test
    public open fun anUpAfterTheHoldWasReleasedOpensNothing() {
        val remote: Remote = Remote()
        remote.down("home", "1:190:0", 1000, "hold")
        remote.presses.release("home")
        remote.up("1:190:0", 1200, 1000, "tap", "hold")
        remote.holdTimeout()
        // The next press is answered as usual.
        remote.down("home", "1:190:0", 2000, "hold")
        remote.up("1:190:0", 2100, 2000, "tap", "hold")
        assertEquals(Arrays.asList("tap"), remote.opened)
    }

    @Test
    public open fun releasingAHelperLeavesAnotherButtonsHoldAlone() {
        val remote: Remote = Remote()
        remote.down("home", "1:190:0", 1000, "a.hold")
        remote.down("input", "1:191:0", 1100, "b.hold")
        remote.presses.release("home")
        remote.holdTimeout()
        assertEquals(Arrays.asList("input: b.hold"), remote.opened)
    }

    @Test
    public open fun anUpWithoutItsDownUsesTheEventsDownTime() {
        val remote: Remote = Remote()
        remote.up("1:190:0", 1100, 1000, "tap", "hold")
        remote.up("1:191:0", 1700, 1000, "tap", "hold")
        assertEquals(Arrays.asList("tap", "hold"), remote.opened)
    }

    @Test
    public open fun menuReleasedTakesXiaomisInjectedShortPress() {
        // ACTION_DOWN 0, ACTION_UP 1; FLAG_CANCELED 0x20, FLAG_CANCELED_LONG_PRESS 0x100,
        // FLAG_FROM_SYSTEM 0x8.
        assertTrue(RemoteKeys.menuReleased(1, 0))
        assertTrue(RemoteKeys.menuReleased(1, 0x8))
        assertTrue(RemoteKeys.menuReleased(1, RemoteKeys.XIAOMI_SHORT_MENU_FLAGS))
        assertFalse(RemoteKeys.menuReleased(0, 0))
        assertFalse(RemoteKeys.menuReleased(0, RemoteKeys.XIAOMI_SHORT_MENU_FLAGS))
        // A cancelled press elsewhere, long press or not, still opens nothing.
        assertFalse(RemoteKeys.menuReleased(1, 0x20))
        assertFalse(RemoteKeys.menuReleased(1, 0x20 or 0x100 or 0x8))
        assertFalse(RemoteKeys.menuReleased(1, RemoteKeys.XIAOMI_SHORT_MENU_FLAGS and 0x4000.inv()))
    }

    @Test
    public open fun channelKeysAreChannelUpAndDownOnly() {
        assertTrue(RemoteKeys.isChannelKey(166))
        // KEYCODE_CHANNEL_UP
        assertTrue(RemoteKeys.isChannelKey(167))
        // KEYCODE_CHANNEL_DOWN
        assertFalse(RemoteKeys.isChannelKey(170))
        // KEYCODE_TV
        assertFalse(RemoteKeys.isChannelKey(24))
        // KEYCODE_VOLUME_UP
    }

    @Test
    public open fun aHoldRightAfterAReleaseRunsOnce() {
        // When the DOWN of a new press has the same event time as the previous UP, the old
        // press.downAt > press.upAt guard read "DOWN not seen" and opened the hold a second time
        // using the stale downAt from the prior press (#4920). The sawDown flag fixes it.
        val remote: Remote = Remote()
        remote.down("1:190:0", 1000, "hold")
        remote.holdTimeout()
        remote.up("1:190:0", 1800, 1000, "tap", "hold")
        remote.down("1:190:0", 1800, "hold")
        // same time as the UP above
        remote.holdTimeout()
        remote.up("1:190:0", 2600, 1800, "tap", "hold")
        assertEquals(Arrays.asList("hold", "hold"), remote.opened)
    }

    @Test
    public open fun aTapRightAfterAReleaseRunsOnce() {
        // Same edge case for a tap: DOWN at the same time as the previous UP should open once.
        val remote: Remote = Remote()
        remote.down("1:190:0", 1000, "hold")
        remote.up("1:190:0", 1100, 1000, "tap", "hold")
        remote.down("1:190:0", 1100, "hold")
        // same time as the UP above
        remote.up("1:190:0", 1200, 1100, "tap", "hold")
        assertEquals(Arrays.asList("tap", "tap"), remote.opened)
    }

    companion object {
        // Key names resolved by a stand-in: android.view.KeyEvent isn't available in JVM tests.
        @JvmStatic
        private fun keyCode(name: String): Int {
            if (name.equals("KEYCODE_BUTTON_3")) return 190
            if (name.equals("KEYCODE_BUTTON_8")) return 195
            return 0
        }

        @JvmStatic
        private fun parse(vararg entries: String): MutableMap<Int, String> {
            return RemoteKeys.parseAppKeys(Arrays.asList(*entries), RemoteKeysTest::keyCode)
        }

        @JvmStatic
        private fun parseHold(vararg entries: String): MutableMap<Int, String> {
            return RemoteKeys.parseHoldAppKeys(Arrays.asList(*entries), RemoteKeysTest::keyCode)
        }
    }
}
