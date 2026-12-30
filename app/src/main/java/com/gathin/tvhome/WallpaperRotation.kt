package com.gathin.tvhome

import java.io.File
import java.util.Random

object WallpaperRotation {
    const val ORDER_SEQUENTIAL = "sequential"
    const val ORDER_SHUFFLE = "shuffle"
    const val CHOICE_NONE = "none"
    private val extensions = setOf(".jpg", ".jpeg", ".png", ".webp")

    @JvmStatic fun validOrder(order: String?) = order == ORDER_SEQUENTIAL || order == ORDER_SHUFFLE

    @JvmStatic
    fun images(directory: File?): List<File> =
        directory
            ?.listFiles()
            .orEmpty()
            .sortedBy { it.name }
            .asSequence()
            .filter { file ->
                val name = file.name.lowercase()
                file.isFile &&
                    file.length() in 1L..10_485_760L &&
                    extensions.any { name.endsWith(it) }
            }
            .take(100)
            .toList()

    @JvmStatic fun find(images: List<File>, name: String?) = images.find { it.name == name }

    /** null keeps the configured collection. An empty list explicitly disables it. */
    @JvmStatic
    fun chosen(collection: List<File>, single: File?, choice: String?): List<File>? {
        if (choice == null) return null
        if (choice == CHOICE_NONE) return emptyList()
        val file = find(collection, choice) ?: single?.takeIf { it.name == choice } ?: return null
        return listOf(file)
    }

    @JvmStatic
    fun pick(images: List<File>, previous: String?, random: Random): File? {
        val candidates = if (images.size > 1) images.filterNot { it.name == previous } else images
        return if (candidates.isEmpty()) null else candidates[random.nextInt(candidates.size)]
    }

    @JvmStatic
    fun next(images: List<File>, previous: String?): File? {
        if (images.isEmpty()) return null
        return images[(images.indexOfFirst { it.name == previous } + 1) % images.size]
    }

    @JvmStatic
    fun pick(images: List<File>, previous: String?, order: String?, random: Random): File? =
        if (order == ORDER_SEQUENTIAL) next(images, previous) else pick(images, previous, random)

    @JvmStatic
    fun due(previous: Long, now: Long, interval: Long): Boolean {
        val slack = minOf(2_000L, interval / 10)
        return interval > 0 &&
            (previous == 0L || now < previous || now - previous >= interval - slack)
    }
}
