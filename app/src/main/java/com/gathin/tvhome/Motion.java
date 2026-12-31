package com.gathin.tvhome;

import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/** Reduced motion (config.xml reduced_motion): the one spring and the one time limit every animation uses then. */
final class Motion {

    /** The longest any reduced-motion animation runs, in milliseconds. */
    static final int REDUCED_MS = 90;
    /** Critically damped (no bounce) and stiff enough that any move, even across the screen, settles in 5 frames. */
    static final float REDUCED_STIFFNESS = 15000f;
    /** The spring stops once it is within this many pixels of its target. */
    static final float REDUCED_MIN_CHANGE = 2f;

    // Curves are reused across focus events. Avoid constructing a new interpolator per tile.
    static final android.view.animation.Interpolator GLIDE =
            new android.view.animation.PathInterpolator(.18f,.76f,.24f,1f);
    static final android.view.animation.Interpolator LIFT =
            new android.view.animation.PathInterpolator(.18f,.86f,.29f,1.10f);
    static final android.view.animation.Interpolator RELEASE =
            new android.view.animation.PathInterpolator(.28f,.12f,.34f,1f);

    static final android.view.animation.Interpolator SMOOTH =
            new android.view.animation.PathInterpolator(.35f,.04f,.2f,1f);
    static final android.view.animation.Interpolator SNAP =
            new android.view.animation.PathInterpolator(.1f,.88f,.18f,1f);
    static final android.view.animation.Interpolator BOUNCE =
            new android.view.animation.PathInterpolator(.2f,.95f,.33f,1.32f);

    static float lift(boolean dock, float density) {
        return (dock ? -5f : -4f) * density;
    }

    private Motion() {
    }

    static void reduce(SpringAnimation spring) {
        spring.setSpring(new SpringForce().setStiffness(REDUCED_STIFFNESS).setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY));
        spring.setMinimumVisibleChange(REDUCED_MIN_CHANGE);
    }
}
