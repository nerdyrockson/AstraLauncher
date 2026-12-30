package com.gathin.tvhome

import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.*
import java.net.*
import java.util.*
import org.json.*

final internal class TrackData {

    companion object {
        @JvmField internal val art: android.util.LruCache<String, Bitmap> = android.util.LruCache(6)

        @Throws(IOException::class)
        @JvmStatic
        internal fun read(input: InputStream, limit: Int): ByteArray {
            input.use { `in`: InputStream ->
                ByteArrayOutputStream().use { out: ByteArrayOutputStream ->
                    val buf: ByteArray = ByteArray(8192)
                    run {
                        var n: Int
                        while ((`in`.read(buf).also { n = it }) != -1) {
                            if (out.size() + n > limit) throw IOException()
                            out.write(buf, 0, n)
                        }
                    }
                    return out.toByteArray()
                }
            }
        }

        @Throws(IOException::class)
        @JvmStatic
        internal fun fetch(url: String, limit: Int): ByteArray {
            val conn: HttpURLConnection = URL(url).openConnection() as HttpURLConnection
            try {
                conn.setConnectTimeout(5000)
                conn.setReadTimeout(7000)
                conn.setRequestProperty("User-Agent", "CleanYourTV-NowPlaying/1.0")
                return read(conn.getInputStream(), limit)
            } finally {
                conn.disconnect()
            }
        }

        @JvmStatic
        internal fun norm(text: String): String {
            return text.toLowerCase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]"), "")
        }

        @Throws(Exception::class)
        @JvmStatic
        internal fun match(
            title: String,
            artist: String,
            duration: Long,
            lyrics: Boolean,
        ): JSONObject? {
            val url: String =
                if (lyrics)
                    "https://lrclib.net/api/search?track_name=" +
                        Uri.encode(title) +
                        "&artist_name=" +
                        Uri.encode(artist)
                else
                    "https://itunes.apple.com/search?entity=song&limit=12&term=" +
                        Uri.encode(artist + " " + title)
            val json: String = String(fetch(url, 2000000), Charsets.UTF_8)
            val rows: JSONArray =
                if (lyrics) JSONArray(json) else JSONObject(json).getJSONArray("results")
            var best: JSONObject? = null
            var score: Double = Double.MAX_VALUE
            run {
                for (i in (0) until (rows.length())) {
                    val row: JSONObject = rows.getJSONObject(i)
                    if (!norm(title).equals(norm(row.optString("trackName")))) continue
                    val a: String = norm(artist)
                    val b: String = norm(row.optString("artistName"))
                    if (
                        b.isEmpty() ||
                            a.isEmpty() ||
                            !(a.equals(b) || a.startsWith(b) || b.startsWith(a))
                    )
                        continue
                    if (
                        lyrics &&
                            (row.isNull("syncedLyrics") ||
                                row.optString("syncedLyrics").trim().isEmpty())
                    )
                        continue
                    val seconds: Double =
                        if (lyrics) row.optDouble("duration", 0.0)
                        else row.optDouble("trackTimeMillis", 0.0) / 1000
                    val delta: Double =
                        if (duration > 0 && seconds > 0) Math.abs(duration / 1000.0 - seconds)
                        else 0.0
                    if (lyrics && delta > 12) continue
                    val rank: Double = delta + (if (a.equals(b)) 0 else 5)
                    if (rank < score) {
                        score = rank
                        best = row
                    }
                }
            }
            return best
        }

        @JvmStatic
        internal fun decode(bytes: ByteArray): Bitmap? {
            val opts: BitmapFactory.Options = BitmapFactory.Options()
            opts.inSampleSize = 1
            opts.inJustDecodeBounds = true
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            while (Math.max(opts.outWidth, opts.outHeight) / opts.inSampleSize > 512) opts
                .inSampleSize *= 2
            opts.inJustDecodeBounds = false
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }

        @JvmStatic
        internal fun artwork(
            ctx: Context,
            uri: Uri?,
            title: String,
            artist: String,
            duration: Long,
        ): Bitmap? {
            if (uri != null)
                try {
                    var bytes: ByteArray? = null
                    if (
                        "content".equals(uri.getScheme()) ||
                            "android.resource".equals(uri.getScheme())
                    )
                        bytes =
                            read(
                                requireNotNull(ctx.getContentResolver().openInputStream(uri)),
                                5000000,
                            )
                    else if ("https".equals(uri.getScheme())) bytes = fetch(uri.toString(), 5000000)
                    if (bytes != null) {
                        val bitmap: Bitmap? = decode(bytes)
                        if (bitmap != null) return bitmap
                    }
                } catch (ignored: Exception) {}
            if (!artist.isEmpty())
                try {
                    val song: JSONObject? = match(title, artist, duration, false)
                    if (song != null) {
                        val link: String =
                            song.getString("artworkUrl100").replace("100x100bb", "300x300bb")
                        if (link.startsWith("https://")) return decode(fetch(link, 2000000))
                    }
                } catch (ignored: Exception) {}
            return null
        }
    }
}
