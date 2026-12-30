package com.gathin.tvhome

import android.graphics.drawable.Animatable

/**
 * The network pill's icon while a festive skin is on: a light that follows the connection. The
 * diya's flame and the jack-o'-lantern's candle both take the same calls from the Wi-Fi label code.
 */
internal interface FestiveLamp : Animatable {

    /** 0 puts the light out (offline); 1 to 4 is the signal strength. */
    fun setFlame(level: Int)

    /** A steady light (Ethernet) does not flicker. */
    fun setSteady(steady: Boolean)

    /** With reduced motion the light is still and changes are instant. */
    fun setReducedMotion(reducedMotion: Boolean)
}
