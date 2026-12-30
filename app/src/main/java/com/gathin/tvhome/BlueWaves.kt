package com.gathin.tvhome

import android.graphics.*
import android.graphics.drawable.Drawable
import java.util.ArrayList

/** Static, resolution-independent background. Paths and shaders are made once. */
final internal class BlueWaves : Drawable {
    private val shapes: ArrayList<Path?> = ArrayList()

    private val paints: ArrayList<Paint> = ArrayList()

    private fun layer(path: Path?, shader: Shader, stroke: Float) {
        val p: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        p.setShader(shader)
        if (stroke > 0) {
            p.setStyle(Paint.Style.STROKE)
            p.setStrokeWidth(stroke)
        }
        paints.add(p)
        shapes.add(path)
    }

    private fun glow(x: Float, y: Float, radius: Float, color: Int) {
        layer(null, RadialGradient(x, y, radius, color, color and 0xffffff, CLAMP), 0f)
    }

    private fun wave(
        start: Float,
        colors: IntArray,
        y0: Float,
        y1: Float,
        light: Int,
        vararg points: Float,
    ) {
        val line: Path = Path()
        line.moveTo(-2f, start)
        run {
            var i: Int = 0
            while (i < points.size) {
                line.cubicTo(
                    points[i],
                    points[i + 1],
                    points[i + 2],
                    points[i + 3],
                    points[i + 4],
                    points[i + 5],
                )
                i += 6
            }
        }
        val body: Path = Path(line)
        body.lineTo(962f, 542f)
        body.lineTo(-2f, 542f)
        body.close()
        layer(body, LinearGradient(0f, y0, 0f, y1, colors, null, CLAMP), 0f)
        layer(
            line,
            LinearGradient(0f, 0f, 960f, 0f, intArrayOf(light, 0x24ffffff, light), null, CLAMP),
            0.85f,
        )
    }

    @JvmField internal val light: Boolean

    internal constructor(
        ctx: android.content.Context
    ) : this(
        index(
            ctx.getSharedPreferences(Config.SETTINGS_NAME, 0)
                .getString(Config.WALLPAPER_CHOICE_KEY, null)
        )
    ) {}

    @JvmField internal val variant: Int

