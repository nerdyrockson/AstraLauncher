package com.gathin.tvhome

import android.content.Context
import android.graphics.*
import android.text.TextUtils
import android.util.AttributeSet
import android.widget.TextView

/** Keep the complete label accessible while drawing its value at the trailing edge. */
public final class PreferenceRow : TextView {
    private val brush: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val rect: RectF = RectF()

    private val d: Float

    private var thumb: Bitmap? = null

    private var variant: Int = -1

    public constructor(context: Context, attrs: AttributeSet) : super(context, attrs) {

        d = getResources().getDisplayMetrics().density
        setSingleLine(true)
        setTextSize(16f)
    }

    internal fun wallpaper(index: Int) {
        if (index == variant) return
        variant = index
        thumb = if (index < 0) null else BlueWaves(index).preview()
        invalidate()
    }

    protected override fun onDraw(c: Canvas) {
        var label: String = getText().toString()
        var split: Int = label.indexOf(0xb7.toChar())
        if (split < 0) split = label.indexOf(": ")
        var value: String = if (split < 0) "" else label.substring(split + 1).trim()
        if (split >= 0) label = label.substring(0, split).trim()
        val toggle: Boolean =
            getId() == R.id.autoUpdateChoice ||
                getId() == R.id.lightsChoice ||
                getId() == R.id.snowChoice ||
                getId() == R.id.splashChoice ||
                getId() == R.id.animationsChoice ||
                getId() == R.id.advancedChoice
        val on: Boolean = value.equals("On") || value.equals(getResources().getString(R.string.on))
        var left: Float = 16 * d
        var right: Float = getWidth() - 16 * d
        val y: Float = getHeight() / 2f
        if (thumb != null) {
            rect.set(left, y - 34 * d, left + 121 * d, y + 34 * d)
            val clip: Path = Path()
            clip.addRoundRect(rect, 11 * d, 11 * d, Path.Direction.CW)
            c.save()
            c.clipPath(clip)
            brush.setColor(Color.WHITE)
            c.drawBitmap(thumb!!, null, rect, brush)
            c.restore()
            left += 138 * d
        }
        if (toggle) {
            brush.setColor(if (on) 0xff32c675.toInt() else 0x608c96aa)
            c.drawRoundRect(right - 37 * d, y - 11 * d, right, y + 11 * d, 11 * d, 11 * d, brush)
            brush.setColor(Color.WHITE)
            c.drawCircle(right - (if (on) 11 else 26) * d, y, 8.5f * d, brush)
            right -= 50 * d
        } else {
            brush.color = 0xebffffff.toInt()
            brush.strokeWidth = 1.8f * d
            brush.strokeCap = Paint.Cap.ROUND
            if (id in selectors) {
                val x = right - 12 * d
                brush.color = if (isFocused) 0xff1875dd.toInt() else 0x32ffffff
                c.drawRoundRect(x - 11 * d, y - 11 * d, x + 11 * d, y + 11 * d, 7 * d, 7 * d, brush)
                brush.color = Color.WHITE
                c.drawLine(x - 4 * d, y - 2 * d, x, y + 2 * d, brush)
                c.drawLine(x, y + 2 * d, x + 4 * d, y - 2 * d, brush)
                right -= 34 * d
            } else {
                c.drawLine(right - 5 * d, y - 5 * d, right, y, brush)
                c.drawLine(right, y, right - 5 * d, y + 5 * d, brush)
                right -= 18 * d
            }
        }
        val p: Paint = getPaint()
        p.setColor(Color.WHITE)
        val base: Float = y - (p.ascent() + p.descent()) * .5f
        if (!toggle && !value.isEmpty()) {
            val room: Float = Math.max(0f, right - left - p.measureText(label) - 16 * d)
            value =
                TextUtils.ellipsize(value, getPaint(), room, TextUtils.TruncateAt.END).toString()
            p.setColor(0xddffffff.toInt())
            right -= p.measureText(value)
            c.drawText(value, right, base, p)
            right -= 12 * d
        }
        p.setColor(Color.WHITE)
        c.drawText(
            TextUtils.ellipsize(
                    label,
                    getPaint(),
                    Math.max(0f, right - left),
                    TextUtils.TruncateAt.END,
                )
                .toString(),
            left,
            base,
            p,
        )
    }

    private companion object {
        val selectors =
            intArrayOf(
                R.id.wallpaperChoice,
                R.id.glassChoice,
                R.id.packChoice,
                R.id.formatChoice,
                R.id.columnsChoice,
                R.id.rowsChoice,
                R.id.opacityChoice,
                R.id.saverBrightness,
                R.id.nowLayout,
                R.id.continueLayout,
                R.id.continueSource,
                R.id.openOnStartChoice,
            )
    }
}
