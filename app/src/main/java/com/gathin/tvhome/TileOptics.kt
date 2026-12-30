package com.gathin.tvhome

/** Geometry and colour calculations independent of the Android canvas. */
internal object TileOptics {
    fun accent(argb: Int): Int {
        if (argb == 0) return -1
        fun lift(shift: Int) = (((argb ushr shift) and 255) + 510) / 3
        return (255 shl 24) or (lift(16) shl 16) or (lift(8) shl 8) or lift(0)
    }

    fun hue(pkg: String, hue: Float, saturation: Float, value: Float) =
        when {
            "youtube" in pkg -> 355f
            saturation < .24f || value < .22f -> Math.floorMod(pkg.hashCode(), 360).toFloat()
            else -> hue
        }

    fun markScale(width: Int, height: Int): Float =
        if (width <= 0 || height <= 0) 0f else minOf(168f / width, 80f / height)

    fun smooth(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }
}
