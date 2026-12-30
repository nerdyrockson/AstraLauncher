// Adapted from cookedzera/aura-tv 88f414b. Copyright (c) 2026 iravi. MIT, see
// assets/Aura-MIT-LICENSE.txt.
package com.gathin.tvhome.aurora

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/** Compact app symbols painted as ivory silhouettes with transparent cutouts. */
final internal class GlassAppMark {
    private constructor() {}

    private final class Marks {

        companion object {
            @JvmField internal val CX: Tiles.Painter = centered(GlassAppMark::folder, 0.66f)

            @JvmField internal val SPOTIFY: Tiles.Painter = centered(GlassAppMark::spotify, 0.60f)

            @JvmField internal val VLC: Tiles.Painter = centered(GlassAppMark::cone, 0.63f)

            @JvmField internal val KODI: Tiles.Painter = centered(GlassAppMark::kodi, 0.59f)

            @JvmField internal val PLEX: Tiles.Painter = centered(GlassAppMark::plex, 0.56f)

            @JvmField
            internal val PLAY_STORE: Tiles.Painter = centered(GlassAppMark::playStore, 0.58f)

            @JvmField internal val SONY_LIV: Tiles.Painter = lettering(GlassAppMark::sonyLiv, 0.84f)

            @JvmField internal val ZEE5: Tiles.Painter = lettering(GlassAppMark::zee5, 0.83f)
        }
    }

    // Shared geometry stays read-only. A worker painting Aurora must never recolor
    // the same logo in a Glass card or media shelf.
    private final class DefaultInk {

        companion object {
            @JvmField internal val IVORY: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

            init {
                IVORY.setColor(0xFFFCFBF8.toInt())
            }
        }
    }

    internal fun interface Symbol : Tiles.Painter {
        fun draw(canvas: Canvas, width: Int, height: Int, ink: Paint)

        open override fun paint(canvas: Canvas, width: Int, height: Int) {
            draw(canvas, width, height, DefaultInk.IVORY)
        }
    }

    /** A complete name or lockup. Never typeset the app name a second time beside it. */
    internal fun interface Lettering : Symbol {}

    /** A mark's outline, worked out when it's first needed. */
    internal fun interface Shape {
        fun outline(): Path
    }

    /**
     * An outline kept once made. Made as its first tile is painted, which is on the painter thread:
     * every mark used to be worked out together, on the main thread, as home first came up, most of
     * them for apps that aren't on the TV.
     */
    private final class Outline {
        val shape: Shape

        val bounds: RectF = RectF()

        @Volatile var path: Path? = null

        internal constructor(shape: Shape) {
            this.shape = shape
        }

        internal fun path(): Path {
            var made: Path? = path
            if (made != null) return made
            synchronized(this) {
                if (path == null) {
                    made = shape.outline()
                    made.computeBounds(bounds, true)
                    path = made
                }
                return path!!
            }
        }
    }

