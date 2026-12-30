// Adapted from cookedzera/aura-tv 88f414b. Copyright (c) 2026 iravi. MIT, see
// assets/Aura-MIT-LICENSE.txt.
package com.gathin.tvhome.aurora

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/** Monochrome marks for the TV apps whose banners combine symbols and lettering. */
final internal class InstalledTvMarks {
    private constructor() {}

    private final class Marks {

        companion object {
            @JvmField
            internal val NET_MIRROR: Tiles.Painter =
                GlassAppMark.lettering(InstalledTvMarks::netMirror, 0.94f)

            @JvmField
            internal val TIZEN_TUBE: Tiles.Painter =
                GlassAppMark.lettering(InstalledTvMarks::tizenTube, 0.94f)

            @JvmField
            internal val JIO_HOTSTAR: Tiles.Painter =
                GlassAppMark.lettering(InstalledTvMarks::jioHotstar, 0.98f)
        }
    }

    companion object {
        @JvmStatic
        internal fun forPackage(pkg: String?): Tiles.Painter? {
            if (pkg == null) return null
            when (pkg) {
                "app.netmirror.newtv" -> {
                    return Marks.NET_MIRROR
                }
                "io.gh.reisxd.tizentube.cobalt" -> {
                    return Marks.TIZEN_TUBE
                }
                "in.startv.hotstar",
                "in.startv.hotstartvonly" -> {
                    return Marks.JIO_HOTSTAR
                }
                else -> {
                    return null
                }
            }
        }

        @JvmStatic
        private fun netMirror(): Path {
            // The banner's ribbon N, with NET and TV over the wide MIRROR line.
            val logo: Path = Path()
            logo.moveTo(1f, 63f)
            logo.cubicTo(-1f, 50f, 2f, 36f, 8f, 33f)
            logo.cubicTo(15f, 29f, 19f, 39f, 21f, 46f)
            logo.cubicTo(23f, 52f, 25f, 55f, 26f, 51f)
            logo.cubicTo(28f, 45f, 23f, 36f, 28f, 33f)
            logo.cubicTo(34f, 29f, 36f, 47f, 33f, 57f)
            logo.cubicTo(30f, 68f, 22f, 72f, 17f, 65f)
            logo.cubicTo(12f, 59f, 11f, 46f, 8f, 48f)
            logo.cubicTo(5f, 51f, 9f, 60f, 5f, 64f)
            logo.quadTo(3f, 67f, 1f, 63f)
            logo.close()
            logo.addPath(letters("NET", 38f, 35f, 63f, 45f, "sans-serif-black", Typeface.NORMAL))
            logo.addPath(letters("TV", 85f, 35f, 99f, 44f, "sans-serif-black", Typeface.NORMAL))
            logo.addPath(letters("MIRROR", 38f, 48f, 99f, 65f, "sans-serif-black", Typeface.NORMAL))
            return logo
        }

        @JvmStatic
        private fun tizenTube(): Path {
            // Unlike YouTube's filled rectangle, this app frames its play triangle with an open
            // circle.
            val ring: Path = Path()
            ring.setFillType(Path.FillType.EVEN_ODD)
            ring.addCircle(17f, 50f, 16f, Path.Direction.CW)
            ring.addCircle(17f, 50f, 12.9f, Path.Direction.CW)
            val triangle: Path = Path()
            triangle.moveTo(10f, 37f)
            triangle.lineTo(29f, 48.1f)
            triangle.quadTo(32f, 50f, 29f, 51.9f)
            triangle.lineTo(10f, 63f)
            triangle.quadTo(6.5f, 65f, 6.5f, 61f)
            triangle.lineTo(6.5f, 39f)
            triangle.quadTo(6.5f, 35f, 10f, 37f)
            triangle.close()
            val center: Path = Path()
            center.moveTo(10f, 40.8f)
            center.lineTo(26f, 50f)
            center.lineTo(10f, 59.2f)
            center.close()
            triangle.op(center, Path.Op.DIFFERENCE)
            ring.op(triangle, Path.Op.UNION)
            // the banner's small "android tv" capsule is left out: at tile size it can't be read
            ring.op(
                letters("TizenTube", 38f, 42f, 99f, 58f, "sans-serif", Typeface.BOLD),
                Path.Op.UNION,
            )
            return ring
        }

        @JvmStatic
        private fun jioHotstar(): Path {
            // The long upward ray and shorter lower rays are characteristic of the Hotstar
            // starburst.
            val logo: Path = Path()
            logo.moveTo(32f, 31f)
            logo.lineTo(21f, 48f)
            logo.lineTo(27f, 56f)
            logo.lineTo(17f, 52f)
            logo.lineTo(13f, 68f)
            logo.lineTo(12f, 53f)
            logo.lineTo(3f, 57f)
            logo.lineTo(10f, 50f)
            logo.lineTo(0f, 44f)
            logo.lineTo(12f, 47f)
            logo.lineTo(11f, 38f)
            logo.lineTo(16f, 45f)
            logo.lineTo(21f, 36f)
            logo.lineTo(19f, 45f)
            logo.close()
            logo.addPath(
                letters("JioHotstar", 27f, 42f, 100f, 58f, "sans-serif-medium", Typeface.NORMAL)
            )
            return logo
        }

        @JvmStatic
        private fun letters(
            label: String,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            font: String,
            style: Int,
        ): Path {
            val paint: Paint = Paint()
            paint.setTypeface(Typeface.create(font, style))
            paint.setTextSize(100f)
            val letters: Path = Path()
            paint.getTextPath(label, 0, label.length, 0f, 0f, letters)
            val bounds: RectF = RectF()
            letters.computeBounds(bounds, true)
            val fit: Matrix = Matrix()
            fit.setRectToRect(bounds, RectF(left, top, right, bottom), Matrix.ScaleToFit.FILL)
            letters.transform(fit)
            return letters
        }
    }
}
