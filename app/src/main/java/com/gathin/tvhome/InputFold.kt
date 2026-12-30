package com.gathin.tvhome

import android.media.tv.TvInputManager

object InputFold {
    // Keep HDMI inputs with unknown state visible. AV has no hotplug state.
    @JvmStatic
    fun folds(hdmi: Boolean, state: Int): Boolean =
        !hdmi || (state != -1 && state != TvInputManager.INPUT_STATE_CONNECTED)
}
