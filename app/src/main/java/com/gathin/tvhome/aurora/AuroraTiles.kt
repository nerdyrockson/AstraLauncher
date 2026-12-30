// Adapted from cookedzera/aura-tv 88f414b. Copyright (c) 2026 iravi. MIT, see
// assets/Aura-MIT-LICENSE.txt.
package com.gathin.tvhome.aurora

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/** Quiet, opaque twilight tiles with a spot of each app's own color; wordmarks fill a wide tile. */
final internal class AuroraTiles {
    private constructor() {}

    companion object {
        /** The mark alone, for over a show's picture in a {@link LiveTile}. */
        @JvmStatic
        internal fun floatingMark(app: AppRepo.App): Tiles.Painter {
            return AppLogo(app, HomeGrid.SMALL, true, true)
        }

        @JvmStatic
        internal fun forApp(app: AppRepo.App): Tiles.Painter {
            return forApp(app, HomeGrid.SMALL)
        }

        @JvmStatic
        internal fun forApp(app: AppRepo.App, span: Int): Tiles.Painter {
            return forApp(app, span, false)
        }

        @JvmStatic
        internal fun forApp(app: AppRepo.App, span: Int, labeled: Boolean): Tiles.Painter {
            val mark: Tiles.Painter = AppLogo(app, span, true, true)
            return Tiles.Painter { c, w, h ->
                run {
                    if (w <= 0 || h <= 0) return@run
                    val color: Int = accent(app)
                    val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
                    paint.setShader(surface(w, h, color))
                    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                    // Whisper-quiet natural top skylight thickness so tiles feel dimensional
                    // instead of flat.
                    paint.setShader(
                        LinearGradient(
                            0f,
                            0f,
                            0f,
                            h * 0.42f,
                            0x10FFF8F0,
                            0x00FFFFFF,
                            Shader.TileMode.CLAMP,
                        )
                    )
                    c.drawRect(0f, 0f, w.toFloat(), h * 0.42f, paint)
                    if (labeled) {
                        val save: Int = c.save()
                        c.translate(w * .095f, -h * .055f)
                        c.scale(.81f, .81f)
                        mark.paint(c, w, h)
                        c.restoreToCount(save)
                    } else mark.paint(c, w, h)
                }
            }
        }

        @JvmStatic
        internal fun drawSymbol(
            c: Canvas,
            symbol: GlassAppMark.Symbol,
            w: Int,
            h: Int,
            color: Int,
            logo: AppLogo,
        ) {
            val ink: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
            if (Ui.highContrast) {
                ink.setColor(0xFFFCFBF8.toInt())
                symbol.draw(c, w, h, ink)
                return
            }
            if (logo.youtube()) {
                ink.setColor(0xFFFFFAF5.toInt())
                c.drawRect(w * .39f, h * .36f, w * .66f, h * .64f, ink)
                ink.setColor(0xFFFF323E.toInt())
                symbol.draw(c, w, h, ink)
                return
            }
            if (logo.vlc()) {
                val save: Int = c.save()
                c.translate(.185f * w, .185f * h)
                c.scale(w * .0063f, h * .0063f)
                val bands: Path = Path()
                bands.moveTo(49f, 27f)
                bands.lineTo(62f, 26f)
                bands.lineTo(75f, 70f)
                bands.lineTo(25f, 70f)
                bands.lineTo(38f, 26f)
                bands.close()
                ink.setColor(0xFFFFFAF5.toInt())
                c.drawPath(bands, ink)
                c.restoreToCount(save)
            }
            if (logo.netflix()) {
                ink.setColor(color)
                symbol.draw(c, w, h, ink)
                // The two upright strokes sit behind the diagonal ribbon.
                val save: Int = c.save()
                c.translate(.17f * w, .17f * h)
                c.scale(w * .0066f, h * .0066f)
                val folds: Path = Path()
                folds.moveTo(20f, 2f)
                folds.lineTo(39f, 43f)
                folds.lineTo(39f, 95f)
                folds.quadTo(29f, 96f, 20f, 98f)
                folds.close()
                folds.moveTo(61f, 2f)
                folds.lineTo(80f, 2f)
                folds.lineTo(80f, 98f)
                folds.lineTo(61f, 55f)
                folds.close()
                ink.setShader(
                    LinearGradient(
                        20f,
                        0f,
                        80f,
                        0f,
                        intArrayOf(
                            0xFFE21B34.toInt(),
                            0xFF9F1025.toInt(),
                            0xFF9F1025.toInt(),
                            0xFFE21B34.toInt(),
                        ),
                        floatArrayOf(0f, .32f, .68f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                )
                c.drawPath(folds, ink)
                c.restoreToCount(save)
                return
            }
            if (logo.prime()) {
                // Authentic two-tone Prime Video: crisp warm-ivory lettering + luminous Prime azure
                // smile.
                val sq: Int = Math.min(w, h)
                val splitY: Float = (h - sq) * 0.5f + sq * 0.53f
                // between the p's tail and the arrow's tip
                val s1: Int = c.save()
                c.clipRect(0f, 0f, w.toFloat(), splitY)
                ink.setColor(0xFFFFFAF5.toInt())
                symbol.draw(c, w, h, ink)
                c.restoreToCount(s1)

                val s2: Int = c.save()
                c.clipRect(0f, splitY, w.toFloat(), h.toFloat())
                ink.setColor(0xFF56C6FF.toInt())
                symbol.draw(c, w, h, ink)
                c.restoreToCount(s2)
                return
            }
            if (logo.hotstar()) {
                // Authentic two-tone JioHotstar: luminous azure starburst + crisp warm-ivory
                // lettering.
                val sq: Int = Math.min(w, h)
                val ox: Float = (w - sq) * 0.5f
                val oy: Float = (h - sq) * 0.5f
                val star: Path = Path()
                star.moveTo(ox, oy)
                star.lineTo(ox + sq * 0.34f, oy)
                star.lineTo(ox + sq * 0.34f, oy + sq * 0.415f)
                star.lineTo(ox + sq * 0.268f, oy + sq * 0.415f)
                star.lineTo(ox + sq * 0.268f, oy + sq)
                star.lineTo(ox, oy + sq)
                star.close()

                val s1: Int = c.save()
                c.clipPath(star)
                ink.setColor(0xFF5EC2FF.toInt())
                symbol.draw(c, w, h, ink)
                c.restoreToCount(s1)

                val text: Path = Path()
                text.addRect(0f, 0f, (w).toFloat(), (h).toFloat(), Path.Direction.CW)
                text.op(star, Path.Op.DIFFERENCE)
                val s2: Int = c.save()
                c.clipPath(text)
                ink.setColor(0xFFFFFAF5.toInt())
                symbol.draw(c, w, h, ink)
                c.restoreToCount(s2)
                return
            }
            ink.setColor(color)
            symbol.draw(c, w, h, ink)
        }

        /**
         * A single opaque fill. Widgets retain it between updates and cards bake it into their art.
         */
        @JvmStatic
        internal fun surface(w: Int, h: Int, color: Int): Shader {
            val ink: Int = color or 0xFF000000.toInt()
            return LinearGradient(
                0f,
                0f,
                w * 0.42f,
                (h).toFloat(),
                Ui.mix(0xFF141622.toInt(), ink, 0.23f),
                Ui.mix(0xFF0C0E16.toInt(), ink, 0.036f),
                Shader.TileMode.CLAMP,
            )
        }

        /**
         * Anchor lookalike reds, blues, and Indian streaming marks; other apps inherit their Repo
         * accent.
         */
        @JvmStatic
        internal fun accent(app: AppRepo.App): Int {
            when (if (app.pkg == null) "" else app.pkg) {
                "com.netflix.ninja",
                "com.netflix.mediaclient" -> {
                    return 0xFFFF5362.toInt()
                }
                "com.amazon.avod",
                "com.amazon.avod.thirdpartyclient",
                "com.amazon.amazonvideo.livingroom" -> {
                    return 0xFF6ECBFF.toInt()
                }
                "com.google.android.youtube.tv",
                "com.amazon.firetv.youtube",
                "com.google.android.youtube" -> {
                    return 0xFFFF6456.toInt()
                }
                "com.spotify.music",
                "com.spotify.tv.android" -> {
                    return 0xFF55E39B.toInt()
                }
                "com.disney.disneyplus" -> {
                    return 0xFFB6D6FF.toInt()
                }
                "com.apple.atve.androidtv.appletv" -> {
                    return 0xFFF6F1EB.toInt()
                }
                "org.jellyfin.androidtv" -> {
                    return 0xFFCBA4FF.toInt()
                }
                "com.plexapp.android" -> {
                    return 0xFFFFC15C.toInt()
                }
                "com.wbd.stream",
                "com.hbo.hbonow" -> {
                    return 0xFFBEB6FF.toInt()
                }
                "org.videolan.vlc" -> {
                    return 0xFFFFA05E.toInt()
                }
                "in.startv.hotstar",
                "in.startv.hotstartvonly" -> {
                    return 0xFF5EC2FF.toInt()
                }
                "com.sonyliv" -> {
                    return 0xFFFFF5EB.toInt()
                }
                "com.graymatrix.did" -> {
                    return 0xFFD4B8FF.toInt()
                }
                else -> {
                    val hsv: FloatArray = FloatArray(3)
                    Color.colorToHSV(app.color, hsv)
                    if (hsv[1] < 0.2f) return 0xFFDAE3F6.toInt()
                    hsv[1] = 0.53f
                    hsv[2] = 1f
                    return Color.HSVToColor(hsv)
                }
            }
        }
    }
}
