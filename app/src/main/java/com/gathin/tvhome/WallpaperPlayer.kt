package com.gathin.tvhome

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.ArrayList
import java.util.Collections
import java.util.Random
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Displays and rotates a theme's local wallpaper images while Home is visible. */
final internal class WallpaperPlayer {
    private val root: FrameLayout

    private val image: ImageView

    internal fun drawSplashBackground(canvas: android.graphics.Canvas) {
        if (image.getDrawable() != null) {
            canvas.save()
            image.draw(canvas)
            canvas.restore()
        } else if (root.getBackground() != null) {
            root.getBackground().draw(canvas)
        }
    }

    private val backgroundColor: Int

    private val files: MutableList<File>

    private val interval: Long

    private val order: String

    private val preferences: SharedPreferences

    private val decoder: ExecutorService = Executors.newSingleThreadExecutor()

    private val random: Random = Random()

    private val width: Int

    /** config wallpaper_true_color: ARGB_8888 instead of RGB_565. */
    private val bitmapConfig: Bitmap.Config

    private val height: Int

    /**
     * wallpaper_dim as an ARGB black, painted into each picture once instead of a full-screen shade
     * view.
     */
    private val dimColor: Int

    /** The picture on screen, released once the next one has been drawn. */
    private var current: Bitmap? = null

    private var active: Boolean = false

    private var closed: Boolean = false

    private var loading: Boolean = false

    private var displayed: String = ""

    /**
     * wallpaper_captions: the shown picture's name from wallpapers/captions.txt; null when off or
     * there are none.
     */
    private val caption: TextView?

    private val names: MutableMap<String, String>

    /** The grid is scrolled away from the dock, so the caption is faded out (scrolledAway). */
    private var captionAway: Boolean = false

    /** wallpaper_moods: the collection's groups by time of day; empty rotates through all of it. */
    private val moods: MutableMap<String, MutableSet<String>>

    /**
     * config.xml latitude and longitude for the sun's times, and today's {sunrise, sunset} once
     * worked out.
     */
    private val latitude: String
    private val longitude: String

    private var sunDay: LocalDate? = null

    private lateinit var sun: IntArray

