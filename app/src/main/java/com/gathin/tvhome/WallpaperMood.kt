package com.gathin.tvhome

import java.io.File
import java.time.LocalDate
import java.time.ZoneId

object WallpaperMood {
    const val MORNING = "morning"
    const val EVENING = "evening"
    const val NIGHT = "night"
    @JvmField val ALL = arrayOf(MORNING, EVENING, NIGHT)
    const val DEFAULT_SUNRISE = 7 * 60
    const val DEFAULT_SUNSET = 18 * 60 + 30

    @JvmStatic
    fun timeOfDay(minute: Int, sunrise: Int, sunset: Int) =
        when {
            minute in sunrise until 720 -> MORNING
            minute in 720 until sunset + 30 -> EVENING
            else -> NIGHT
        }

    @JvmStatic
    fun sun(day: LocalDate, latitude: String, longitude: String, zone: ZoneId): IntArray {
        val lat = latitude.trim().toDoubleOrNull()
        val lon = longitude.trim().toDoubleOrNull()
        if (lat != null && lon != null)
            Sun.riseAndSet(day, lat, lon, zone)?.let {
                return it
            }
        return intArrayOf(DEFAULT_SUNRISE, DEFAULT_SUNSET)
    }

    @JvmStatic
    fun select(all: List<File>, groups: Map<String, Set<String>>, mood: String): List<File> {
        val names = groups[mood] ?: return all
        return all.filter { it.name in names }.ifEmpty { all }
    }
}
