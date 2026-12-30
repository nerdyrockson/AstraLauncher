package com.gathin.tvhome

/** Philips saves source labels as Name&TYPE. Leave normal ampersands intact. */
object InputNames {
    private val typeCode = Regex("[A-Z][A-Z0-9_]{2,}")

    @JvmStatic
    fun tidy(raw: CharSequence?): String? {
        val text = raw?.toString()?.trim() ?: return null
        if (text.isEmpty() || text == "null") return null
        val type = text.substringAfterLast('&', "")
        if (!typeCode.matches(type)) return text
        val name = text.substringBeforeLast('&').trim()
        val icon =
            when {
                "GAME" in type -> "🎮"
                "COMPUTER" in type || type == "PC" -> "💻"
                "BLU" in type || "DVD" in type || "DISC" in type -> "📀"
                "BOX" in type || "STB" in type || "SAT" in type || "CABLE" in type -> "📡"
                "AUDIO" in type || "SOUND" in type || "AMP" in type -> "🔊"
                "CAM" in type -> "📷"
                else -> null
            }
        return when {
            name.isEmpty() -> icon
            icon == null -> name
            else -> "$icon $name"
        }
    }
}