    internal constructor(context: Context, root: FrameLayout, config: Config) {
        this.root = root
        backgroundColor = config.backgroundColor
        files = ArrayList(config.wallpapers)
        interval = config.wallpaperRotationMinutes * 60_000L
        bitmapConfig =
            if (config.wallpaperTrueColor) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        // The dim is painted into the picture (decode), so no full-screen shade layer is drawn on
        // every frame.
        dimColor = if (config.wallpaperDim > 0) (config.wallpaperDim * 255 / 100) shl 24 else 0
        order = config.wallpaperOrder
        preferences = context.getSharedPreferences("wallpaper_rotation", Context.MODE_PRIVATE)
        moods = config.wallpaperMoods
        latitude = if (moods.isEmpty()) "" else context.getString(R.string.latitude)
        longitude = if (moods.isEmpty()) "" else context.getString(R.string.longitude)
        // Playback state belongs to one collection. Changing the collection starts from its first
        // picture instead of resuming a filename that belonged to the previous one.
        val collection: String = collectionKey(files)
        if (!collection.equals(preferences.getString("collection", ""))) {
            preferences
                .edit()
                .putString("collection", collection)
                .remove("image")
                .remove("changed")
                .apply()
        }
        val metrics: DisplayMetrics = context.getResources().getDisplayMetrics()
        width = metrics.widthPixels
        height = metrics.heightPixels
        image = ImageView(context)
        image.setScaleType(ImageView.ScaleType.CENTER_CROP)
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
        names =
            if (config.wallpaperCaptions && config.wallpaperEnabled && !files.isEmpty())
                WallpaperCaptions.read(files.get(0).getParentFile())
            else Collections.emptyMap()
        caption = if (names.isEmpty()) null else makeCaption(context, root)
        if (config.wallpaperEnabled && !files.isEmpty()) {
            root.addView(
                image,
                0,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            showFirst()
        }
    }

    /**
     * The picture Home opens with is decoded right here, on the main thread, as the single
     * wallpaper always was: Home's first frame already has it instead of drawing the plain colour
     * and the picture popping in later. Only the later changes of a rotation decode in the
     * background.
     */
    private fun showFirst() {
        val previous: String? = preferences.getString("image", "")
        var playable: List<File> = playable()
        var first: File? = WallpaperRotation.find(playable, previous)
        if (first == null) first = WallpaperRotation.pick(playable, previous, order, random)
        while (first != null) {
            val bitmap: Bitmap? = decode(first)
            if (bitmap != null) {
                show(bitmap)
                // The picture covers the whole screen: the root's plain colour under it is
                // overdraw.
                root.setBackground(null)
                displayed = first.getName()
                showCaption(false)
                if (!displayed.equals(previous)) {
                    preferences
                        .edit()
                        .putString("image", displayed)
                        .putLong("changed", System.currentTimeMillis())
                        .apply()
                }
                return
            }
            files.remove(first)
            // unreadable or over 4K: try another, or keep the plain colour
            playable = playable()
            first = WallpaperRotation.pick(playable, previous, order, random)
        }
    }

    internal fun start() {
        active = true
        update()
    }

    internal fun stop() {
        active = false
    }

    /**
     * Drops the wallpaper texture when Home is hidden and Android asks the process to free memory.
     */
    internal fun releaseForMemoryPressure() {
        if (current == null) return
        image.setImageDrawable(null)
        // The renderer may still have a queued frame that references this hardware bitmap. Drop our
        // references and
        // let Android reclaim its native buffer after rendering releases it instead of recycling it
        // mid-frame.
        current = null
        displayed = ""
        root.setBackground(BlueWaves(root.getContext()))
    }

    /**
     * The pictures the rotation picks from now: wallpaper_moods' group for the time of day, or the
     * whole collection.
     */
    private fun playable(): List<File> {
        if (moods.isEmpty()) return files
        val now: LocalDateTime = LocalDateTime.now()
        if (!now.toLocalDate().equals(sunDay)) {
            sunDay = now.toLocalDate()
            sun = WallpaperMood.sun(now.toLocalDate(), latitude, longitude, ZoneId.systemDefault())
        }
        return WallpaperMood.select(
            files,
            moods,
            WallpaperMood.timeOfDay(now.getHour() * 60 + now.getMinute(), sun[0], sun[1]),
        )
    }

    internal fun close() {
        active = false
        closed = true
        decoder.shutdownNow()
    }

    internal fun update() {
        if (!active || closed || loading || files.isEmpty()) return
        val previous: String? = preferences.getString("image", "")
        // A picture outside the time of day's group (the group changed) is replaced at once, not
        // after the interval.
        val playable: List<File> = playable()
        var selected: File? = WallpaperRotation.find(playable, previous)
        val changed: Long = preferences.getLong("changed", 0)
        if (
            selected == null || WallpaperRotation.due(changed, System.currentTimeMillis(), interval)
        ) {
            selected = WallpaperRotation.pick(playable, previous, order, random)
        }
        if (selected == null || selected.getName().equals(displayed)) return
        val next: File = selected
        loading = true
        decoder.execute({
            run {
                val bitmap: Bitmap? = decode(next)
                root.post({
                    run {
                        loading = false
                        if (closed || !active) {
                            if (bitmap != null) bitmap.recycle()
                            return@run
                        }
                        if (bitmap == null) {
                            files.remove(next)
                            Log.w(
                                "TvHome.Wallpaper",
                                "Skipping unreadable image: " + next.getName(),
                            )
                            update()
                            return@run
                        }
                        show(bitmap)
                        displayed = next.getName()
                        showCaption(true)
                        if (!displayed.equals(previous) || changed == 0.toLong()) {
                            preferences
                                .edit()
                                .putString("image", displayed)
                                .putLong("changed", System.currentTimeMillis())
                                .apply()
                        }
                    }
                })
            }
        })
    }

    /**
     * Home scrolled away from the dock (true) or back to it (false). The caption sits on the
     * screen, not in the grid, so rows scrolled up under it would put the text over the tiles: it
     * fades out while the grid is scrolled.
     */
    internal fun scrolledAway(away: Boolean) {
        if (caption == null || away == captionAway) return
        captionAway = away
        val holder: View = caption.getParent() as View
        holder.animate().cancel()
        holder.animate().alpha(if (away) 0f else 1f).setDuration(if (away) 150 else 300).start()
    }

    /**
     * The displayed picture's name, faded across a change; a picture without a name hides the
     * caption.
     */
    private fun showCaption(fade: Boolean) {
        if (caption == null) return
        val name: String? = names.get(displayed)
        caption.animate().cancel()
        if (name == null) {
            caption.setAlpha(0f)
            return
        }
        caption.setContentDescription(name)
        if (!fade || caption.getAlpha() == 0f) {
            caption.setText(name)
            caption.setAlpha(1f)
            return
        }
        caption
            .animate()
            .alpha(0f)
            .setDuration(250)
            .withEndAction({
                run {
                    caption!!.setText(name)
                    caption!!.animate().alpha(1f).setDuration(350).start()
                }
            })
            .start()
    }

    /**
     * Puts a picture on screen and releases the previous one after a frame has drawn the new one.
     */
    private fun show(bitmap: Bitmap) {
        val old: Bitmap? = current
        current = bitmap
        // The wallpaper covers the whole root; avoid drawing the fallback colour under it.
        root.setBackground(null)
        image.setImageBitmap(bitmap)
        if (old != null && old !== bitmap) image.postDelayed(old::recycle, 500)
    }

    private fun decode(file: File): Bitmap? {
        try {
            val options: BitmapFactory.Options = BitmapFactory.Options()
            options.inJustDecodeBounds = true
            BitmapFactory.decodeFile(file.getPath(), options)
            val width: Int = options.outWidth
            val height: Int = options.outHeight
            if (width <= 0 || height <= 0) return null
            val sample: Int = WallpaperSize.sampleSize(width, height, this.width, this.height)
            if (!WallpaperSize.accepted(width / sample, height / sample)) return null
            options.inJustDecodeBounds = false
            options.inSampleSize = sample
            val scale: IntArray? =
                WallpaperSize.coverScale(width / sample, height / sample, this.width, this.height)
            if (scale != null) {
                options.inScaled = true
                options.inDensity = scale[0]
                options.inTargetDensity = scale[1]
            }
            options.inPreferredConfig = bitmapConfig
            // Into sRGB once, here. A photo with an Adobe RGB or Display P3 profile otherwise keeps
            // that colour space
            // and the GPU converts the full-screen picture on every frame: ~90% late frames on a
            // MiTV-MOOQ1 (Mali,
            // Android 10) against 0% for the same picture without the profile.
            options.inPreferredColorSpace =
                android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB)
            options.inMutable = dimColor != 0
            val decoded: Bitmap? = BitmapFactory.decodeFile(file.getPath(), options)
            if (decoded == null) return null
            if (dimColor != 0) Canvas(decoded).drawColor(dimColor)
            // One copy in GPU memory instead of a software bitmap plus its texture; the decode
            // stays off the UI
            // thread for rotations, and Home's return no longer uploads 4-8 MB to the GPU.
            val gpu: Bitmap? = decoded.copy(Bitmap.Config.HARDWARE, false)
            if (gpu == null) return decoded
            decoded.recycle()
            return gpu
        } catch (failure: Exception) {
            return null
        } catch (failure: OutOfMemoryError) {
            return null
        }
    }

