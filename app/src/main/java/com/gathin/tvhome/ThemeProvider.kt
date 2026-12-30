package com.gathin.tvhome

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Lets tools/theme.sh write the theme files into {@link Config#dir} on firmware where the adb shell
 * is locked out of Android/data (TCL G07, Android 11). Only the files {@link ThemeFiles} allows,
 * and only for callers holding WRITE_SECURE_SETTINGS, which the adb shell has and ordinary apps
 * cannot get.
 *
 * content write --uri content://com.gathin.tvhome.theme/config.json < /data/local/tmp/config.json
 * content write --uri content://com.gathin.tvhome.theme/wallpapers/dusk.jpg <
 * /data/local/tmp/dusk.jpg content delete --uri content://com.gathin.tvhome.theme/config.json
 * content delete --uri content://com.gathin.tvhome.theme/wallpapers (every image in the collection)
 */
public open class ThemeProvider : ContentProvider() {

    @Throws(FileNotFoundException::class)
    private fun file(uri: Uri): File {
        val path: String? = ThemeFiles.path(uri.getPathSegments())
        val dir: File = Config.dir(requireNotNull(context))
        if (dir == null || path == null) throw FileNotFoundException(uri.toString())
        val f: File = File(dir, path)
        val parent: File? = f.getParentFile()
        if (parent != null && !parent.isDirectory() && !parent.mkdirs())
            throw FileNotFoundException(uri.toString())
        return f
    }

    @Throws(FileNotFoundException::class)
    public open override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val f: File = file(uri)
        if (mode.contains("w")) {
            return ParcelFileDescriptor.open(
                f,
                ParcelFileDescriptor.MODE_WRITE_ONLY or
                    ParcelFileDescriptor.MODE_CREATE or
                    ParcelFileDescriptor.MODE_TRUNCATE,
            )
        }
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    public open override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<String>?,
    ): Int {
        val dir: File = Config.dir(requireNotNull(context))
        if (dir != null && ThemeFiles.isCollection(uri.getPathSegments())) {
            val images: Array<File>? =
                File(dir, ThemeFiles.WALLPAPERS)
                    .listFiles({ d, name -> ThemeFiles.collectionImage(name) })
            var n: Int = 0
            if (images != null) for (f: File in images) if (f.delete()) n++
            return n
        }
        try {
            return if (file(uri).delete()) 1 else 0
        } catch (e: FileNotFoundException) {
            return 0
        }
    }

    public open override fun onCreate(): Boolean {
        return true
    }

    public open override fun getType(uri: Uri): String? {
        return null
    }

    public open override fun query(
        uri: Uri,
        p: Array<String>?,
        s: String?,
        a: Array<String>?,
        o: String?,
    ): Cursor? {
        return null
    }

    public open override fun insert(uri: Uri, values: ContentValues?): Uri? {
        return null
    }

    public open override fun update(
        uri: Uri,
        v: ContentValues?,
        s: String?,
        a: Array<String>?,
    ): Int {
        return 0
    }
}
