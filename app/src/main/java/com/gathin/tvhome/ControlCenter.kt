package com.gathin.tvhome

import android.graphics.*
import android.graphics.drawable.*
import android.text.TextUtils
import android.view.*
import android.widget.*

/** A remote-friendly quick panel. Only the panel scrolls on short displays. */
final internal class ControlCenter : LinearLayout {

    private val host: HomeScreenActivity

    private val media: NowPlaying

    private val density: Float

    private val motion: Boolean

    private val body: LinearLayout
    private val header: LinearLayout

    private lateinit var title: TextView
    private lateinit var artist: TextView

    private lateinit var cover: ImageView
    private lateinit var play: ImageView

    private var first: View? = null

    private lateinit var popup: PopupWindow

    private var art: Bitmap? = null

    private var playIcon: Int = 0

    internal fun dp(n: Int): Int {
        return Math.round(n * density)
    }

    private fun cell(height: Int): LayoutParams {
        return LayoutParams(0, dp(height), 1f)
    }

    private fun box(color: Int, radius: Int): GradientDrawable {
        val bg: GradientDrawable = GradientDrawable()
        bg.setColor(color)
        bg.setCornerRadius((dp(radius)).toFloat())
        return bg
    }

    private fun line(): LinearLayout {
        val row: LinearLayout = LinearLayout(host)
        row.setGravity(Gravity.CENTER_VERTICAL)
        return row
    }

    internal fun text(value: CharSequence, size: Int): TextView {
        val t: TextView = TextView(host)
        t.setText(value)
        t.setTextColor(Color.WHITE)
        t.setTextSize((size).toFloat())
        t.setTypeface(getResources().getFont(R.font.outfit_medium))
        t.setSingleLine()
        t.setEllipsize(TextUtils.TruncateAt.END)
        t.setGravity(Gravity.CENTER_VERTICAL)
        return t
    }

    internal constructor(
        host: HomeScreenActivity,
        media: NowPlaying,
        motion: Boolean,
    ) : super(host) {

        this.host = host
        this.media = media
        this.motion = motion
        density = getResources().getDisplayMetrics().density
        setOrientation(VERTICAL)
        setElevation((dp(18)).toFloat())
        setPadding(dp(16), dp(10), dp(16), dp(16))
        header = line()
        header.setPadding(dp(7), 0, dp(4), 0)
        header.addView(text("Control Center", 22), cell(42))
        val clock: TextClock = TextClock(host)
        clock.setTextSize(15f)
        clock.setTextColor(0xe5ffffff.toInt())
        clock.setTypeface(getResources().getFont(R.font.outfit_medium))
        header.addView(clock)
        addView(header, -1, dp(45))
        val scroll: ScrollView = ScrollView(host)
        scroll.setClipChildren(false)
        scroll.setFocusable(false)
        scroll.setVerticalScrollBarEnabled(false)
        body = LinearLayout(host)
        body.setOrientation(VERTICAL)
        body.setClipChildren(false)
        scroll.addView(body, -1, -2)
        addView(scroll, -1, -2)
    }