    companion object {
        /**
         * Small light text under the top-right buttons, above everything else and never focusable.
         * It sits a gap below the buttons' row rather than flush against it; the offset is fixed,
         * so a taller top bar (font scale, an extra date line) eats into that gap — and it has to
         * stay clear of the clock block and of the tiles.
         */
        @JvmStatic
        private fun makeCaption(context: Context, root: FrameLayout): TextView {
            val dp: Float = context.getResources().getDisplayMetrics().density
            val text: TextView = TextView(context)
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            text.setTextColor(0xD9FFFFFF.toInt())
            text.setShadowLayer(6 * dp, 0f, dp, 0xCC000000.toInt())
            // Room for the shadow (6 dp of blur, 1 dp down) inside the view: Home's root, and the
            // layer a fade draws
            // through, cut everything at the view's edges, which left a hard-edged dark box around
            // the text. The
            // margins below take the padding back, so the text stays where it was.
            val pad: Int = Math.round(8 * dp)
            text.setPadding(pad, pad, pad, pad)
            text.setSingleLine(true)
            text.setEllipsize(TextUtils.TruncateAt.END)
            text.setMaxWidth(Math.round(520 * dp) + 2 * pad)
            text.setFocusable(false)
            text.setAlpha(0f)
            try {
                text.setTypeface(UiFont.get(context, R.string.font_regular))
            } catch (ignored: Exception) {
                // the system font is fine
            }
            val params: FrameLayout.LayoutParams =
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END,
                )
            params.topMargin = Math.round(137 * dp) - pad
            params.setMarginEnd(Math.round(62 * dp) - pad)
            // In a holder of its own, so scrolling can fade it (scrolledAway) without fighting the
            // picture-change fade.
            val holder: FrameLayout = FrameLayout(context)
            holder.addView(
                text,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
            root.addView(holder, params)
            return text
        }

        /**
         * Names plus sizes: enough to notice a different collection without hashing every image.
         */
        @JvmStatic
        private fun collectionKey(images: List<File>): String {
            val key: StringBuilder = StringBuilder()
            for (file: File in images) key.append(file.getName())
                .append(':')
                .append(file.length())
                .append(';')
            return key.toString()
        }
    }
}
