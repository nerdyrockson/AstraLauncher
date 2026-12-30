// Adapted from cookedzera/aura-tv 88f414b. Copyright (c) 2026 iravi. MIT, see
// assets/Aura-MIT-LICENSE.txt.
package com.gathin.tvhome.aurora

import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface

/** Glass marks for TV browsers, media players and game streaming clients. */
final internal class TvUtilityMarks {
    private constructor() {}

    private final class Marks {

        companion object {
            @JvmField
            internal val DOWNLOADER: Tiles.Painter =
                GlassAppMark.centered(TvUtilityMarks::downloader, 0.65f)

            @JvmField
            internal val SILK: Tiles.Painter =
                GlassAppMark.wordmark("silk", "sans-serif", Typeface.BOLD, 0.35f)

            @JvmField
            internal val AMAZON_MUSIC: Tiles.Painter =
                GlassAppMark.centered(TvUtilityMarks::amazonMusic, 0.70f)

            @JvmField
            internal val GEFORCE_NOW: Tiles.Painter =
                GlassAppMark.centered(TvUtilityMarks::nvidiaEye, 0.75f)

            @JvmField
            internal val STEAM_LINK: Tiles.Painter =
                GlassAppMark.centered(TvUtilityMarks::steamLink, 0.66f)

            @JvmField
            internal val JELLYFIN: Tiles.Painter =
                GlassAppMark.centered(TvUtilityMarks::jellyfin, 0.66f)

            @JvmField
            internal val TIVIMATE: Tiles.Painter =
                GlassAppMark.centered(TvUtilityMarks::guideScreen, 0.72f)

            @JvmField
            internal val SMART_TUBE: Tiles.Painter =
                GlassAppMark.centered(TvUtilityMarks::smartTube, 0.70f)
        }
    }