    // A small, filtered backdrop stays fixed behind the controls while the user navigates.
    private fun backdrop(root: View, rtl: Boolean) {
        val w: Int = root.getWidth()
        val h: Int = root.getHeight()
        if (w <= 0 || h <= 0) return
        val small: Bitmap = Bitmap.createBitmap(96, 54, Bitmap.Config.ARGB_8888)
        val sample: Canvas = Canvas(small)
        sample.scale(96f / w, 54f / h)
        try {
            root.draw(sample)
        } catch (unsupported: IllegalArgumentException) {
            small.eraseColor(Liquid.tone(0xff263656.toInt()))
        }
        val blur: Bitmap = Bitmap.createScaledBitmap(small, 36, 21, true)
        val shader: BitmapShader = BitmapShader(blur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val matrix: Matrix = Matrix()
        val lp: FrameLayout.LayoutParams = getLayoutParams() as FrameLayout.LayoutParams
        matrix.setScale(w / 36f, h / 21f)
        matrix.postTranslate(
            (if (rtl) -lp.leftMargin else lp.width + lp.rightMargin - w).toFloat(),
            (-lp.topMargin).toFloat(),
        )
        shader.setLocalMatrix(matrix)
        setBackground(FrostedPane(shader, (dp(32)).toFloat(), density))
    }

    private final class FrostedPane : Drawable {
        val glass: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val tint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val rim: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val radius: Float
        val unit: Float

        internal constructor(sample: Shader, radius: Float, unit: Float) {
            this.radius = radius
            this.unit = unit
            glass.setShader(sample)
            rim.setStyle(Paint.Style.STROKE)
        }

        protected override fun onBoundsChange(b: Rect) {
            if (b.isEmpty()) return
            tint.setShader(
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    (b.height()).toFloat(),
                    if (Liquid.clear)
                        intArrayOf(0x61657886, 0x73212a38, 0x8c101729.toInt(), 0x5d657682)
                    else
                        Liquid.palette(
                            0x9f4b5970.toInt(),
                            0xa820293d.toInt(),
                            0xc4111c30.toInt(),
                            0x97374764.toInt(),
                        ),
                    floatArrayOf(0f, .12f, .78f, 1f),
                    Shader.TileMode.CLAMP,
                )
            )
            rim.setShader(
                LinearGradient(
                    0f,
                    0f,
                    (b.width()).toFloat(),
                    (b.height()).toFloat(),
                    intArrayOf(
                        0xfaffffff.toInt(),
                        0x36ffffff,
                        0x74ffffff,
                        0x22ffffff,
                        0xeaffffff.toInt(),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
            )
        }

        public override fun draw(canvas: Canvas) {
            val b: Rect = getBounds()
            canvas.drawRoundRect(
                0f,
                0f,
                (b.width()).toFloat(),
                (b.height()).toFloat(),
                radius,
                radius,
                glass,
            )
            canvas.drawRoundRect(
                0f,
                0f,
                (b.width()).toFloat(),
                (b.height()).toFloat(),
                radius,
                radius,
                tint,
            )
            run {
                var i: Int = 4
                while (i >= 1) {
                    val inset: Float = i * .55f * unit
                    rim.setStrokeWidth(2 * inset)
                    rim.setAlpha(if (i == 1) 255 else if (Liquid.clear) 43 else 24)
                    canvas.drawRoundRect(
                        inset,
                        inset,
                        b.width() - inset,
                        b.height() - inset,
                        radius - inset,
                        radius - inset,
                        rim,
                    )
                    i--
                }
            }
        }

        public override fun getOutline(outline: Outline) {
            outline.setRoundRect(getBounds(), radius)
        }

        public override fun setAlpha(alpha: Int) {
            glass.setAlpha(alpha)
        }

        public override fun setColorFilter(filter: ColorFilter?) {
            glass.setColorFilter(filter)
        }

        public override fun getOpacity(): Int {
            return PixelFormat.TRANSLUCENT
        }
    }

    private fun surface(radius: Int, top: Int, bottom: Int, edge: Int): GradientDrawable {
        val g: GradientDrawable =
            GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(top, bottom))
        g.setCornerRadius((dp(radius)).toFloat())
        g.setStroke(Math.max(1, dp(1)), edge)
        return g
    }

    private var groups: LinearLayout? = null
    private var group: LinearLayout? = null

    internal fun startGroups() {
        pending = null
        groups = line()
        groups!!.setClipChildren(false)
        append(groups!!, 115)
        nextGroup()
    }

    internal fun nextGroup() {
        if (group != null) groups!!.addView(View(host), dp(10), 1)
        group = LinearLayout(host)
        group!!.setOrientation(VERTICAL)
        group!!.setPadding(dp(4), dp(4), dp(4), dp(4))
        group!!.setBackground(surface(24, 0x45ffffff, 0x14ffffff, 0x48ffffff))
        groups!!.addView(group, cell(115))
    }

    internal fun endGroups() {
        group = null
        groups = null
    }

    internal fun attach(p: PopupWindow) {
        popup = p
    }

    internal fun button(v: View, action: Runnable, close: Boolean, radius: Int) {
        val bg: StateListDrawable = StateListDrawable()
        bg.addState(
            intArrayOf(android.R.attr.state_focused),
            surface(radius, 0xffffffff.toInt(), 0xc3ebf5ff.toInt(), 0xffffffff.toInt()),
        )
        bg.addState(
            IntArray(0),
            if (group == null) surface(radius, 0x3cffffff, 0x14ffffff, 0x43ffffff)
            else box(0, radius),
        )
        v.setBackground(bg)
        v.setFocusable(true)
        v.setOnClickListener({ x ->
            run {
                if (close) popup.dismiss()
                action.run()
            }
        })
        v.setOnFocusChangeListener({ x, focused ->
            run {
                if (x is TextView)
                    (x as TextView).setTextColor(if (focused) 0xff122038.toInt() else Color.WHITE)
                if (x is ImageView)
                    (x as ImageView).setColorFilter(
                        if (focused) 0xff122038.toInt() else Color.WHITE
                    )
                if (motion) {
                    val scale: Float = if (focused) 1.015f else 1f
                    x.animate()
                        .scaleX(scale)
                        .scaleY(scale)
                        .setDuration(125)
                        .setInterpolator(Motion.GLIDE)
                        .start()
                }
            }
        })
    }

    internal fun power(action: Runnable) {
        val t: TextView = text("", 15)
        t.setContentDescription(host.getString(R.string.power_menu))
        t.setCompoundDrawables(
            SettingsSidebar.badge(host, dp(27), 0xfffa535c.toInt(), POWER, 12),
            null,
            null,
            null,
        )
        button(t, action, true, 19)
        t.setPadding(dp(5), 0, dp(5), 0)
        val lp: LayoutParams = LayoutParams(dp(37), dp(37))
        lp.setMarginStart(dp(14))
        header.addView(t, lp)
    }

    private fun append(row: View, height: Int) {
        val lp: LayoutParams = LayoutParams(-1, dp(height))
        lp.topMargin = dp(8)
        body.addView(row, lp)
    }

    private var pending: LinearLayout? = null

    internal fun tile(label: CharSequence, path: String?, color: Int, action: Runnable) {
        if (group == null) {
            if (pending == null) {
                pending = line()
                pending!!.setClipChildren(false)
                append(pending!!, 54)
            } else pending!!.addView(View(host), dp(8), 1)
        }
        val t: TextView = text(label, 14)
        t.setContentDescription(label)
        val icon: Drawable? =
            if (path == null) host.getDrawable(R.mipmap.astra_icon)
            else SettingsSidebar.badge(host, dp(31), color, path, 12)
        icon!!.setBounds(0, 0, dp(31), dp(31))
        t.setCompoundDrawablesRelative(icon, null, null, null)
        t.setCompoundDrawablePadding(dp(9))
        button(t, action, !BT.equals(path) && !WIFI.equals(path) && !OUTPUT.equals(path), 22)
        if (BT.equals(path)) bluetoothTile = t
        if (WIFI.equals(path)) wifiTile = t
        if (OUTPUT.equals(path)) outputTile = t
        t.setPaddingRelative(dp(if (group == null) 12 else 7), 0, dp(6), 0)
        if (first == null) first = t
        if (group != null) {
            group!!.addView(t, LayoutParams(-1, 0, 1f))
        } else {
            pending!!.addView(t, cell(50))
            if (pending!!.getChildCount() == 3) pending = null
        }
    }

    internal fun full(label: CharSequence, path: String?, color: Int, action: Runnable) {
        pending = null
        tile(label, path, color, action)
        pending = null
    }

    private var devices: BluetoothPane? = null

    private lateinit var bluetoothTile: View

    internal fun inBluetooth(): Boolean {
        return devices != null
    }

    private lateinit var wifiTile: TextView
    private var outputTile: TextView? = null

    private var detailRows: LinearLayout? = null

    private lateinit var showNetworks: Runnable

    private var joining: Boolean = false

    internal fun inDetail(): Boolean {
        return detailRows != null
    }

    internal fun focusWifi() {
        wifiTile.requestFocus()
    }

    private var audioPage: Boolean = false

    internal fun inAudio(): Boolean {
        return audioPage
    }

    internal fun focusOutput() {
        if (outputTile != null) outputTile!!.requestFocus()
    }

    internal fun networkPage(join: Boolean): LinearLayout {
        return detailPage(join, false)
    }

    internal fun outputPage(): LinearLayout {
        return detailPage(false, true)
    }

    private fun detailPage(join: Boolean, audio: Boolean): LinearLayout {
        audioPage = audio
        removeCallbacks(sync)
        if (detailRows != null) body.removeView(detailRows)
        joining = join
        (header.getChildAt(0) as TextView).setText(
            if (audio) "Audio output" else if (join) "Join network" else "Wi-Fi"
        )
        run {
            var i: Int = 0
            while (i < body.getChildCount()) {
                body.getChildAt(i).setVisibility(GONE)
                i++
            }
        }
        detailRows = LinearLayout(host)
        detailRows!!.setOrientation(VERTICAL)
        body.addView(detailRows, -1, -2)
        val back: TextView = text("‹  " + (if (join) "Wi-Fi" else "Control Center"), 15)
        button(back, this::detailBack, false, 14)
        back.setPaddingRelative(dp(14), 0, 0, 0)
        detailRows!!.addView(back, -1, dp(42))
        (body.getParent() as ScrollView).scrollTo(0, 0)
        return detailRows!!
    }

    internal fun detailBack() {
        if (joining) {
            showNetworks.run()
            return
        }
        body.removeView(detailRows)
        detailRows = null
        (header.getChildAt(0) as TextView).setText("Control Center")
        run {
            var i: Int = 0
            while (i < body.getChildCount()) {
                body.getChildAt(i).setVisibility(VISIBLE)
                i++
            }
        }
        if (audioPage) focusOutput() else focusWifi()
        audioPage = false
        post(sync)
    }

    internal fun leaveDetail() {
        detailRows = null
        popup.dismiss()
    }

    internal fun wifi(detailRows: Runnable, settings: Runnable) {
        showNetworks = detailRows
        tile("Wi-Fi", WIFI, 0xff208aff.toInt(), detailRows)
        wifiTile.setSingleLine(false)
        wifiTile.setMaxLines(2)
        wifiTile.setOnLongClickListener({ v ->
            run {
                popup.dismiss()
                settings.run()
                return@run true
            }
        })
    }

    internal fun networkStatus(status: String, color: Int) {
        val label: String =
            if ("Wi-Fi".equals(status)) status else "Wi-Fi\n" + status.replace('\n', ' ')
        val caption: android.text.SpannableString = android.text.SpannableString(label)
        if (label.length > 6)
            caption.setSpan(android.text.style.RelativeSizeSpan(.86f), 6, label.length, 0)
        wifiTile.setText(caption)
        wifiTile.setContentDescription(label)
        val icon: Drawable = SettingsSidebar.badge(host, dp(31), color, WIFI, 12)
        icon.setBounds(0, 0, dp(31), dp(31))
        wifiTile.setCompoundDrawablesRelative(icon, null, null, null)
    }

    internal fun bluetooth() {
        tile("Bluetooth", BT, 0xff427dfa.toInt(), this::openBluetooth)
    }

    internal fun openBluetooth() {
        if (devices != null) return
        removeCallbacks(sync)
        (header.getChildAt(0) as TextView).setText("Bluetooth")
        run {
            var i: Int = 0
            while (i < body.getChildCount()) {
                body.getChildAt(i).setVisibility(GONE)
                i++
            }
        }
        devices = BluetoothPane(host, this, this::closeBluetooth)
        body.addView(devices, -1, -2)
        devices!!.display()
        (body.getParent() as ScrollView).scrollTo(0, 0)
    }

    private fun closeBluetooth() {
        devices!!.stop()
        body.removeView(devices)
        devices = null
        (header.getChildAt(0) as TextView).setText("Control Center")
        run {
            var i: Int = 0
            while (i < body.getChildCount()) {
                body.getChildAt(i).setVisibility(VISIBLE)
                i++
            }
        }
        bluetoothTile.requestFocus()
        post(sync)
    }

    internal fun player() {
        pending = null
        val row: LinearLayout = line()
        row.setBackground(surface(25, 0x62091324, 0x240e152b, 0x57ffffff))
        row.setPadding(dp(10), 0, dp(10), 0)
        cover = ImageView(host)
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP)
        cover.setBackground(box(0x30ffffff, 11))
        cover.setClipToOutline(true)
        row.addView(cover, dp(52), dp(52))
        val info: LinearLayout = LinearLayout(host)
        info.setOrientation(VERTICAL)
        info.setPadding(dp(10), 0, dp(4), 0)
        title = text("", 15)
        info.addView(title)
        artist = text("", 13)
        info.addView(artist)
        artist.setTextColor(0xbfffffff.toInt())
        row.addView(info, LayoutParams(0, -2, 1f))
        val names: Array<String> = arrayOf("Previous", "Play", "Next")
        run {
            var i: Int = 0
            while (i < 3) {
                val index: Int = i
                val b: ImageView = ImageView(host)
                b.setContentDescription(names[i])
                b.setColorFilter(Color.WHITE)
                if (i == 1) play = b
                else
                    b.setImageResource(
                        if (i == 0) android.R.drawable.ic_media_previous
                        else android.R.drawable.ic_media_next
                    )
                button(b, { media.transport(index) }, false, 21)
                b.setPadding(dp(8), dp(8), dp(8), dp(8))
                val lp: LayoutParams = LayoutParams(dp(38), dp(38))
                lp.setMarginStart(dp(5))
                row.addView(b, lp)
                i++
            }
        }
        append(row, 74)
    }

