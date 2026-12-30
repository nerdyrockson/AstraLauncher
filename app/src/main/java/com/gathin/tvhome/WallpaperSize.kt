package com.gathin.tvhome

object WallpaperSize {
    const val MAX_PIXELS = 8_400_000L

    @JvmStatic
    fun accepted(width: Int, height: Int) =
        width > 0 && height > 0 && width.toLong() * height <= MAX_PIXELS

    /** Largest power of two that still covers both screen dimensions. */
    @JvmStatic
    fun sampleSize(width: Int, height: Int, screenW: Int, screenH: Int): Int {
        if (screenW <= 0 || screenH <= 0) return 1
        val ratio = minOf(width / screenW, height / screenH)
        return Integer.highestOneBit(ratio.coerceAtLeast(1))
    }

    @JvmStatic
    fun coverScale(width: Int, height: Int, screenW: Int, screenH: Int): IntArray? =
        if (screenW.toLong() * height >= screenH.toLong() * width) {
            if (width > screenW) intArrayOf(width, screenW) else null
        } else if (height > screenH) intArrayOf(height, screenH) else null
}