    companion object {
        @JvmStatic
        internal fun forPackage(pkg: String?): Tiles.Painter? {
            if (pkg == null) return null
            when (pkg) {
                "com.esaba.downloader" -> {
                    return Marks.DOWNLOADER
                }
                "com.amazon.cloud9" -> {
                    return Marks.SILK
                }
                "com.amazon.bueller.music",
                "com.amazon.music.tv",
                "com.amazon.mp3" -> {
                    return Marks.AMAZON_MUSIC
                }
                "com.nvidia.geforcenow",
                "com.nvidia.tegrazone3" -> {
                    return Marks.GEFORCE_NOW
                }
                "com.valvesoftware.steamlink" -> {
                    return Marks.STEAM_LINK
                }
                "org.jellyfin.androidtv" -> {
                    return Marks.JELLYFIN
                }
                "ar.tvplayer.tv" -> {
                    return Marks.TIVIMATE
                }
                "com.liskovsoft.smarttubetv",
                "com.liskovsoft.smarttubetv.beta",
                "org.smarttube.stable",
                "org.smarttube.beta",
                "app.smarttube.fdroid" -> {
                    return Marks.SMART_TUBE
                }
                else -> {
                    return null
                }
            }
        }

        @JvmStatic
        private fun downloader(): Path {
            val p: Path = Path()
            p.moveTo(42f, 7f)
            p.lineTo(58f, 7f)
            p.lineTo(58f, 42f)
            p.lineTo(76f, 42f)
            p.lineTo(50f, 69f)
            p.lineTo(24f, 42f)
            p.lineTo(42f, 42f)
            p.close()
            p.addRoundRect(14f, 79f, 86f, 93f, 5f, 5f, Path.Direction.CW)
            return p
        }

        @JvmStatic
        private fun amazonMusic(): Path {
            val notes: Path = Path()
            notes.moveTo(33f, 20f)
            notes.lineTo(74f, 10f)
            notes.lineTo(74f, 46f)
            notes.cubicTo(74f, 54f, 62f, 61f, 55f, 56f)
            notes.cubicTo(49f, 51f, 56f, 41f, 66f, 42f)
            notes.lineTo(66f, 27f)
            notes.lineTo(41f, 33f)
            notes.lineTo(41f, 54f)
            notes.cubicTo(41f, 62f, 29f, 69f, 22f, 64f)
            notes.cubicTo(16f, 59f, 23f, 49f, 33f, 50f)
            notes.close()
            val smile: Path = Path()
            smile.moveTo(13f, 74f)
            smile.cubicTo(34f, 91f, 62f, 92f, 87f, 75f)
            smile.lineTo(83f, 86f)
            smile.moveTo(76f, 74f)
            smile.quadTo(82f, 73f, 87f, 75f)
            notes.addPath(roundStroke(smile, 5.5f))
            return notes
        }

        @JvmStatic
        private fun nvidiaEye(): Path {
            val eye: Path = Path()
            // Two curves share the straight left edge of the open spiral.
            eye.moveTo(10f, 50f)
            eye.cubicTo(22f, 36f, 39f, 30f, 54f, 32f)
            eye.cubicTo(70f, 34f, 82f, 42f, 90f, 52f)
            eye.cubicTo(78f, 68f, 61f, 76f, 43f, 75f)
            eye.lineTo(43f, 84f)
            eye.cubicTo(66f, 85f, 85f, 73f, 97f, 56f)
            eye.lineTo(99f, 50f)
            eye.cubicTo(85f, 33f, 70f, 24f, 51f, 23f)
            eye.lineTo(43f, 23f)
            eye.lineTo(43f, 16f)
            eye.lineTo(35f, 16f)
            eye.lineTo(35f, 25f)
            eye.cubicTo(22f, 28f, 10f, 36f, 1f, 49f)
            eye.cubicTo(10f, 62f, 22f, 70f, 35f, 73f)
            eye.lineTo(35f, 65f)
            eye.cubicTo(25f, 62f, 17f, 57f, 10f, 50f)
            eye.close()

            eye.moveTo(27f, 51f)
            eye.cubicTo(33f, 44f, 42f, 40f, 52f, 41f)
            eye.cubicTo(63f, 42f, 71f, 47f, 75f, 52f)
            eye.cubicTo(67f, 62f, 56f, 67f, 43f, 66f)
            eye.lineTo(43f, 57f)
            eye.cubicTo(51f, 60f, 59f, 57f, 64f, 52f)
            eye.cubicTo(57f, 46f, 47f, 46f, 41f, 50f)
            eye.lineTo(41f, 58f)
            eye.cubicTo(35f, 57f, 30f, 54f, 27f, 51f)
            eye.close()
            return eye
        }

        @JvmStatic
        private fun guideScreen(): Path {
            val guide: Path = Path()
            guide.setFillType(Path.FillType.EVEN_ODD)
            guide.addRoundRect(11f, 26f, 89f, 84f, 8f, 8f, Path.Direction.CW)
            guide.addRoundRect(17f, 32f, 83f, 78f, 3f, 3f, Path.Direction.CW)
            guide.addRoundRect(23f, 16f, 77f, 21f, 2.5f, 2.5f, Path.Direction.CW)
            guide.addRoundRect(24f, 39f, 36f, 48f, 2f, 2f, Path.Direction.CW)
            guide.addRoundRect(40f, 39f, 76f, 48f, 2f, 2f, Path.Direction.CW)
            guide.addRoundRect(24f, 51f, 36f, 60f, 2f, 2f, Path.Direction.CW)
            guide.addRoundRect(40f, 51f, 56f, 60f, 2f, 2f, Path.Direction.CW)
            guide.addRoundRect(60f, 51f, 76f, 60f, 2f, 2f, Path.Direction.CW)
            guide.addRoundRect(24f, 63f, 36f, 72f, 2f, 2f, Path.Direction.CW)
            guide.addRoundRect(40f, 63f, 66f, 72f, 2f, 2f, Path.Direction.CW)
            guide.addRoundRect(70f, 63f, 76f, 72f, 2f, 2f, Path.Direction.CW)
            return guide
        }

        @JvmStatic
        private fun smartTube(): Path {
            val tv: Path = Path()
            tv.setFillType(Path.FillType.EVEN_ODD)
            tv.addRoundRect(5f, 26f, 95f, 79f, 12f, 12f, Path.Direction.CW)
            tv.addRoundRect(11f, 32f, 89f, 73f, 6f, 6f, Path.Direction.CW)
            tv.moveTo(43f, 39f)
            tv.quadTo(40f, 37f, 40f, 41f)
            tv.lineTo(40f, 64f)
            tv.quadTo(40f, 68f, 43f, 66f)
            tv.lineTo(62f, 55f)
            tv.quadTo(67f, 52.5f, 62f, 50f)
            tv.close()
            val details: Path = Path()
            details.moveTo(40f, 14f)
            details.lineTo(50f, 22f)
            details.lineTo(61f, 11f)
            details.moveTo(34f, 88f)
            details.lineTo(66f, 88f)
            tv.addPath(roundStroke(details, 5f))
            return tv
        }

        @JvmStatic
        private fun roundStroke(segments: Path, width: Float): Path {
            val paint: Paint = Paint()
            paint.setStyle(Paint.Style.STROKE)
            paint.setStrokeWidth(width)
            paint.setStrokeCap(Paint.Cap.ROUND)
            paint.setStrokeJoin(Paint.Join.ROUND)
            val outline: Path = Path()
            paint.getFillPath(segments, outline)
            return outline
        }

        @JvmStatic
        private fun steamLink(): Path {
            val p: Path = Path()
            p.moveTo(9f, 55f)
            p.lineTo(31f, 64f)
            p.lineTo(53f, 43f)
            p.lineTo(73f, 60f)
            p.lineTo(46f, 82f)
            p.lineTo(8f, 67f)
            p.close()

            val joints: Path = Path()
            joints.addCircle(70f, 37f, 24f, Path.Direction.CW)
            joints.addCircle(37f, 74f, 16f, Path.Direction.CW)
            p.op(joints, Path.Op.UNION)

            val cutouts: Path = Path()
            cutouts.addCircle(70f, 37f, 15f, Path.Direction.CW)
            cutouts.addCircle(37f, 74f, 8f, Path.Direction.CW)
            p.op(cutouts, Path.Op.DIFFERENCE)
            return p
        }

        @JvmStatic
        private fun jellyfin(): Path {
            val p: Path = Path()
            p.setFillType(Path.FillType.EVEN_ODD)
            roundedTriangle(p, 8f, 92f, 7f, 93f, 13f)
            roundedTriangle(p, 23f, 77f, 23f, 80f, 8f)
            roundedTriangle(p, 37f, 63f, 49f, 69f, 5f)
            return p
        }

        @JvmStatic
        private fun roundedTriangle(
            p: Path,
            left: Float,
            right: Float,
            top: Float,
            bottom: Float,
            radius: Float,
        ) {
            p.moveTo(50 - radius * 0.6f, top + radius)
            p.quadTo(50f, top, 50 + radius * 0.6f, top + radius)
            p.lineTo(right - radius * 0.3f, bottom - radius)
            p.quadTo(right, bottom, right - radius, bottom)
            p.lineTo(left + radius, bottom)
            p.quadTo(left, bottom, left + radius * 0.3f, bottom - radius)
            p.close()
        }
    }
}
