package com.gathin.tvhome

import android.graphics.*
import android.graphics.drawable.*
import android.widget.TextView
import androidx.core.graphics.PathParser

/** Shared pre-rendered artwork for dashboard headings and header pills. */
final internal class WidgetIcons {
    private val music: Bitmap
    private val video: Bitmap

    private val sampler: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val target: RectF = RectF()

    internal constructor(pack: IconPack) {
        music = make(pack, true)
        video = make(pack, false)
    }

    internal fun draw(c: Canvas, note: Boolean) {
        val x: Float = (if (note) 16 else 284).toFloat()
        target.set(x, 13f, x + 26, 39f)
        c.drawBitmap(if (note) music else video, null, target, sampler)
    }

    companion object {
        @JvmStatic
        internal fun mediaTint(pack: IconPack, warm: Boolean): Paint {
            val p: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
            tint(p, pack, warm, null, -13f)
            return p
        }

        @JvmStatic
        private fun tint(p: Paint, pack: IconPack, note: Boolean, weather: String?, offset: Float) {
            val clamp: Shader.TileMode = Shader.TileMode.CLAMP
            val original: Boolean = pack === IconPack.ORIGINAL
            val aurora: Boolean = pack === IconPack.AURORA || pack === IconPack.LABELED
            if (pack === IconPack.FLUX) {
                val colors: IntArray =
                    if (weather != null)
                        intArrayOf(0xffffefa0.toInt(), 0xffffa26e.toInt(), 0xffff78bb.toInt())
                    else if (note)
                        intArrayOf(0xffffbff1.toInt(), 0xffff78cd.toInt(), 0xffbd9aff.toInt())
                    else intArrayOf(0xffa4fff3.toInt(), 0xff53ecff.toInt(), 0xff89aaff.toInt())
                p.setShader(
                    LinearGradient(
                        3 + offset,
                        3 + offset,
                        23 + offset,
                        23 + offset,
                        colors,
                        null,
                        clamp,
                    )
                )
            } else if (pack === IconPack.CLEAR) {
                p.setShader(
                    LinearGradient(0f, offset, 0f, 26 + offset, ClearGlass.PEARL, null, clamp)
                )
            } else if (pack === IconPack.GLASS) {
                p.setShader(
                    LinearGradient(
                        5 + offset,
                        2 + offset,
                        18 + offset,
                        24 + offset,
                        intArrayOf(0xffffffff.toInt(), 0xffc7e4ff.toInt(), 0xffffffff.toInt()),
                        null,
                        clamp,
                    )
                )
            }
            p.setColor(
                if (aurora) (if (note) 0xffffb6ed.toInt() else 0xff83e6ff.toInt()) else Color.WHITE
            )
            if (original)
                p.setShader(
                    LinearGradient(
                        5 + offset,
                        2 + offset,
                        18 + offset,
                        24 + offset,
                        intArrayOf(0xff59deff.toInt(), 0xffa58cff.toInt(), 0xffff80b1.toInt()),
                        null,
                        clamp,
                    )
                )
            if (aurora && weather != null) p.setColor(0xffffd990.toInt())
        }

        @JvmStatic
        private fun make(pack: IconPack, note: Boolean): Bitmap {
            return make(pack, note, null, null, false)
        }

        @JvmStatic
        internal fun pill(button: TextView, id: Int, weather: String?) {
            val pack: IconPack = IconPack.read(button.getContext())
            val mark: Drawable? =
                if (id == 0) null else button.getContext().getDrawable(id)!!.mutate()
            val size: Int = Math.round(22 * button.getResources().getDisplayMetrics().density)
            val states: StateListDrawable = StateListDrawable()
            val warm: Boolean =
                id == R.drawable.ic_settings || id == R.drawable.ic_home_settings_pill
            for (focus: Boolean in booleanArrayOf(true, false)) {
                val icon: Bitmap = make(pack, warm, mark, weather, focus)
                icon.setDensity(button.getResources().getDisplayMetrics().densityDpi)
                val d: BitmapDrawable =
                    BitmapDrawable(
                        button.getResources(),
                        Bitmap.createScaledBitmap(icon, size, size, true),
                    )
                states.addState(
                    if (focus) intArrayOf(android.R.attr.state_focused) else IntArray(0),
                    d,
                )
            }
            states.setBounds(0, 0, size, size)
            button.setCompoundDrawableTintList(null)
            button.setCompoundDrawablesRelative(states, null, null, null)
        }

        @JvmStatic
        private fun make(
            pack: IconPack,
            note: Boolean,
            mark: Drawable?,
            weather: String?,
            focus: Boolean,
        ): Bitmap {
            val result: Bitmap = Bitmap.createBitmap(104, 104, Bitmap.Config.ARGB_8888)
            val c: Canvas = Canvas(result)
            c.scale(4f, 4f)
            val p: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
            c.scale(.92f, .92f, 13f, 13f)
            tint(p, pack, note, weather, 0f)
            if (mark != null || weather != null) {
                if (focus) {
                    p.setShader(null)
                    p.setColor(0xff172841.toInt())
                }
                if (mark != null) {
                    val layer: Int = c.saveLayer(0f, 0f, 26f, 26f, null)
                    mark.setBounds(0, 0, 26, 26)
                    mark.draw(c)
                    p.setXfermode(PorterDuffXfermode(PorterDuff.Mode.SRC_IN))
                    c.drawRect(0f, 0f, 26f, 26f, p)
                    c.restoreToCount(layer)
                } else {
                    p.setStyle(Paint.Style.STROKE)
                    p.setStrokeWidth(2.2f)
                    p.setStrokeJoin(Paint.Join.ROUND)
                    p.setStrokeCap(Paint.Cap.ROUND)
                    var path: String
                    when (weather) {
                        "☀" -> {
                            path =
                                "M13,7 A6,6 0 1,0 13.01,7 M13,1 V4 M13,22 V25 M1,13 H4 M22,13 H25 M4,4 L6,6 M20,20 L22,22 M4,22 L6,20 M20,6 L22,4"
                        }
                        "☾" -> {
                            path = "M16,2 A11,11 0 1,0 24,17 A10,10 0 0,1 16,2 Z"
                        }
                        "≋" -> {
                            path = "M3,7 H19 M6,13 H23 M3,19 H19"
                        }
                        "ϟ" -> {
                            path = "M15,2 L5,15 H12 L10,24 L22,10 H15 Z"
                        }
                        "❄" -> {
                            path =
                                "M13,2 V24 M3,7 L23,19 M3,19 L23,7 M10,4 L13,7 L16,4 M10,22 L13,19 L16,22"
                        }
                        "☂" -> {
                            path =
                                "M7,15 A4.5,4.5 0 0,1 7,6 A7,7 0 0,1 20,7 A4,4 0 0,1 20,15 Z M8,19 L6,23 M14,19 L12,23 M20,19 L18,23"
                        }
                        else -> {
                            path = "M7,20 A5,5 0 0,1 6,10 A7,7 0 0,1 20,11 A4.5,4.5 0 0,1 20,20 Z"
                        }
                    }
                    c.drawPath(PathParser.createPathFromPathData(path), p)
                }
            } else if (note) {
                c.drawPath(
                    PathParser.createPathFromPathData(
                        "M9,5 L23,2 V17 C23,22 15,23 15,18 C15,16 18,14 20.5,15 V7 L11.5,9 V20 C11.5,25 3.5,26 3.5,21 C3.5,19 6.5,17 9,18 Z"
                    ),
                    p,
                )
            } else {
                c.drawPath(
                    PathParser.createPathFromPathData(
                        "M5,4 Q5,1 8,2.5 L23,11 Q26,13 23,15 L8,23.5 Q5,25 5,22 Z"
                    ),
                    p,
                )
            }
            return result
        }
    }
}