    internal constructor(choice: Int) {
        variant = if (choice < 0) 1 else choice
        light = variant == 0
        if (variant == 6) {
            christmas()
            return
        }
        if (variant >= 2) {
            silk(variant - 2)
            return
        }
        if (light) {
            layer(
                null,
                LinearGradient(
                    0f,
                    0f,
                    180f,
                    540f,
                    intArrayOf(
                        0xffffffff.toInt(),
                        0xffedf2f8.toInt(),
                        0xffbdcadb.toInt(),
                        0xfff6f9ff.toInt(),
                    ),
                    floatArrayOf(0f, .32f, .68f, 1f),
                    CLAMP,
                ),
                0f,
            )
            glow(760f, 125f, 280f, 0xeaffffff.toInt())
            wave(
                166f,
                intArrayOf(0xffffffff.toInt(), 0xffd0dbe8.toInt(), 0xff9aaac0.toInt()),
                164f,
                405f,
                0xffffffff.toInt(),
                150f,
                182f,
                193f,
                342f,
                350f,
                330f,
                490f,
                320f,
                546f,
                203f,
                734f,
                260f,
                850f,
                296f,
                895f,
                255f,
                962f,
                201f,
            )
            wave(
                257f,
                intArrayOf(0xe6ffffff.toInt(), 0xb0e9eff7.toInt(), 0xa3a5b6cd.toInt()),
                238f,
                418f,
                0xfaffffff.toInt(),
                161f,
                197f,
                245f,
                331f,
                377f,
                340f,
                540f,
                351f,
                569f,
                227f,
                731f,
                268f,
                848f,
                298f,
                887f,
                306f,
                962f,
                250f,
            )
            wave(
                293f,
                intArrayOf(0xffffffff.toInt(), 0xffe6edf6.toInt(), 0xff9baec5.toInt()),
                283f,
                495f,
                0xffffffff.toInt(),
                136f,
                263f,
                211f,
                313f,
                327f,
                374f,
                459f,
                444f,
                607f,
                316f,
                744f,
                326f,
                831f,
                330f,
                919f,
                344f,
                962f,
                303f,
            )
            wave(
                394f,
                intArrayOf(0xbffffffF.toInt(), 0xffc7d4e4.toInt(), 0xfff7faff.toInt()),
                379f,
                535f,
                0xffffffff.toInt(),
                86f,
                498f,
                220f,
                475f,
                345f,
                442f,
                508f,
                399f,
                600f,
                399f,
                721f,
                444f,
                846f,
                491f,
                912f,
                441f,
                962f,
                410f,
            )
            wave(
                472f,
                intArrayOf(0xffffffff.toInt(), 0xfff0f4fa.toInt(), 0xffccd7e5.toInt()),
                462f,
                558f,
                0xffffffff.toInt(),
                188f,
                598f,
                337f,
                410f,
                514f,
                462f,
                655f,
                503f,
                750f,
                506f,
                856f,
                469f,
                904f,
                452f,
                943f,
                480f,
                962f,
                470f,
            )
            glow(112f, 510f, 184f, 0x88ffffff.toInt())
            return
        }
        layer(
            null,
            LinearGradient(
                0f,
                0f,
                0f,
                540f,
                intArrayOf(
                    0xff031537.toInt(),
                    0xff071b4e.toInt(),
                    0xff152d84.toInt(),
                    0xff345bdf.toInt(),
                    0xff16288d.toInt(),
                ),
                floatArrayOf(0f, .32f, .59f, .83f, 1f),
                CLAMP,
            ),
            0f,
        )
        glow(365f, 270f, 440f, 0x60292787)
        glow(965f, 278f, 275f, 0x804377ff.toInt())
        wave(
            174f,
            intArrayOf(
                0xff688bff.toInt(),
                0xff264acf.toInt(),
                0xff162076.toInt(),
                0xff3049ba.toInt(),
            ),
            170f,
            448f,
            0x779dbaff,
            130f,
            189f,
            190f,
            374f,
            371f,
            341f,
            555f,
            308f,
            618f,
            245f,
            772f,
            289f,
            890f,
            319f,
            927f,
            252f,
            962f,
            225f,
        )
        wave(
            264f,
            intArrayOf(0x905986ff.toInt(), 0x9a6685ff.toInt(), 0x953439b5.toInt()),
            245f,
            426f,
            0xa0bddfff.toInt(),
            115f,
            230f,
            222f,
            230f,
            319f,
            306f,
            455f,
            413f,
            627f,
            215f,
            762f,
            283f,
            869f,
            337f,
            916f,
            270f,
            962f,
            248f,
        )
        wave(
            286f,
            intArrayOf(0x6bb1d7ff, 0xb8699fff.toInt(), 0x99394fc6.toInt()),
            268f,
            459f,
            0x99aadaff.toInt(),
            122f,
            280f,
            189f,
            316f,
            332f,
            334f,
            469f,
            353f,
            506f,
            220f,
            671f,
            267f,
            792f,
            302f,
            882f,
            346f,
            962f,
            257f,
        )
        glow(930f, 350f, 196f, 0xb276e2ff.toInt())
        wave(
            296f,
            intArrayOf(0xff6ba5ff.toInt(), 0xff4872f5.toInt(), 0xff1837be.toInt()),
            286f,
            530f,
            0x8bc4eaff.toInt(),
            122f,
            285f,
            197f,
            288f,
            306f,
            365f,
            442f,
            461f,
            587f,
            320f,
            744f,
            326f,
            831f,
            330f,
            919f,
            344f,
            962f,
            314f,
        )
        wave(
            391f,
            intArrayOf(0x80618fff.toInt(), 0xff3564ef.toInt(), 0xff122db3.toInt()),
            364f,
            540f,
            0x858ebaff.toInt(),
            86f,
            498f,
            220f,
            475f,
            345f,
            442f,
            508f,
            399f,
            600f,
            399f,
            721f,
            444f,
            846f,
            491f,
            912f,
            441f,
            962f,
            410f,
        )
        wave(
            472f,
            intArrayOf(0xff89bdff.toInt(), 0xff416ff5.toInt(), 0xff1941cd.toInt()),
            463f,
            552f,
            0xa7cfefff.toInt(),
            188f,
            598f,
            337f,
            410f,
            514f,
            462f,
            655f,
            503f,
            750f,
            506f,
            856f,
            469f,
            904f,
            452f,
            943f,
            480f,
            962f,
            470f,
        )
        glow(70f, 520f, 188f, 0x544999ff)
    }