    private val sync: Runnable =
        object : Runnable {
            public override fun run() {
                if (!isAttachedToWindow()) return
                if (!TextUtils.equals(title.getText(), media.title)) title.setText(media.title)
                if (!TextUtils.equals(artist.getText(), media.artist)) artist.setText(media.artist)
                if (art !== media.cover || cover.getDrawable() == null) {
                    art = media.cover
                    if (art == null)
                        cover.setImageDrawable(
                            SettingsSidebar.badge(
                                host,
                                dp(52),
                                0xffea426c.toInt(),
                                "M9 17 V6 L19 4 V15 M9 9 L19 7 M9 17 A2.7 2.2 0 1 1 8.99 16.9 M19 15 A2.7 2.2 0 1 1 18.99 14.9",
                                6,
                            )
                        )
                    else cover.setImageBitmap(art)
                }
                val icon: Int =
                    if (media.playing) android.R.drawable.ic_media_pause
                    else android.R.drawable.ic_media_play
                if (playIcon != icon) {
                    playIcon = icon
                    play.setImageResource(icon)
                    play.setContentDescription(if (media.playing) "Pause" else "Play")
                }
                postDelayed(this, 600)
            }
        }

    internal fun show(root: View, rtl: Boolean, animate: Boolean, reduced: Boolean) {
        backdrop(root, rtl)
        popup.showAtLocation(root, Gravity.NO_GRAVITY, 0, 0)
        first!!.requestFocus()
        post(sync)
        if (animate) {
            setAlpha(0f)
            if (!reduced) setTranslationX((dp(if (rtl) -30 else 30)).toFloat())
            animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration((if (reduced) Motion.REDUCED_MS else 190).toLong())
                .setInterpolator(Motion.GLIDE)
                .start()
        }
    }

