package com.gathin.tvhome

import java.util.regex.Pattern

/** The files ThemeProvider may write or delete under Config.dir, by the URI's path segments. */
final internal class ThemeFiles {

    private constructor() {}

    companion object {
        @JvmField internal val WALLPAPERS: String = "wallpapers"

        /**
         * The names tools/theme.sh accepts for a collection image, and the types WallpaperRotation
         * reads.
         */
        private val IMAGE: Pattern =
            Pattern.compile("[A-Za-z0-9_.-]+\\.(jpg|jpeg|png|webp)", Pattern.CASE_INSENSITIVE)

        /**
         * The path relative to the theme directory, e.g. "config.json" or "wallpapers/dusk.jpg", or
         * null if refused.
         */
        @JvmStatic
        internal fun path(segments: MutableList<String>?): String? {
            if (segments == null) return null
            if (segments.size == 1) {
                val name: String = segments.get(0)
                return if (
                    Config.FILE_NAME.equals(name) ||
                        "wallpaper.jpg".equals(name) ||
                        "theme_revision".equals(name)
                )
                    name
                else null
            }
            if (
                segments.size == 2 &&
                    WALLPAPERS.equals(segments.get(0)) &&
                    (collectionImage(segments.get(1)) ||
                        WallpaperCaptions.FILE_NAME.equals(segments.get(1)))
            ) {
                return WALLPAPERS + "/" + segments.get(1)
            }
            return null
        }

        /** True for "wallpapers" alone: a delete of it clears the collection's images. */
        @JvmStatic
        internal fun isCollection(segments: MutableList<String>): Boolean {
            return segments != null && segments.size == 1 && WALLPAPERS.equals(segments.get(0))
        }

        @JvmStatic
        internal fun collectionImage(name: String): Boolean {
            return name != null && !name.startsWith(".") && IMAGE.matcher(name).matches()
        }
    }
}
