package com.gathin.tvhome

object InputSources {
    /** Vendor source number, -1 for hidden, or null if unspecified. */
    @JvmStatic
    fun mapped(mappings: List<String?>?, inputId: String?): Int? {
        val input = inputId?.substringAfterLast('/') ?: return null
        for (mapping in mappings.orEmpty()) {
            val split = mapping?.indexOf('=') ?: continue
            if (split <= 0 || mapping.take(split).trim() != input) continue
            val value = mapping.substring(split + 1).trim()
            return if (value == "-") -1 else value.toIntOrNull()
        }
        return null
    }

    @JvmStatic
    fun isComponent(inputAction: String?): Boolean {
        val slash = inputAction?.indexOf('/') ?: return false
        return slash > 0 && slash < inputAction.lastIndex && inputAction.lastIndexOf('/') == slash
    }
}
