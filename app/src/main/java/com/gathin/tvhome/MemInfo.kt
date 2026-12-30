package com.gathin.tvhome

/** show_stats' memory figure from the lines of /proc/meminfo. */
final internal class MemInfo {
    private constructor() {}

    companion object {
        /**
         * RAM usage as {used, total} in MB, used = MemTotal - MemAvailable, e.g. "945 / 1536 MB".
         * Used over free so the line reads as a load against a known whole. MemAvailable only
         * exists since Linux 3.14; on older kernels (TPM171E Philips, Android TV 8, kernel 3.10)
         * available is MemFree + Buffers + Cached, the estimate free(1) used before it. Null when
         * MemTotal or every available figure is missing.
         */
        @JvmStatic
        internal fun usedOfTotalMb(lines: Iterable<String>): LongArray? {
            var total: Long = (-1).toLong()
            var available: Long = (-1).toLong()
            var free: Long = (-1).toLong()
            var buffers: Long = (-1).toLong()
            var cached: Long = (-1).toLong()
            for (line: String in lines) {
                if (line.startsWith("MemTotal:")) total = kb(line)
                else if (line.startsWith("MemAvailable:")) available = kb(line)
                else if (line.startsWith("MemFree:")) free = kb(line)
                else if (line.startsWith("Buffers:")) buffers = kb(line)
                else if (line.startsWith("Cached:")) cached = kb(line)
            }
            if (available < 0 && free >= 0)
                available = free + Math.max(0, buffers) + Math.max(0, cached)
            if (available < 0 || total <= 0) return null
            val totalMb: Long = total / 1024
            val availableMb: Long = Math.min(total, available) / 1024
            return longArrayOf(Math.max(0, totalMb - availableMb), totalMb)
        }

        /** The kB figure of a "Name: 1234 kB" line, or -1. */
        @JvmStatic
        private fun kb(line: String): Long {
            val t: Array<String> = line.trim().split(Regex("\\s+")).toTypedArray()
            if (t.size < 2) return -1
            try {
                return java.lang.Long.parseLong(t[1])
            } catch (e: NumberFormatException) {
                return -1
            }
        }
    }
}