    companion object {
        @JvmStatic
        internal fun forPackage(pkg: String?): Tiles.Painter? {
            if (pkg == null) return null
            when (pkg) {
                "com.cxinventor.file.explorer" -> {
                    return Marks.CX
                }
                "com.spotify.music",
                "com.spotify.tv.android" -> {
                    return Marks.SPOTIFY
                }
                "org.videolan.vlc" -> {
                    return Marks.VLC
                }
                "org.xbmc.kodi" -> {
                    return Marks.KODI
                }
                "com.plexapp.android" -> {
                    return Marks.PLEX
                }
                "com.android.vending" -> {
                    return Marks.PLAY_STORE
                }
                "com.sonyliv" -> {
                    return Marks.SONY_LIV
                }
                "com.graymatrix.did" -> {
                    return Marks.ZEE5
                }
                else -> {
                    val streaming: Tiles.Painter? = TvStreamingMarks.forPackage(pkg)
                    if (streaming != null) return streaming
                    val utility: Tiles.Painter? = TvUtilityMarks.forPackage(pkg)
                    return if (utility != null) utility else InstalledTvMarks.forPackage(pkg)
                }
            }
        }

        @JvmStatic
        internal fun lettering(shape: Shape, fraction: Float): Lettering {
            val symbol: Symbol = centered(shape, fraction)
            return Lettering(symbol::draw)
        }

        @JvmStatic
        internal fun centered(shape: Shape, fraction: Float): Symbol {
            val mark: Outline = Outline(shape)
            // Marks share a 100-unit square and fit the shorter side of the tile, including square
            // tiles.
            return Symbol { canvas, width, height, ink ->
                run {
                    if (width <= 0 || height <= 0) return@run
                    val size: Float = Math.min(width, height) * fraction
                    val saved: Int = canvas.save()
                    canvas.translate((width - size) / 2f, (height - size) / 2f)
                    canvas.scale(size / 100f, size / 100f)
                    canvas.drawPath(mark.path(), ink)
                    canvas.restoreToCount(saved)
                }
            }
        }

        /** Fit the ink itself so wide names have clear margins on both TV and square tiles. */
        @JvmStatic
        internal fun wordmark(
            text: String,
            family: String,
            style: Int,
            heightFraction: Float,
        ): Symbol {
            val word: Outline =
                Outline({
                    run {
                        val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
                        paint.setTypeface(Typeface.create(family, style))
                        paint.setTextSize(100f)
                        val ink: Path = Path()
                        paint.getTextPath(text, 0, text.length, 0f, 0f, ink)
                        return@run ink
                    }
                })
            return Lettering { canvas, width, height, color ->
                run {
                    if (width <= 0 || height <= 0) return@run
                    val ink: Path = word.path()
                    val bounds: RectF = word.bounds
                    if (bounds.isEmpty()) return@run
                    val scale: Float =
                        Math.min(
                            width * 0.78f / bounds.width(),
                            height * heightFraction / bounds.height(),
                        )
                    val saved: Int = canvas.save()
                    canvas.translate(width * 0.5f, height * 0.5f)
                    canvas.scale(scale, scale)
                    canvas.translate(-bounds.centerX(), -bounds.centerY())
                    canvas.drawPath(ink, color)
                    canvas.restoreToCount(saved)
                }
            }
        }

        @JvmStatic
        private fun folder(): Path {
            val folder: Path = Path()
            folder.moveTo(9f, 14f)
            folder.lineTo(34f, 14f)
            folder.quadTo(38f, 14f, 41f, 18f)
            folder.lineTo(49f, 27f)
            folder.lineTo(91f, 27f)
            folder.quadTo(100f, 27f, 100f, 36f)
            folder.lineTo(100f, 77f)
            folder.quadTo(100f, 86f, 91f, 86f)
            folder.lineTo(9f, 86f)
            folder.quadTo(0f, 86f, 0f, 77f)
            folder.lineTo(0f, 23f)
            folder.quadTo(0f, 14f, 9f, 14f)
            folder.close()

            val letters: Path = Path()
            letters.moveTo(45f, 47f)
            letters.cubicTo(39f, 39f, 24f, 42f, 23f, 55f)
            letters.cubicTo(22f, 67f, 35f, 74f, 45f, 65f)
            appendCutout(folder, letters, 7f)

            letters.reset()
            letters.moveTo(57f, 45f)
            letters.lineTo(77f, 68f)
            val cross: Path = Path()
            cross.moveTo(77f, 45f)
            cross.lineTo(57f, 68f)
            // Union the two strokes before cutting out the X so its crossing stays transparent.
            val x: Path = stroke(letters, 7f)
            x.op(stroke(cross, 7f), Path.Op.UNION)
            folder.op(x, Path.Op.DIFFERENCE)
            return folder
        }

        @JvmStatic
        private fun spotify(): Path {
            val disc: Path = Path()
            disc.addCircle(50f, 50f, 50f, Path.Direction.CW)
            val waves: Path = Path()
            waves.moveTo(22f, 38f)
            waves.cubicTo(42f, 32f, 66f, 35f, 80f, 44f)
            appendCutout(disc, waves, 9f)
            waves.reset()
            waves.moveTo(25f, 53f)
            waves.cubicTo(43f, 48f, 61f, 51f, 74f, 59f)
            appendCutout(disc, waves, 7f)
            waves.reset()
            waves.moveTo(28f, 67f)
            waves.cubicTo(42f, 63f, 57f, 65f, 68f, 72f)
            appendCutout(disc, waves, 6f)
            return disc
        }

        @JvmStatic
        private fun cone(): Path {
            val cone: Path = Path()
            cone.moveTo(44f, 6f)
            cone.quadTo(50f, 1f, 56f, 6f)
            cone.lineTo(78f, 79f)
            cone.lineTo(22f, 79f)
            cone.close()
            val bands: Path = Path()
            bands.addRect(18f, 34f, 82f, 44f, Path.Direction.CW)
            bands.addRect(18f, 57f, 82f, 66f, Path.Direction.CW)
            cone.op(bands, Path.Op.DIFFERENCE)
            cone.addRoundRect(7f, 83f, 93f, 96f, 4f, 4f, Path.Direction.CW)
            return cone
        }

        @JvmStatic
        private fun kodi(): Path {
            // Kodi's faceted diamond: a tall left half, and the right half cut into two facets
            val logo: Path = Path()
            logo.moveTo(3f, 50f)
            logo.lineTo(46f, 7f)
            logo.lineTo(46f, 93f)
            logo.close()
            logo.moveTo(54f, 7f)
            logo.lineTo(93f, 46f)
            logo.lineTo(54f, 46f)
            logo.close()
            logo.moveTo(54f, 54f)
            logo.lineTo(93f, 54f)
            logo.lineTo(54f, 93f)
            logo.close()
            return logo
        }

        @JvmStatic
        private fun plex(): Path {
            val chevron: Path = Path()
            chevron.moveTo(19f, 0f)
            chevron.lineTo(49f, 0f)
            chevron.lineTo(81f, 50f)
            chevron.lineTo(49f, 100f)
            chevron.lineTo(19f, 100f)
            chevron.lineTo(51f, 50f)
            chevron.close()
            return chevron
        }

        @JvmStatic
        private fun playStore(): Path {
            val play: Path = Path()
            play.moveTo(11f, 7f)
            play.quadTo(8f, 8f, 8f, 13f)
            play.lineTo(8f, 87f)
            play.quadTo(8f, 92f, 11f, 93f)
            play.lineTo(49f, 50f)
            play.close()
            play.moveTo(17f, 5f)
            play.lineTo(72f, 35f)
            play.lineTo(54f, 47f)
            play.close()
            play.moveTo(17f, 95f)
            play.lineTo(54f, 53f)
            play.lineTo(72f, 65f)
            play.close()
            play.moveTo(58f, 50f)
            play.lineTo(77f, 38f)
            play.lineTo(91f, 46f)
            play.quadTo(97f, 50f, 91f, 54f)
            play.lineTo(77f, 62f)
            play.close()
            return play
        }

        @JvmStatic
        private fun sonyLiv(): Path {
            val logo: Path = Path()
            val type: Paint = Paint()
            type.setTextAlign(Paint.Align.CENTER)
            type.setTypeface(Typeface.create("serif", Typeface.BOLD))
            type.setTextSize(20f)
            type.getTextPath("SONY", 0, 4, 50f, 33f, logo)
            type.setTypeface(Typeface.create("sans-serif", Typeface.BOLD))
            type.setTextSize(61f)
            val liv: Path = Path()
            type.getTextPath("liv", 0, 3, 50f, 80f, liv)
            logo.addPath(liv)
            return logo
        }

        @JvmStatic
        private fun zee5(): Path {
            val logo: Path = Path()
            // The concentric arcs sit to the left of the lettering and leave it clear at tile size.
            run {
                var i: Int = 0
                while (i < 3) {
                    val radius: Float = (28 - i * 6).toFloat()
                    val arc: Path = Path()
                    arc.addArc(
                        RectF(32 - radius, 50 - radius, 32 + radius, 50 + radius),
                        115f,
                        130f,
                    )
                    logo.addPath(stroke(arc, 2.6f))
                    i++
                }
            }
            val type: Paint = Paint()
            type.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD))
            type.setTextSize(32f)
            val name: Path = Path()
            type.getTextPath("ZEE5", 0, 4, 23f, 61f, name)
            logo.addPath(name)
            return logo
        }

        @JvmStatic
        private fun appendCutout(shape: Path, line: Path, width: Float) {
            shape.op(stroke(line, width), Path.Op.DIFFERENCE)
        }

        @JvmStatic
        private fun stroke(line: Path, width: Float): Path {
            val outline: Paint = Paint()
            outline.setStyle(Paint.Style.STROKE)
            outline.setStrokeWidth(width)
            outline.setStrokeCap(Paint.Cap.ROUND)
            outline.setStrokeJoin(Paint.Join.ROUND)
            val filled: Path = Path()
            outline.getFillPath(line, filled)
            return filled
        }
    }
}
