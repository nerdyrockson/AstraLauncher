package com.gathin.tvhome

import android.animation.ArgbEvaluator
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

/** Shared by the Home clock and DreamService. Only the Home clock shows personal details. */
internal class ClockScene(root: View, config: Config, private val saverName: String?) {
    private val handler = Handler(Looper.getMainLooper())
    private val random = Random()
    private val content = root.findViewById<View>(R.id.dreamContent)
    private val ambient = root.findViewById<ImageView>(R.id.dreamAmbient)
    private val refresh = ClockRefresh(content)
    private val glow = GradientDrawable().apply { gradientType = GradientDrawable.RADIAL_GRADIENT }
    private var colorIndex = random.nextInt(palette.size)
    private var glowColor = palette[colorIndex]
    private val glowEnabled = config.clockGlow
    private var step = 0

    private val rotation = if (config.clockWallpaper) config.wallpapers.toList() else emptyList()
    private val rotationMs = config.wallpaperRotationMinutes * MINUTE
    private val order = config.wallpaperOrder
    private val moods = config.wallpaperMoods
    private val shade = (config.clockWallpaperDim * 255 / 100) shl 24
    private val trueColor = config.wallpaperTrueColor
    private var picture: File? = null
    private var shownMs = 0L
    private var wallpaperShown = false
    private var generation = 0