    private fun silk(style: Int) {
        val a: IntArray = INKS[style]
        layer(
            null,
            LinearGradient(
                0f,
                0f,
                85f,
                470f,
                intArrayOf(a[0], a[1], a[2]),
                floatArrayOf(0f, .61f, 1f),
                CLAMP,
            ),
            0f,
        )
        glow(
            (if (style % 2 == 0) 700 else 260).toFloat(),
            283f,
            310f,
            (a[3] and 0xffffff) or 0x53_000000,
        )
        run {
            var n: Int = 0
            while (n < 6) {
                val mid: Float = (213 + n * 53).toFloat()
                val rim: Path = Path()
                run {
                    var x: Int = -4
                    while (x <= 964) {
                        val t: Double = x / 960.0
                        val phase: Double = style * 1.77 + n * .61
                        val y: Float =
                            mid +
                                ((56 - 4 * n) * Math.sin(t * (5.6 + style * .83) + phase) +
                                        (20 + style * 2) * Math.sin(t * 10.4 - phase * .6) +
                                        (if (style % 2 == 0) 1 else -1) *
                                            (t - .5) *
                                            (if (n < 3) 95 else 48))
                                    .toFloat()
                        if (x == -4) rim.moveTo((x).toFloat(), y) else rim.lineTo((x).toFloat(), y)
                        x += 4
                    }
                }
                val body: Path = Path(rim)
                body.lineTo(964f, 620f)
                body.lineTo(-4f, 620f)
                body.close()
                val shine: Int = if (n % 2 == 0) a[3] else a[5]
                layer(
                    body,
                    LinearGradient(
                        0f,
                        mid - 66,
                        0f,
                        mid + 100,
                        intArrayOf(shine, if (n % 2 == 0) a[4] else a[6], a[2]),
                        floatArrayOf(0f, .46f, 1f),
                        CLAMP,
                    ),
                    0f,
                )
                layer(
                    body,
                    LinearGradient(
                        0f,
                        0f,
                        960f,
                        0f,
                        intArrayOf(0x00132034, 0x65102036, 0x00132034),
                        null,
                        CLAMP,
                    ),
                    0f,
                )
                layer(
                    rim,
                    LinearGradient(
                        0f,
                        0f,
                        960f,
                        0f,
                        intArrayOf(0x98ffffff.toInt(), 0x21ffffff, 0xbaffffff.toInt()),
                        null,
                        CLAMP,
                    ),
                    1.1f,
                )
                n++
            }
        }
        glow(
            (if (style % 2 == 0) 127 else 872).toFloat(),
            475f,
            222f,
            (a[3] and 0xffffff) or 0x50_000000,
        )
    }

