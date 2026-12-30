package androidx.dynamicanimation.animation

/**
 * Test helper in the library's own package, for the package-private stepping SpringAnimation does
 * on each frame: counts the frames a spring needs to come to rest after a move, with the threshold
 * SpringAnimation derives from setMinimumVisibleChange.
 */
public final class SpringFrames {

    private constructor() {}

    companion object {
        @JvmStatic
        public fun toSettle(
            stiffness: Float,
            dampingRatio: Float,
            minimumVisibleChange: Float,
            distancePx: Float,
        ): Int {
            val spring: SpringForce =
                SpringForce(0f).setStiffness(stiffness).setDampingRatio(dampingRatio)
            spring.setValueThreshold((minimumVisibleChange * 0.75f).toDouble())
            // DynamicAnimation.THRESHOLD_MULTIPLIER
            var value: Double = (-distancePx).toDouble()
            var velocity: Double = 0.toDouble()
            run {
                var frame: Int = 1
                while (frame <= 120) {
                    val s: DynamicAnimation.MassState =
                        spring.updateValues(value, velocity, if (frame % 3 == 0) 16 else 17)
                    // 60 Hz
                    value = s.mValue.toDouble()
                    velocity = s.mVelocity.toDouble()
                    if (spring.isAtEquilibrium(value.toFloat(), velocity.toFloat())) return frame
                    frame++
                }
            }
            return Integer.MAX_VALUE
        }
    }
}
