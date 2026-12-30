package com.gathin.tvhome

import org.junit.Assert.*
import org.junit.Test

/**
 * Documents the wait_storage switch behaviour introduced for #4592.
 *
 * On TVs with adopted USB storage (Kodi, SmartTube, etc.) the launcher's first tile build can run
 * before the disk has mounted. PACKAGE_ADDED eventually brings the missing apps, but the dock shows
 * incomplete tiles and re-fills after mount. With wait_storage true, MainActivity registers for
 * ACTION_MEDIA_MOUNTED/ACTION_MEDIA_AVAILABLE and rebuilds tiles once after mount (or after a
 * 10-second timeout), eliminating the pop-in without blocking Home from appearing.
 *
 * The timeout value lives in the constant below; keep it in sync with MainActivity.
 */
public open class WaitStorageTest {

    @Test
    public open fun timeoutIs10Seconds() {
        // 10 s is long enough for USB adoption on slow media but short enough that Home
        // never feels stuck.  If you change the value here, change MainActivity too.
        assertEquals(10_000L, STORAGE_TIMEOUT_MS)
    }

    @Test
    public open fun timeoutIsPositive() {
        assertTrue("storage timeout must be > 0", STORAGE_TIMEOUT_MS > 0)
    }

    @Test
    public open fun timeoutIsUnder60Seconds() {
        // A TV whose disk never mounts should still build tiles within a minute.
        assertTrue(
            "storage timeout must be under 60 s, got " + STORAGE_TIMEOUT_MS + " ms",
            STORAGE_TIMEOUT_MS < 60_000L,
        )
    }

    companion object {
        @JvmField internal val STORAGE_TIMEOUT_MS: Long = 10_000L
    }
}