    protected override fun onDetachedFromWindow() {
        removeCallbacks(sync)
        super.onDetachedFromWindow()
    }

    protected override fun onMeasure(w: Int, h: Int) {
        val max: Int =
            Math.min(
                getResources().getDisplayMetrics().heightPixels - dp(56),
                MeasureSpec.getSize(h),
            )
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST))
    }

    companion object {
        @JvmField
        internal val SLIDERS: String =
            "M4 7 H10 M14 7 H20 M4 17 H13 M17 17 H20 M9 4 A3 3 0 1 0 9 10 A3 3 0 1 0 9 4 M15 14 A3 3 0 1 0 15 20 A3 3 0 1 0 15 14"

        @JvmField
        internal val WIFI: String =
            "M2 9 Q12 0 22 9 M5 12 Q12 6 19 12 M8 15 Q12 12 16 15 M11.5 18 H12.5"

        @JvmField internal val BT: String = "M6 6 L18 16 L12 21 V3 L18 8 L6 18"

        @JvmField
        internal val APPS: String =
            "M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H20 V20 H14 Z"

        @JvmField
        internal val OUTPUT: String =
            "M3 9 H7 L12 5 V19 L7 15 H3 Z M16 9 Q19 12 16 15 M19 6 Q25 12 19 18"

        @JvmField
        internal val INPUT: String =
            "M3 6 H21 V14 L17 19 H7 L3 14 Z M7 10 H17 M9 10 V13 M12 10 V13 M15 10 V13"

        @JvmField internal val DOCK: String = "M2 6 H22 V18 H2 Z M7 11 V14 M12 11 V14 M17 11 V14"

        @JvmField internal val ORDER: String = "M3 8 H20 L16 4 M21 16 H4 L8 20"

        @JvmField internal val MOON: String = "M20 15 A9 9 0 0 1 9 3 A9 9 0 1 0 20 15 Z"

        @JvmField internal val POWER: String = "M12 3 V12 M7 6 A8 8 0 1 0 17 6"

        @JvmField internal val HOME: String = "M2 11 L12 3 L22 11 M5 9 V21 H10 V14 H14 V21 H19 V9"
    }
}