    // A static alpine scene. Cache it with the other wallpapers so the stars never need a frame
    // loop.
    private fun christmas() {
        layer(
            null,
            LinearGradient(
                0f,
                0f,
                0f,
                540f,
                intArrayOf(
                    0xff011e19.toInt(),
                    0xff086244.toInt(),
                    0xff20ac72.toInt(),
                    0xff06482f.toInt(),
                ),
                null,
                CLAMP,
            ),
            0f,
        )
        glow(486f, 245f, 340f, 0x8062ffa3.toInt())
        glow(932f, 50f, 245f, 0x4034ba78)
        val random: java.util.Random = java.util.Random(2412)
        run {
            var i: Int = 0
            while (i < 80) {
                val x: Float = random.nextFloat() * 960
                val y: Float = 35 + random.nextFloat() * 258
                val r: Float = if (i % 9 == 0) 4.5f else 1.2f
                val star: Path = Path()
                run {
                    var j: Int = 0
                    while (j < 8) {
                        val angle: Double = j * Math.PI / 4
                        val size: Float = if (j % 2 == 0) r else r * .3f
                        val sx: Float = x + Math.cos(angle).toFloat() * size
                        val sy: Float = y + Math.sin(angle).toFloat() * size * 1.35f
                        if (j == 0) star.moveTo(sx, sy) else star.lineTo(sx, sy)
                        j++
                    }
                }
                star.close()
                if (r > 2) glow(x, y, 15f, 0x60ffe592)
                layer(
                    star,
                    LinearGradient(
                        x,
                        y - r,
                        x,
                        y + r,
                        0xfffff8dd.toInt(),
                        0x99ffd77a.toInt(),
                        CLAMP,
                    ),
                    0f,
                )
                i++
            }
        }
        run {
            var row: Int = 0
            while (row < 3) {
                val forest: Path = Path()
                run {
                    var x: Int = -16
                    while (x < 1000) {
                        val foot: Float = 324 + row * 40 + Math.sin(x * .014 + row).toFloat() * 19
                        val h: Float = 38 + random.nextFloat() * 80 + Math.abs(x - 480) * .18f
                        val w: Float = h * .23f
                        forest.moveTo((x).toFloat(), foot - h)
                        run {
                            var j: Int = 1
                            while (j <= 6) {
                                forest.lineTo(x + w * j / 6, foot - h + h * j / 6)
                                forest.lineTo(x + w * j / 10, foot - h + h * j / 6 - 4)
                                j++
                            }
                        }
                        forest.lineTo(x - w, foot)
                        run {
                            var j: Int = 5
                            while (j >= 1) {
                                forest.lineTo(x - w * j / 10, foot - h + h * j / 6 - 4)
                                forest.lineTo(x - w * j / 6, foot - h + h * j / 6)
                                j--
                            }
                        }
                        forest.close()
                        x += Math.max(9, w.toInt())
                    }
                }
                layer(
                    forest,
                    LinearGradient(
                        0f,
                        155f,
                        0f,
                        405f,
                        0xff116b49.toInt() - row * 0x00052213,
                        0xff043728.toInt(),
                        CLAMP,
                    ),
                    0f,
                )
                row++
            }
        }
        wave(
            294f,
            intArrayOf(0xff55d695.toInt(), 0xff096443.toInt(), 0xff043226.toInt()),
            280f,
            485f,
            0xffffedac.toInt(),
            175f,
            352f,
            271f,
            369f,
            466f,
            312f,
            681f,
            249f,
            753f,
            372f,
            962f,
            260f,
        )
        wave(
            344f,
            intArrayOf(0xff169967.toInt(), 0xff06563b.toInt(), 0xff032419.toInt()),
            315f,
            520f,
            0xffb3ffcb.toInt(),
            155f,
            270f,
            321f,
            403f,
            563f,
            350f,
            738f,
            311f,
            842f,
            313f,
            962f,
            352f,
        )
        wave(
            406f,
            intArrayOf(0xfffce5a4.toInt(), 0xffc29745.toInt(), 0xff725121.toInt()),
            377f,
            470f,
            0xfffff6cc.toInt(),
            300f,
            561f,
            479f,
            328f,
            702f,
            391f,
            802f,
            419f,
            899f,
            436f,
            962f,
            408f,
        )
        wave(
            411f,
            intArrayOf(0xff0c8855.toInt(), 0xff025236.toInt(), 0xff022d20.toInt()),
            389f,
            535f,
            0xffffd990.toInt(),
            300f,
            566f,
            479f,
            336f,
            702f,
            401f,
            802f,
            429f,
            899f,
            441f,
            962f,
            411f,
        )
        wave(
            477f,
            intArrayOf(0xff0a8553.toInt(), 0xff03563a.toInt(), 0xff00241e.toInt()),
            448f,
            560f,
            0xfffbe19f.toInt(),
            153f,
            570f,
            277f,
            442f,
            470f,
            484f,
            733f,
            541f,
            854f,
            424f,
            962f,
            451f,
        )
        glow(110f, 510f, 189f, 0x4535e997)
    }

    internal fun preview(): Bitmap {
        val thumb: Bitmap = Bitmap.createBitmap(128, 72, Bitmap.Config.ARGB_8888)
        paintWaves(Canvas(thumb))
        return thumb
    }

    public override fun draw(c: Canvas) {
        if (wallpaper == null || cachedVariant != variant) {
            cachedVariant = variant
            val bitmap: Bitmap = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
            paintWaves(Canvas(bitmap))
            wallpaper = bitmap
        }
        c.drawBitmap(wallpaper!!, null, getBounds(), filter)
    }

