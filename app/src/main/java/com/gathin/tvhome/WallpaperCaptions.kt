package com.gathin.tvhome

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Collections
import java.util.HashMap

/**
 * Names for a wallpaper collection (wallpaper_captions): {@code wallpapers/captions.txt}, one
 * "filename<TAB>name" per line. Blank lines, lines starting with # and lines without a tab are
 * skipped; a name is cut to {@link #MAX_LENGTH} characters. No Android types, so it is tested on
 * the JVM.
 */
final internal class WallpaperCaptions {

    private constructor() {}

    companion object {
        @JvmField internal val FILE_NAME: String = "captions.txt"

        @JvmField internal val MAX_LENGTH: Int = 80

        @JvmStatic
        internal fun parse(lines: MutableList<String>): MutableMap<String, String> {
            val names: MutableMap<String, String> = HashMap()
            var first: Boolean = true
            for (line: String in lines) {
                var line = line
                if (first && line != null && line.startsWith("\uFEFF")) line = line.substring(1)
                // Windows editors add a BOM
                first = false
                if (line == null || line.trim().isEmpty() || line.trim().startsWith("#")) continue
                val tab: Int = line.indexOf('\t')
                if (tab <= 0) continue
                val file: String = line.substring(0, tab).trim()
                var name: String = line.substring(tab + 1).trim()
                if (file.isEmpty() || name.isEmpty()) continue
                if (name.length > MAX_LENGTH) name = name.substring(0, MAX_LENGTH).trim()
                names.put(file, name)
            }
            return names
        }

        /**
         * The names in {@code folder}/captions.txt, or none when the file is missing or unreadable.
         */
        @JvmStatic
        internal fun read(folder: File?): MutableMap<String, String> {
            val file: File? = if (folder == null) null else File(folder, FILE_NAME)
            if (file == null || !file.isFile() || file.length() > 256 * 1024)
                return Collections.emptyMap()
            try {
                return parse(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8))
            } catch (e: Exception) {
                return Collections.emptyMap()
            }
        }
    }
}
