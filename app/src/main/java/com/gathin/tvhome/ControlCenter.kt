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
        timeBlock =
            LinearLayout(host).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                addView(clockLine(27, "h:mm a", "HH:mm"))
                addView(clockLine(13, "EEE, d MMMM", "EEE, d MMMM").apply { alpha = .78f })
            }
        header.addView(timeBlock, cell(56))
        detailTitle = text("", 21)
        header.addView(detailTitle, cell(56))
        hint = text("", 13).apply { gravity = Gravity.CENTER }
        page(null)
        addView(header, -1, dp(56))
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

    private lateinit var hint: TextView
    private var shortcutRow: LinearLayout? = null
    private lateinit var links: LinearLayout
    private lateinit var timeBlock: LinearLayout
    private lateinit var detailTitle: TextView
    private lateinit var transport: LinearLayout
    private var weather: TextView? = null
    private var isWeather: Boolean? = null

    private fun page(label: String?) {
        detailTitle.text = label
        detailTitle.visibility = if (label == null) GONE else VISIBLE
        timeBlock.visibility = if (label == null) VISIBLE else GONE
        hint.visibility = if (label == null) VISIBLE else GONE
    }

    private fun clockLine(size: Int, twelve: String, twentyFour: String) =
        TextClock(host).apply {
            format12Hour = twelve
            format24Hour = twentyFour
            textSize = size.toFloat()
            setTextColor(Color.WHITE)
            typeface = resources.getFont(R.font.outfit_medium)
            includeFontPadding = false
        }

    private fun glyph(path: String, size: Int): Drawable {
        val bitmap = Bitmap.createBitmap(dp(size), dp(size), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = dp(size) / 24f
        canvas.scale(scale, scale)
        canvas.drawPath(
            androidx.core.graphics.PathParser.createPathFromPathData(path)!!,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = 1.8f
                color = Color.WHITE
            },
        )
        return BitmapDrawable(resources, bitmap)
    }

    private fun round(label: CharSequence, path: String, size: Int, action: Runnable): ImageView {
        val icon = ImageView(host)
        icon.contentDescription = label
        icon.setImageDrawable(glyph(path, size / 2))
        icon.scaleType = ImageView.ScaleType.CENTER
        button(icon, action, path != OUTPUT, size)
        val focus = icon.onFocusChangeListener
        icon.onFocusChangeListener = OnFocusChangeListener { v, focused ->
            focus?.onFocusChange(v, focused)
            if (focused) hint.text = label
        }
        return icon
    }

    internal fun settings(action: Runnable) {
        header.addView(
            round(host.getString(R.string.launcher_settings), GEAR, 44, action),
            dp(44),
            dp(44),
        )
    }

    internal fun startGroups() {
        links = line()
        append(links, 62)
    }

    private fun connect(label: String, path: String, action: Runnable): TextView {
        val t = text(label, 14)
        t.setSingleLine(false)
        t.maxLines = 2
        t.compoundDrawablePadding = dp(7)
        t.setPaddingRelative(dp(10), 0, dp(7), 0)
        t.setCompoundDrawablesRelative(
            SettingsSidebar.badge(host, dp(31), 0xff228afa.toInt(), path, 12),
            null,
            null,
            null,
        )
        button(t, action, false, 32)
        if (links.childCount != 0) links.addView(View(host), dp(8), 1)
        links.addView(t, cell(62))
        if (first == null) first = t
        return t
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
        bg.addState(IntArray(0), surface(radius, 0x3cffffff, 0x14ffffff, 0x43ffffff))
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
                if (focused && !inDetail() && !inBluetooth()) hint.text = x.contentDescription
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

    private fun append(row: View, height: Int) {
        body.addView(row, LayoutParams(-1, dp(height)).apply { topMargin = dp(8) })
    }

    internal fun tile(label: CharSequence, path: String, color: Int, action: Runnable) {
        val row =
            shortcutRow?.takeIf { it.childCount < 4 }
                ?: line().also {
                    shortcutRow = it
                    append(it, 61)
                }
        val slot = FrameLayout(host)
        val icon = round(label, path, 59, action)
        if (path == OUTPUT) outputTile = icon
        if (path == POWER) icon.setColorFilter(0xffff8588.toInt())
        slot.addView(icon, FrameLayout.LayoutParams(dp(59), dp(59), Gravity.CENTER))
        row.addView(slot, cell(61))
    }

    internal fun full(label: CharSequence, path: String, color: Int, action: Runnable) {
        if (path != HOME) {
            tile(label, path, color, action)
            return
        }
        val update = text(label, 14)
        update.gravity = Gravity.CENTER
        button(update, action, true, 20)
        append(update, 40)
    }

    private var devices: BluetoothPane? = null

    private lateinit var bluetoothTile: View

    internal fun inBluetooth(): Boolean {
        return devices != null
    }

    private lateinit var wifiTile: TextView
    private var outputTile: ImageView? = null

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
        page(if (audio) "Audio output" else if (join) "Join network" else "Wi-Fi")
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
        page(null)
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
        wifiTile = connect("Wi-Fi", WIFI, detailRows)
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
        bluetoothTile = connect("Bluetooth", BT, this::openBluetooth)
    }

    internal fun openBluetooth() {
        if (devices != null) return
        removeCallbacks(sync)
        page("Bluetooth")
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
        page(null)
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

    private inner class Level(private val sound: Boolean) : View(host) {
        private val audio = host.getSystemService(android.media.AudioManager::class.java)
        private val home = host.findViewById<View>(R.id.root)
        private val label = if (sound) "Volume" else "Home brightness"
        private val icon = glyph(if (sound) OUTPUT else SUN, 25)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val clip = Path()
        private val bounds = RectF()
        private var level = 1f
        private var editing = false
        private val stream = android.media.AudioManager.STREAM_MUSIC
        private val fixed = sound && (audio == null || audio.isVolumeFixed)

        init {
            isFocusable = true
            setOnFocusChangeListener { _, focused ->
                editing = false
                if (focused) refresh()
                invalidate()
            }
            setOnClickListener {
                if (!fixed) editing = !editing
                refresh()
                invalidate()
            }
            refresh()
        }

        fun refresh() {
            val value =
                if (sound && audio != null)
                    audio.getStreamVolume(stream).toFloat() /
                        audio.getStreamMaxVolume(stream).coerceAtLeast(1)
                else home.alpha
            if (value != level) {
                level = value
                invalidate()
            }
            val status =
                when {
                    fixed -> "Fixed volume"
                    editing -> "$label   ${Math.round(level * 100)}%    ↑ ↓   ·   OK to finish"
                    else -> "$label   ${Math.round(level * 100)}%   ·   OK to adjust"
                }
            contentDescription = status
            if (isFocused) hint.text = status
        }

        override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
            if (
                !editing || (code != KeyEvent.KEYCODE_DPAD_UP && code != KeyEvent.KEYCODE_DPAD_DOWN)
            )
                return super.onKeyDown(code, event)
            val direction = if (code == KeyEvent.KEYCODE_DPAD_UP) 1 else -1
            if (sound) {
                try {
                    audio?.adjustStreamVolume(stream, direction, 0)
                } catch (_: SecurityException) {
                    editing = false
                    hint.text = "Use the TV volume buttons"
                    invalidate()
                    return true
                }
            } else home.alpha = (home.alpha + .1f * direction).coerceIn(.3f, 1f)
            refresh()
            return true
        }

        override fun onDraw(canvas: Canvas) {
            val r = width / 2f
            val border = if (isFocused) dp(3).toFloat() else density
            bounds.set(border / 2, border / 2, width - border / 2, height - border / 2)
            clip.reset()
            clip.addRoundRect(bounds, r, r, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawColor(0x66061022)
            val top = height * (1f - level)
            paint.style = Paint.Style.FILL
            paint.color = if (editing) 0xff99ddff.toInt() else 0xf2ffffff.toInt()
            canvas.drawRect(0f, top, width.toFloat(), height.toFloat(), paint)
            canvas.restore()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = border
            paint.color = if (isFocused) Color.WHITE else 0x55ffffff
            canvas.drawPath(clip, paint)
            val x = (width - dp(25)) / 2
            val y = height - dp(45)
            icon.setBounds(x, y, x + dp(25), y + dp(25))
            icon.setTint(if (level > .23f) 0xff253347.toInt() else Color.WHITE)
            icon.draw(canvas)
        }
    }

    private lateinit var volume: Level
    private lateinit var smart: LinearLayout

    internal fun player() {
        val row = line()
        smart =
            LinearLayout(host).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(9), dp(8), dp(9), dp(8))
                background = surface(27, 0x45ffffff, 0x14ffffff, 0x48ffffff)
            }
        row.addView(smart, cell(132))
        row.addView(View(host), dp(8), 1)
        val levels = line()
        volume = Level(true)
        levels.addView(Level(false), cell(132))
        levels.addView(View(host), dp(8), 1)
        levels.addView(volume, cell(132))
        row.addView(levels, cell(132))
        append(row, 132)
        cover = ImageView(host).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        smart.addView(cover, dp(40), dp(40))
        title = text("", 14).apply { gravity = Gravity.CENTER }
        artist =
            text("", 12).apply {
                gravity = Gravity.CENTER
                alpha = .8f
            }
        smart.addView(title, -1, dp(28))
        smart.addView(artist, -1, dp(18))
        weather = host.findViewById<TextView>(R.id.btnWeather)
        transport = line()
        smart.addView(transport, -1, dp(36))
        val names = listOf("Previous", "Play", "Next")
        for (i in names.indices) {
            val b = ImageView(host)
            b.contentDescription = names[i]
            b.setColorFilter(Color.WHITE)
            if (i == 1) play = b
            else
                b.setImageResource(
                    if (i == 0) android.R.drawable.ic_media_previous
                    else android.R.drawable.ic_media_next
                )
            button(b, { media.transport(i) }, false, 20)
            b.setPadding(dp(6), dp(6), dp(6), dp(6))
            transport.addView(
                b,
                cell(34).apply {
                    marginStart = dp(1)
                    marginEnd = dp(1)
                },
            )
        }
    }

    private fun updateCard() {
        val idle = media.current == null
        if (isWeather != idle) {
            isWeather = idle
            val hadFocus = smart.hasFocus()
            transport.visibility = if (idle) GONE else VISIBLE
            smart.isFocusable = idle
            smart.isClickable = idle
            if (idle) {
                button(smart, { weather?.performClick() }, true, 27)
                smart.contentDescription = "Weather"
                smart.setOnFocusChangeListener { _, focused ->
                    title.setTextColor(if (focused) 0xff122038.toInt() else Color.WHITE)
                    artist.setTextColor(title.currentTextColor)
                    if (focused) hint.text = "Weather"
                }
                cover.setImageDrawable(
                    weather?.compoundDrawablesRelative?.get(0)?.constantState?.newDrawable()
                        ?: glyph(SUN, 30)
                )
                cover.scaleType = ImageView.ScaleType.FIT_CENTER
                art = null
            } else {
                smart.setOnClickListener(null)
                smart.isClickable = false
                smart.onFocusChangeListener = null
                smart.contentDescription = null
                smart.background = surface(27, 0x45ffffff, 0x14ffffff, 0x48ffffff)
                title.setTextColor(Color.WHITE)
                artist.setTextColor(Color.WHITE)
                cover.setImageDrawable(null)
                cover.scaleType = ImageView.ScaleType.CENTER_CROP
            }
            if (hadFocus) (if (idle) smart else play).requestFocus()
        }
        if (idle) {
            title.textSize = 23f
            title.text = weather?.text?.toString().orEmpty().substringBefore(" · ").ifBlank { "—" }
            artist.text = WeatherPill.city(host).ifBlank { "Set weather city" }
        } else {
            title.textSize = 14f
            title.text = media.title
            artist.text = media.artist
        }
    }

    private val sync: Runnable =
        object : Runnable {
            public override fun run() {
                if (!isAttachedToWindow()) return
                volume.refresh()
                updateCard()
                if (isWeather == false && (art !== media.cover || cover.drawable == null)) {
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
        addView(hint, -1, dp(29))
        backdrop(root, rtl)
        popup.showAtLocation(root, Gravity.NO_GRAVITY, 0, 0)
        first!!.requestFocus()
        post(sync)
        if (animate) {
            pivotX = if (rtl) 0f else layoutParams.width.toFloat()
            pivotY = 0f
            if (!reduced) {
                scaleX = .91f
                scaleY = .91f
            }
            setAlpha(0f)
            if (!reduced) setTranslationX((dp(if (rtl) -30 else 30)).toFloat())
            animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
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
        private const val GEAR =
            "M9 5 L10 2 H14 L15 5 L18 6 L21 6 L22 10 L20 12 L21 15 L20 18 L17 18 L15 20 L14 22 H10 L9 19 L6 18 H3 L2 14 L4 12 L3 9 L4 6 L7 6 Z M16 12 A4 4 0 1 1 8 12 A4 4 0 1 1 16 12"
        private const val SUN =
            "M17 12 A5 5 0 1 1 7 12 A5 5 0 1 1 17 12 M12 1 V4 M12 20 V23 M1 12 H4 M20 12 H23 M4 4 L6 6 M18 18 L20 20 M4 20 L6 18 M18 6 L20 4"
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