    private fun paintWaves(c: Canvas) {
        c.save()
        c.scale(c.getWidth() / 960f, c.getHeight() / 540f)
        run {
            var i: Int = 0
            while (i < paints.size) {
                if (shapes.get(i) == null) c.drawRect(0f, 0f, 960f, 540f, paints.get(i))
                else c.drawPath(shapes.get(i)!!, paints.get(i))
                i++
            }
        }
        c.restore()
    }

    public override fun getOpacity(): Int {
        return PixelFormat.OPAQUE
    }

    public override fun setAlpha(a: Int) {}

    public override fun setColorFilter(f: ColorFilter?) {}

    companion object {
        private val CLAMP: Shader.TileMode = Shader.TileMode.CLAMP

        @JvmField internal val WHITE: String = "builtin:white"

        @JvmField
        internal val KEYS: Array<String> =
            arrayOf(
                WHITE,
                "none",
                "builtin:tide",
                "builtin:orchid",
                "builtin:ember",
                "builtin:graphite",
                "builtin:christmas",
            )

        @JvmField
        internal val NAMES: Array<String> =
            arrayOf(
                "White waves",
                "Blue waves",
                "Aurora tide",
                "Orchid dusk",
                "Amber sunset",
                "Graphite silk",
                "Christmas pine (default)",
            )

        @JvmStatic
        internal fun index(value: String?): Int {
            if (value == null) return 6
            run {
                var i: Int = 0
                while (i < KEYS.size) {
                    if (KEYS[i].equals(value)) return i
                    i++
                }
            }
            return -1
        }

        @JvmStatic
        internal fun label(value: String?): String {
            val i: Int = index(value)
            return if (i < 0) value.orEmpty() else NAMES[i]
        }

        @JvmStatic
        internal fun white(ctx: android.content.Context): Boolean {
            return WHITE.equals(
                ctx.getSharedPreferences(Config.SETTINGS_NAME, 0)
                    .getString(Config.WALLPAPER_CHOICE_KEY, null)
            )
        }

        // Sky, horizon, shadow, lit edge, body, reflected light and deep water.
        private val INKS: Array<IntArray> =
            arrayOf(
                intArrayOf(
                    0xff04172c.toInt(),
                    0xff086069.toInt(),
                    0xff03203a.toInt(),
                    0xff81ffdf.toInt(),
                    0xff079f9c.toInt(),
                    0xff58c1ff.toInt(),
                    0xff083875.toInt(),
                ),
                intArrayOf(
                    0xff160e39.toInt(),
                    0xff522d8a.toInt(),
                    0xff24144d.toInt(),
                    0xffffb3ec.toInt(),
                    0xffa75de3.toInt(),
                    0xff9aa8ff.toInt(),
                    0xff432489.toInt(),
                ),
                intArrayOf(
                    0xff260f29.toInt(),
                    0xff9a404b.toInt(),
                    0xff411531.toInt(),
                    0xffffdc9e.toInt(),
                    0xfff67d4e.toInt(),
                    0xffff94ab.toInt(),
                    0xff852942.toInt(),
                ),
                intArrayOf(
                    0xff070b12.toInt(),
                    0xff354254.toInt(),
                    0xff101521.toInt(),
                    0xffcedce9.toInt(),
                    0xff627489.toInt(),
                    0xff91a9c5.toInt(),
                    0xff222c39.toInt(),
                ),
            )

        @JvmStatic
        internal fun accent(ctx: android.content.Context): Int {
            val i: Int =
                index(
                    ctx.getSharedPreferences(Config.SETTINGS_NAME, 0)
                        .getString(Config.WALLPAPER_CHOICE_KEY, null)
                )
            if (i == 6) return 0xff32c884.toInt()
            if (i == 1) return 0xff5494ff.toInt()
            if (i == 0) return 0xffa6bbd1.toInt()
            if (i < 0) return 0xffa7afbd.toInt()
            return INKS[i - 2][4]
        }

        private var wallpaper: Bitmap? = null

        private var cachedVariant: Int = 0

        private val filter: Paint = Paint(Paint.FILTER_BITMAP_FLAG)
    }
}
