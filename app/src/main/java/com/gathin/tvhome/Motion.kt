package com.gathin.tvhome

import android.view.animation.Interpolator
import android.view.animation.PathInterpolator
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce

object Motion {
    const val REDUCED_MS = 90
    const val REDUCED_STIFFNESS = 15000f
    const val REDUCED_MIN_CHANGE = 2f

    @JvmField val GLIDE: Interpolator = PathInterpolator(.18f, .76f, .24f, 1f)
    @JvmField val LIFT: Interpolator = PathInterpolator(.18f, .86f, .29f, 1.10f)
    @JvmField val RELEASE: Interpolator = PathInterpolator(.28f, .12f, .34f, 1f)

    @JvmStatic fun lift(dock: Boolean, density: Float) = (if (dock) -5f else -4f) * density

    @JvmStatic
    fun reduce(spring: SpringAnimation) {
        spring.setSpring(
            SpringForce()
                .setStiffness(REDUCED_STIFFNESS)
                .setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY)
        )
        spring.setMinimumVisibleChange(REDUCED_MIN_CHANGE)
    }
}
