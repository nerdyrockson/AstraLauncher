package com.gathin.tvhome

import android.content.ComponentCallbacks2

/** Never drop visible Home artwork in response to memory pressure. */
object MemoryTrimPolicy {
    @JvmStatic
    fun shouldRelease(level: Int, homeStarted: Boolean) =
        !homeStarted &&
            (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
}
