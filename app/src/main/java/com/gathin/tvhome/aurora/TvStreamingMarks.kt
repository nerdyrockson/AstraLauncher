// Adapted from cookedzera/aura-tv 88f414b. Copyright (c) 2026 iravi. MIT, see
// assets/Aura-MIT-LICENSE.txt.
package com.gathin.tvhome.aurora

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/** Compact ivory marks for the streaming packages recognized by the launcher. */
final internal class TvStreamingMarks {
    private constructor() {}

    private final class Marks {

        companion object {
            @JvmField
            internal val NETFLIX: Tiles.Painter =
                GlassAppMark.centered(TvStreamingMarks::netflix, 0.66f)

            @JvmField
            internal val PRIME_VIDEO: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::primeVideo, 0.92f)

            @JvmField
            internal val YOUTUBE: Tiles.Painter =
                GlassAppMark.centered(TvStreamingMarks::youtube, 0.76f)

            @JvmField
            internal val YOUTUBE_MUSIC: Tiles.Painter =
                GlassAppMark.centered(TvStreamingMarks::youtubeMusic, 0.61f)

            @JvmField
            internal val YOUTUBE_KIDS: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::youtubeKids, 0.92f)

            @JvmField
            internal val YOUTUBE_TV: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::youtubeTv, 0.86f)

            @JvmField
            internal val DISNEY_PLUS: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::disneyPlus, 0.89f)

            @JvmField
            internal val HULU: Tiles.Painter =
                GlassAppMark.wordmark("hulu", "sans-serif-black", Typeface.NORMAL, 0.34f)

            @JvmField
            internal val HBO_MAX: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::hboMax, 0.75f)

            @JvmField
            internal val APPLE_TV: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::appleTv, 0.77f)

            @JvmField
            internal val CRUNCHYROLL: Tiles.Painter =
                GlassAppMark.centered(TvStreamingMarks::crunchyroll, 0.60f)

            @JvmField
            internal val TUBI: Tiles.Painter =
                GlassAppMark.wordmark("tubi", "sans-serif-black", Typeface.NORMAL, 0.34f)

            @JvmField
            internal val PLUTO_TV: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::plutoTv, 0.91f)

            @JvmField
            internal val PEACOCK: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::peacock, 0.91f)

            @JvmField
            internal val PARAMOUNT_PLUS: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::paramountPlus, 0.83f)

            @JvmField
            internal val ROKU_CHANNEL: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::rokuChannel, 0.86f)

            @JvmField
            internal val MX_PLAYER: Tiles.Painter =
                GlassAppMark.lettering(TvStreamingMarks::mxPlayer, 0.90f)
        }
    }

    companion object {
        @JvmStatic
        internal fun forPackage(pkg: String?): Tiles.Painter? {
            if (pkg == null) return null
            when (pkg) {
                "com.netflix.ninja",
                "com.netflix.mediaclient" -> {
                    return Marks.NETFLIX
                }
                "com.amazon.amazonvideo.livingroom",
                "com.amazon.avod",
                "com.amazon.avod.thirdpartyclient" -> {
                    return Marks.PRIME_VIDEO
                }
                "com.google.android.youtube.tv",
                "com.amazon.firetv.youtube",
                "com.google.android.youtube" -> {
                    return Marks.YOUTUBE
                }
                "com.google.android.youtube.tvmusic" -> {
                    return Marks.YOUTUBE_MUSIC
                }
                "com.google.android.youtube.tvkids",
                "com.google.android.apps.youtube.kids" -> {
                    return Marks.YOUTUBE_KIDS
                }
                "com.google.android.youtube.tvunplugged",
                "com.google.android.apps.youtube.unplugged" -> {
                    return Marks.YOUTUBE_TV
                }
                "com.disney.disneyplus" -> {
                    return Marks.DISNEY_PLUS
                }
                "com.hulu.livingroomplus" -> {
                    return Marks.HULU
                }
                "com.wbd.stream",
                "com.hbo.hbonow" -> {
                    return Marks.HBO_MAX
                }
                "com.apple.atve.androidtv.appletv" -> {
                    return Marks.APPLE_TV
                }
                "com.crunchyroll.crunchyroid" -> {
                    return Marks.CRUNCHYROLL
                }
                "com.tubitv" -> {
                    return Marks.TUBI
                }
                "tv.pluto.android" -> {
                    return Marks.PLUTO_TV
                }
                "com.peacocktv.peacockandroid",
                "com.peacock.peacockfiretv" -> {
                    return Marks.PEACOCK
                }
                "com.cbs.ott",
                "com.cbs.ca" -> {
                    return Marks.PARAMOUNT_PLUS
                }
                "com.roku.web.trc" -> {
                    return Marks.ROKU_CHANNEL
                }
                "com.mxtech.videoplayer.television" -> {
                    return Marks.MX_PLAYER
                }
                else -> {
                    return null
                }
            }
        }

        @JvmStatic
        private fun netflix(): Path {
            val n: Path = Path()
            n.moveTo(20f, 2f)
            n.lineTo(40f, 2f)
            n.lineTo(61f, 55f)
            n.lineTo(61f, 2f)
            n.lineTo(80f, 2f)
            n.lineTo(80f, 98f)
            n.quadTo(69f, 96f, 60f, 95f)
            n.lineTo(39f, 43f)
            n.lineTo(39f, 95f)
            n.quadTo(29f, 96f, 20f, 98f)
            n.close()
            return n
        }

        @JvmStatic
        private fun youtube(): Path {
            val player: Path = Path()
            player.setFillType(Path.FillType.EVEN_ODD)
            player.addRoundRect(2f, 17f, 98f, 83f, 18f, 18f, Path.Direction.CW)
            playTriangle(player, 40f, 33f, 68f, 67f)
            return player
        }

        @JvmStatic
        private fun youtubeMusic(): Path {
            val player: Path = Path()
            player.setFillType(Path.FillType.EVEN_ODD)
            player.addCircle(50f, 50f, 50f, Path.Direction.CW)
            player.addCircle(50f, 50f, 34f, Path.Direction.CW)
            playTriangle(player, 42f, 32f, 69f, 68f)
            return player
        }

        @JvmStatic
        private fun youtubeKids(): Path {
            val player: Path = Path()
            player.setFillType(Path.FillType.EVEN_ODD)
            player.moveTo(9f, 35f)
            player.lineTo(44f, 31f)
            player.quadTo(51f, 30f, 53f, 38f)
            player.lineTo(56f, 60f)
            player.quadTo(57f, 67f, 50f, 68f)
            player.lineTo(11f, 70f)
            player.quadTo(4f, 70f, 4f, 63f)
            player.lineTo(3f, 44f)
            player.quadTo(2f, 37f, 9f, 35f)
            player.close()
            playTriangle(player, 25f, 42f, 40f, 59f)
            player.addPath(text("Kids", "sans-serif-black", Typeface.NORMAL, 61f, 40f, 99f, 62f))
            return player
        }

        @JvmStatic
        private fun youtubeTv(): Path {
            val screen: Path = Path()
            screen.addRoundRect(3f, 28f, 63f, 72f, 6f, 6f, Path.Direction.CW)
            screen.addRoundRect(8f, 33f, 58f, 67f, 3f, 3f, Path.Direction.CCW)
            playTriangle(screen, 27f, 40f, 43f, 60f)
            screen.addPath(text("TV", "sans-serif-condensed", Typeface.BOLD, 70f, 37f, 98f, 63f))
            return screen
        }

        @JvmStatic
        private fun playTriangle(path: Path, left: Float, top: Float, right: Float, bottom: Float) {
            path.moveTo(left, top)
            path.lineTo(right, (top + bottom) / 2f)
            path.lineTo(left, bottom)
            path.close()
        }

        @JvmStatic
        private fun primeVideo(): Path {
            val logo: Path =
                text("prime video", "sans-serif-medium", Typeface.NORMAL, 2f, 26f, 98f, 58f)
            val smile: Path = Path()
            smile.moveTo(25f, 60f)
            smile.cubicTo(43f, 71f, 63f, 71f, 81f, 60f)
            val tip: Path = Path()
            tip.moveTo(73f, 58f)
            tip.quadTo(78f, 57f, 83f, 58f)
            tip.quadTo(83f, 63f, 79f, 68f)
            val arrow: Path = stroke(smile, 4f)
            arrow.op(stroke(tip, 4f), Path.Op.UNION)
            logo.addPath(arrow)
            return logo
        }

        @JvmStatic
        private fun disneyPlus(): Path {
            val logo: Path = text("Disney", "cursive", Typeface.BOLD, 2f, 36f, 79f, 76f)
            val arch: Path = Path()
            arch.moveTo(16f, 35f)
            arch.cubicTo(32f, 15f, 73f, 12f, 91f, 34f)
            logo.addPath(stroke(arch, 3.4f))
            logo.addRoundRect(81f, 47f, 99f, 51f, 1f, 1f, Path.Direction.CW)
            logo.addRoundRect(88f, 40f, 92f, 58f, 1f, 1f, Path.Direction.CW)
            return logo
        }

        @JvmStatic
        private fun hboMax(): Path {
            val logo: Path = text("HB", "sans-serif-black", Typeface.NORMAL, 8f, 8f, 54f, 45f)
            logo.addCircle(74f, 26.5f, 18.5f, Path.Direction.CW)
            logo.addCircle(74f, 26.5f, 11.2f, Path.Direction.CCW)
            logo.addCircle(74f, 26.5f, 7.2f, Path.Direction.CW)
            logo.addPath(text("max", "sans-serif", Typeface.BOLD, 4f, 50f, 96f, 92f))
            return logo
        }

        @JvmStatic
        private fun appleTv(): Path {
            val logo: Path = Path()
            logo.moveTo(21f, 37f)
            logo.cubicTo(30f, 35f, 34f, 28f, 33f, 21f)
            logo.cubicTo(27f, 22f, 21f, 28f, 21f, 37f)
            logo.close()
            logo.moveTo(21f, 41f)
            logo.cubicTo(27f, 41f, 29f, 37f, 36f, 39f)
            logo.cubicTo(39f, 39f, 42f, 41f, 44f, 44f)
            logo.cubicTo(34f, 49f, 35f, 61f, 45f, 65f)
            logo.cubicTo(43f, 71f, 39f, 79f, 34f, 80f)
            logo.cubicTo(29f, 81f, 27f, 77f, 22f, 78f)
            logo.cubicTo(17f, 78f, 14f, 82f, 10f, 79f)
            logo.cubicTo(1f, 72f, -3f, 54f, 4f, 45f)
            logo.cubicTo(8f, 38f, 15f, 37f, 21f, 41f)
            logo.close()
            logo.addPath(text("tv", "sans-serif-medium", Typeface.NORMAL, 49f, 39f, 99f, 79f))
            return logo
        }

        @JvmStatic
        private fun crunchyroll(): Path {
            val logo: Path = Path()
            logo.moveTo(97f, 67f)
            logo.cubicTo(90f, 85f, 72f, 97f, 50f, 97f)
            logo.cubicTo(23f, 97f, 2f, 76f, 2f, 50f)
            logo.cubicTo(2f, 22f, 23f, 3f, 50f, 3f)
            logo.cubicTo(68f, 3f, 83f, 11f, 92f, 23f)
            logo.cubicTo(72f, 11f, 44f, 20f, 35f, 41f)
            logo.cubicTo(25f, 63f, 42f, 84f, 63f, 84f)
            logo.cubicTo(78f, 84f, 89f, 77f, 97f, 67f)
            logo.close()
            logo.addCircle(65f, 56f, 17f, Path.Direction.CW)
            return logo
        }

        @JvmStatic
        private fun plutoTv(): Path {
            val logo: Path = text("pluto", "sans-serif-black", Typeface.NORMAL, 1f, 31f, 67f, 69f)
            logo.addPath(text("tv", "sans-serif", Typeface.BOLD, 70f, 40f, 99f, 70f))
            return logo
        }

        @JvmStatic
        private fun peacock(): Path {
            val logo: Path = text("peacock", "sans-serif-black", Typeface.NORMAL, 3f, 36f, 84f, 64f)
            run {
                var dot: Int = 0
                while (dot < 6) {
                    logo.addCircle(92f, 29 + dot * 8.4f, 2.6f, Path.Direction.CW)
                    dot++
                }
            }
            return logo
        }

        @JvmStatic
        private fun paramountPlus(): Path {
            val logo: Path = Path()
            run {
                var star: Int = 0
                while (star < 13) {
                    val angle: Double = Math.toRadians(195 + star * 12.5)
                    logo.addCircle(
                        50 + 36 * Math.cos(angle).toFloat(),
                        49 + 36 * Math.sin(angle).toFloat(),
                        1.65f,
                        Path.Direction.CW,
                    )
                    star++
                }
            }
            val mountain: Path = Path()
            mountain.moveTo(17f, 63f)
            mountain.lineTo(31f, 50f)
            mountain.lineTo(37f, 42f)
            mountain.lineTo(42f, 44f)
            mountain.lineTo(51f, 26f)
            mountain.lineTo(57f, 38f)
            mountain.lineTo(62f, 40f)
            mountain.lineTo(67f, 50f)
            mountain.lineTo(81f, 63f)
            mountain.close()
            val snow: Path = Path()
            snow.moveTo(51f, 35f)
            snow.lineTo(55f, 43f)
            snow.lineTo(62f, 47f)
            snow.lineTo(66f, 54f)
            snow.lineTo(57f, 49f)
            snow.lineTo(49f, 54f)
            snow.lineTo(50f, 46f)
            snow.lineTo(43f, 47f)
            snow.close()
            mountain.op(snow, Path.Op.DIFFERENCE)
            logo.addPath(mountain)
            logo.addPath(
                text("Paramount+", "sans-serif-medium", Typeface.ITALIC, 3f, 68f, 97f, 89f)
            )
            return logo
        }

        @JvmStatic
        private fun rokuChannel(): Path {
            val logo: Path = text("Roku", "sans-serif-black", Typeface.NORMAL, 8f, 25f, 92f, 61f)
            logo.addPath(text("CHANNEL", "sans-serif-condensed", Typeface.BOLD, 12f, 65f, 88f, 78f))
            return logo
        }

        @JvmStatic
        private fun mxPlayer(): Path {
            val logo: Path = Path()
            logo.addCircle(24f, 50f, 22f, Path.Direction.CW)
            logo.addCircle(24f, 50f, 17.5f, Path.Direction.CCW)
            playTriangle(logo, 20f, 40f, 33f, 60f)
            logo.addPath(text("MX", "sans-serif-black", Typeface.NORMAL, 51f, 29f, 98f, 56f))
            logo.addPath(text("PLAYER", "sans-serif-condensed", Typeface.BOLD, 51f, 60f, 98f, 72f))
            return logo
        }

        @JvmStatic
        private fun text(
            word: String,
            family: String,
            style: Int,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
        ): Path {
            val paint: Paint = Paint()
            paint.setTextSize(100f)
            paint.setTypeface(Typeface.create(family, style))
            val text: Path = Path()
            paint.getTextPath(word, 0, word.length, 0f, 0f, text)
            val bounds: RectF = RectF()
            text.computeBounds(bounds, true)
            val scale: Matrix = Matrix()
            scale.setRectToRect(bounds, RectF(left, top, right, bottom), Matrix.ScaleToFit.CENTER)
            text.transform(scale)
            return text
        }

        @JvmStatic
        private fun stroke(centerLine: Path, width: Float): Path {
            val paint: Paint = Paint()
            paint.setStyle(Paint.Style.STROKE)
            paint.setStrokeWidth(width)
            paint.setStrokeCap(Paint.Cap.ROUND)
            paint.setStrokeJoin(Paint.Join.ROUND)
            val fill: Path = Path()
            paint.getFillPath(centerLine, fill)
            return fill
        }
    }
}