    init {
        val prefs = root.context.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
        (ambient.parent as View).foreground = ColorDrawable(shades[dimLevel(prefs)])
        ambient.background = if (glowEnabled) glow else null
        ambient.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            glow.gradientRadius = (right - left) * .55f
        }
        setGlow(glowColor)
        if (saverName != null) {
            val weather = content.findViewById<TextView>(R.id.saverWeather)
            weather.visibility = View.VISIBLE
            WeatherPill.showSaver(weather)
            updateGreeting()
        }
        if (rotation.isNotEmpty()) {
            val shown =
                root.context
                    .getSharedPreferences("wallpaper_rotation", Context.MODE_PRIVATE)
                    .getString("image", "")
            picture = WallpaperRotation.find(rotation, shown) ?: rotation.first()
        }
    }

    private val tick =
        object : Runnable {
            override fun run() {
                content
                    .animate()
                    .alpha(0f)
                    .setDuration(900)
                    .withLayer()
                    .withEndAction {
                        if (saverName != null) {
                            step++
                            updateGreeting()
                        }
                        placeClock()
                        content.animate().alpha(1f).setDuration(1200).withLayer().start()
                    }
                    .start()
                shiftGlow()
                advanceWallpaper()
                handler.postDelayed(this, MINUTE)
            }
        }

    private val reveal = Runnable {
        placeClock()
        content.animate().alpha(1f).setDuration(1200).start()
    }

    fun start() {
        step = 0
        content.alpha = 0f
        content.removeCallbacks(reveal)
        content.post(reveal)
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, MINUTE)
        refresh.start()
        if (!wallpaperShown) picture?.let(::loadWallpaper)
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        refresh.stop()
        content.removeCallbacks(reveal)
        content.animate().cancel()
        generation++
    }

    private fun updateGreeting() {
        val name = saverName ?: return
        val id =
            when (LocalDateTime.now().hour) {
                in 5..11 -> R.string.good_morning
                in 12..16 -> R.string.good_afternoon
                in 17..21 -> R.string.good_evening
                else -> R.string.good_night
            }
        val line = content.resources.getString(id)
        content.findViewById<TextView>(R.id.saverGreeting).text =
            if (name.isEmpty()) line
            else content.resources.getString(R.string.greeting_with_name, line, name)
    }

    private fun placeClock() {
        val parent = content.parent as? View ?: return
        val w = parent.width.toFloat()
        val h = parent.height.toFloat()
        if (w <= 0 || h <= 0) return
        if (saverName != null) {
            val (dx, dy) = offset(step, w, h, content.width, content.height)
            content.translationX = dx
            content.translationY = dy
            glow.setGradientCenter(.5f + dx / w, .5f + dy / h)
        } else {
            content.x = (w - content.width).coerceAtLeast(0f) * (.1f + .8f * random.nextFloat())
            content.y = (h - content.height).coerceAtLeast(0f) * (.1f + .8f * random.nextFloat())
            glow.setGradientCenter(
                (content.x + content.width / 2f) / w,
                (content.y + content.height / 2f) / h,
            )
        }
    }

    private fun advanceWallpaper() {
        if (rotationMs <= 0 || rotation.size < 2) return
        shownMs += MINUTE
        if (shownMs < rotationMs) return
        shownMs = 0
        val candidates =
            if (moods.isEmpty()) rotation
            else {
                val now = LocalDateTime.now()
                val res = ambient.resources
                val sun =
                    WallpaperMood.sun(
                        now.toLocalDate(),
                        res.getString(R.string.latitude),
                        res.getString(R.string.longitude),
                        ZoneId.systemDefault(),
                    )
                WallpaperMood.select(
                    rotation,
                    moods,
                    WallpaperMood.timeOfDay(now.hour * 60 + now.minute, sun[0], sun[1]),
                )
            }
        val next = WallpaperRotation.pick(candidates, picture?.name, order, random) ?: return
        if (next == picture) return
        picture = next
        wallpaperShown = false
        loadWallpaper(next)
    }

    private fun loadWallpaper(file: File) {
        val res = ambient.resources
        val w = res.displayMetrics.widthPixels
        val h = res.displayMetrics.heightPixels
        val request = ++generation
        kotlin.concurrent.thread(name = "clock-wallpaper") {
            val bitmap = decode(file, w, h, trueColor) ?: return@thread
            handler.post {
                // A late decode must never replace a newer image or revive a stopped screen.
                if (request != generation || wallpaperShown) {
                    bitmap.recycle()
                } else {
                    wallpaperShown = true
                    ambient.background = null
                    ambient.setImageDrawable(
                        LayerDrawable(arrayOf(BitmapDrawable(res, bitmap), ColorDrawable(shade)))
                    )
                }
            }
        }
    }

    private fun shiftGlow() {
        if (wallpaperShown || !glowEnabled) return
        val from = glowColor
        colorIndex = (colorIndex + 1) % palette.size
        val to = palette[colorIndex]
        val mix = ArgbEvaluator()
        // Sixteen updates over eight seconds avoid full-screen redraws on every frame.
        for (i in 1..16) handler.postDelayed(
            { setGlow(mix.evaluate(i / 16f, from, to) as Int) },
            i * 500L,
        )
    }

    private fun setGlow(color: Int) {
        glowColor = color
        val rgb = color and 0xffffff
        glow.colors = intArrayOf(0x40000000 or rgb, 0x14000000 or rgb, rgb)
    }

    companion object {
        const val DIM_KEY = "screensaver_dim"
        @JvmField val LEVELS = arrayOf("Normal", "Dim", "Extra dim")
        private val shades = intArrayOf(0, 0x99000000.toInt(), 0xd9000000.toInt())
        private const val MINUTE = 60_000L
        private val palette = intArrayOf(0x2b5cff, 0x00a39a, 0x8a3ffc, 0xe0661b, 0xd6336c)

        @JvmStatic
        fun dimLevel(prefs: SharedPreferences) =
            prefs.getInt(DIM_KEY, 0).takeIf { it in shades.indices } ?: 0

        fun offset(step: Int, w: Float, h: Float, width: Int, height: Int): Pair<Float, Float> {
            if (step == 0) return 0f to 0f
            val angle = step * 2.39996323
            val x = ((w - width) / 2 - .085f * w).coerceAtLeast(0f)
            val y = ((h - height) / 2 - .08f * h).coerceAtLeast(0f)
            return x * cos(angle).toFloat() to y * sin(angle).toFloat()
        }

        private fun decode(file: File, w: Int, h: Int, deep: Boolean): Bitmap? {
            if (w <= 0 || h <= 0) return null
            return try {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, options)
                val sample = WallpaperSize.sampleSize(options.outWidth, options.outHeight, w, h)
                val width = options.outWidth / sample
                val height = options.outHeight / sample
                if (!WallpaperSize.accepted(width, height)) return null
                options.inJustDecodeBounds = false
                options.inSampleSize = sample
                WallpaperSize.coverScale(width, height, w, h)?.let {
                    options.inScaled = true
                    options.inDensity = it[0]
                    options.inTargetDensity = it[1]
                }
                options.inPreferredConfig =
                    if (deep) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
                options.inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
                BitmapFactory.decodeFile(file.path, options)
            } catch (_: Exception) {
                null
            } catch (_: OutOfMemoryError) {
                null
            }
        }
    }
}
