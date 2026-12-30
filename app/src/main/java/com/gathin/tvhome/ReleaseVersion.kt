package com.gathin.tvhome

final internal class ReleaseVersion {

    companion object {
        private val FORMAT: String = "[0-9]{1,8}\\.[0-9]{1,8}\\.[0-9]{1,8}"

        @JvmStatic
        internal fun newer(candidate: String, installed: String): Boolean {
            if (!candidate.matches(Regex(FORMAT)) || !installed.matches(Regex(FORMAT)))
                throw IllegalArgumentException("Expected a stable version")
            val next: Array<String> = candidate.split(Regex("\\.")).toTypedArray()
            val current: Array<String> = installed.split(Regex("\\.")).toTypedArray()
            run {
                var i: Int = 0
                while (i < 3) {
                    val diff: Int = Integer.parseInt(next[i]) - Integer.parseInt(current[i])
                    if (diff != 0) return diff > 0
                    i++
                }
            }
            return false
        }
    }
}
