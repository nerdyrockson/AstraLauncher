package com.gathin.tvhome

import android.net.Uri
import java.io.StringReader
import java.util.*
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser

final internal class TimedLyrics {

    @JvmField internal val source: String

    @JvmField internal val lines: TreeMap<Long, String> = TreeMap()

    internal constructor(source: String) {
        this.source = source
    }

    companion object {
        @JvmField
        internal val cache: android.util.LruCache<String, TimedLyrics> = android.util.LruCache(6)

        @JvmStatic
        internal fun millis(time: String?): Long {
            var time = time
            if (time == null) return -1
            try {
                if (time.endsWith("ms"))
                    return java.lang.Long.parseLong(time.substring(0, time.length - 2))
                if (time.endsWith("s")) time = time.substring(0, time.length - 1)
                var result: Double = 0.toDouble()
                for (part: String in time.split(":")) result =
                    result * 60 + java.lang.Double.parseDouble(part)
                return Math.round(result * 1000)
            } catch (e: NumberFormatException) {
                return -1
            }
        }

        @Throws(Exception::class)
        @JvmStatic
        internal fun better(
            title: String,
            artist: String,
            album: String,
            duration: Long,
        ): TimedLyrics {
            val request: Uri.Builder =
                Uri.parse("https://api.betterlyrics.org/getLyrics")
                    .buildUpon()
                    .appendQueryParameter("s", title)
                    .appendQueryParameter("a", artist)
            if (!album.isEmpty()) request.appendQueryParameter("al", album)
            if (duration > 0)
                request.appendQueryParameter(
                    "d",
                    java.lang.Long.toString(Math.round(duration / 1000.0)),
                )
            val data: JSONObject =
                JSONObject(
                    String(TrackData.fetch(request.build().toString(), 1500000), Charsets.UTF_8)
                )
            val xml: String = data.optString("ttml", "")
            val out: TimedLyrics = TimedLyrics("Better Lyrics")
            if (xml.isEmpty() || xml.contains("<!DOCTYPE")) return out
            val parser: XmlPullParser = android.util.Xml.newPullParser()
            parser.setInput(StringReader(xml))
            var text: StringBuilder? = null
            var start: Long = (-1).toLong()
            run {
                var e: Int = parser.next()
                while (e != XmlPullParser.END_DOCUMENT) {
                    if (e == XmlPullParser.START_TAG) {
                        if ("p".equals(parser.getName())) {
                            text = StringBuilder()
                            start = millis(parser.getAttributeValue(null, "begin"))
                        } else if (text != null && start < 0)
                            start = millis(parser.getAttributeValue(null, "begin"))
                    } else if (e == XmlPullParser.TEXT && text != null)
                        text.append(parser.getText())
                    else if (
                        e == XmlPullParser.END_TAG && "p".equals(parser.getName()) && text != null
                    ) {
                        val line: String = text.toString().trim().replace(Regex("\\s+"), " ")
                        if (start >= 0 && !line.isEmpty()) out.lines.put(start, line)
                        text = null
                    }
                    e = parser.next()
                }
            }
            return out
        }
    }
}
