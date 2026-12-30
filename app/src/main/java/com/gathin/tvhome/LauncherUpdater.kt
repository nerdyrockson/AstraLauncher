package com.gathin.tvhome

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.TextView
import androidx.core.content.FileProvider
import java.io.*
import java.net.*
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONArray
import org.json.JSONObject

/** Foreground checks against Astra's stable GitHub releases. */
final internal class LauncherUpdater {

    private val host: LauncherSettingsActivity

    private val pm: PackageManager

    private val current: PackageInfo

    internal constructor(host: LauncherSettingsActivity) {
        this.host = host
        pm = host.getPackageManager()
        try {
            current = pm.getPackageInfo(host.getPackageName(), PackageManager.GET_SIGNATURES)
        } catch (e: PackageManager.NameNotFoundException) {
            throw IllegalStateException(e)
        }
    }

    internal fun bind(row: TextView) {
        row.setText("Check for updates · v" + current.versionName)
        row.setOnClickListener({ v -> check() })
    }

    private fun dialog(title: String, text: String): AlertDialog.Builder {
        return AlertDialog.Builder(host, R.style.GlassDialog).setTitle(title).setMessage(text)
    }

    private fun notice(title: String, message: String) {
        host.showGlass(dialog(title, message).setPositiveButton("OK", null).create())
    }

    private fun interface Job {
        @Throws(Exception::class) fun run(canceled: AtomicBoolean): Runnable
    }

    private fun run(message: String, job: Job) {
        val canceled: AtomicBoolean = AtomicBoolean()
        val progress: AlertDialog =
            dialog("Launcher update", message).setNegativeButton("Cancel", null).create()
        progress.setOnDismissListener({ d -> canceled.set(true) })
        host.showGlass(progress)
        Thread(
                {
                    run {
                        var result: Runnable
                        try {
                            result = job.run(canceled)
                        } catch (bad: SecurityException) {
                            result = Runnable {
                                notice(
                                    "Update blocked",
                                    "The release could not be verified. No changes were made.",
                                )
                            }
                        } catch (failure: Exception) {
                            result = Runnable {
                                notice(
                                    "Update unavailable",
                                    "Check your network and free storage, then try again later.",
                                )
                            }
                        }
                        val finish: Runnable = result
                        host.runOnUiThread({
                            run {
                                if (
                                    host.isFinishing() ||
                                        host.isDestroyed() ||
                                        !progress.isShowing()
                                )
                                    return@run
                                progress.dismiss()
                                finish.run()
                            }
                        })
                    }
                },
                "AstraUpdate",
            )
            .start()
    }

    final internal class Release {
        @JvmField internal val version: String
        @JvmField internal val url: String
        @JvmField internal val digest: String

        @JvmField internal val size: Long

        internal constructor(version: String, name: String, asset: JSONObject?) {
            this.version = version
            url = "https://github.com/" + REPO + "/releases/download/v" + version + "/" + name
            digest = if (asset == null) "" else asset.optString("digest")
            size = if (asset == null) 0 else asset.optLong("size")
        }

        internal fun ready(): Boolean {
            return digest.matches(Regex("sha256:[a-f0-9]{64}")) &&
                size > 0 &&
                size <= 100 * 1024 * 1024
        }
    }

    internal fun check() {
        run(
            "Checking GitHub for a stable release...",
            { canceled ->
                run {
                    val r: Release = latest(canceled)
                    val newer: Boolean = ReleaseVersion.newer(r.version, current.versionName)
                    val summary: String =
                        "Installed  v" + current.versionName + "\nGitHub  v" + r.version
                    if (!official(current))
                        return@run Runnable {
                            notice(
                                "Different signing key",
                                summary +
                                    "\nThis build cannot install GitHub updates in place. Your settings are unchanged.",
                            )
                        }
                    if (!newer) return@run Runnable { notice("You're up to date", summary) }
                    if (!r.ready())
                        return@run Runnable {
                            notice("APK unavailable", "No verified release asset is available yet.")
                        }
                    return@run Runnable {
                        host.showGlass(
                            dialog(
                                    "Update available",
                                    summary +
                                        "\nDownload from GitHub? Android will ask before installing.",
                                )
                                .setNegativeButton("Later", null)
                                .setPositiveButton(
                                    "Download",
                                    { d, w -> download(r.url, r.version, r.digest, r.size) },
                                )
                                .create()
                        )
                    }
                }
            },
        )
    }

    private fun download(url: String, version: String, expected: String, size: Long) {
        run(
            "Downloading and verifying v" + version + "…",
            { canceled ->
                run {
                    val dir: File = File(host.getCacheDir(), "astra-updates")
                    if (!dir.mkdirs() && !dir.isDirectory()) throw IOException()
                    val file: File = File.createTempFile("update-", ".apk", dir)
                    var verified: Boolean = false
                    try {
                        var digest: String
                        FileOutputStream(file).use { out: OutputStream ->
                            digest = fetch(url, out, size, canceled)
                        }
                        if (file.length() != size || !expected.equals("sha256:" + digest))
                            throw SecurityException()
                        val apk: PackageInfo? =
                            pm.getPackageArchiveInfo(file.getPath(), PackageManager.GET_SIGNATURES)
                        if (
                            !official(apk) ||
                                !version.equals(apk!!.versionName) ||
                                apk.versionCode <= current.versionCode
                        )
                            throw SecurityException()
                        verified = true
                        return@run Runnable { install(file) }
                    } finally {
                        if (!verified || canceled.get()) file.delete()
                    }
                }
            },
        )
    }

    private fun install(file: File) {
        try {
            if (!pm.canRequestPackageInstalls()) {
                host.showGlass(
                    dialog(
                            "Allow updates",
                            "Allow Astra Launcher to install unknown apps, then return to continue.",
                        )
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton(
                            "Settings",
                            { d, w ->
                                run {
                                    try {
                                        host.pendingUpdate = Runnable {
                                            run {
                                                if (pm.canRequestPackageInstalls()) install(file)
                                                else
                                                    notice(
                                                        "Permission required",
                                                        "Installation was not allowed.",
                                                    )
                                            }
                                        }
                                        host.startActivity(
                                            Intent(
                                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                Uri.parse("package:" + host.getPackageName()),
                                            )
                                        )
                                    } catch (unavailable: RuntimeException) {
                                        host.pendingUpdate = null
                                        unsupported()
                                    }
                                }
                            },
                        )
                        .create()
                )
                return
            }
            val uri: Uri =
                FileProvider.getUriForFile(host, host.getPackageName() + ".updates", file)
            host.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (unavailable: RuntimeException) {
            unsupported()
        }
    }

    private fun unsupported() {
        notice(
            "Installer unavailable",
            "Use the ADB instructions on the Astra GitHub release page.",
        )
    }

    companion object {
        private val REPO: String = "nerdyrockson/AstraLauncher"

        private val CERT: String =
            "4b17ba544a6ff32f46ac8bda096982d965ec1407d53a8d28b9d0547e46b7af4d"

        @Throws(Exception::class)
        @JvmStatic
        internal fun latest(canceled: AtomicBoolean): Release {
            val data: ByteArrayOutputStream = ByteArrayOutputStream()
            fetch(
                "https://api.github.com/repos/" + REPO + "/releases/latest",
                data,
                1024 * 1024,
                canceled,
            )
            val release: JSONObject = JSONObject(data.toString("UTF-8"))
            val tag: String = release.getString("tag_name")
            if (
                !tag.startsWith("v") ||
                    release.getBoolean("draft") ||
                    release.getBoolean("prerelease")
            )
                throw SecurityException()
            val version: String = tag.substring(1)
            val name: String = "AstraLauncher-" + version + ".apk"
            val assets: JSONArray = release.getJSONArray("assets")
            run {
                var i: Int = 0
                while (i < assets.length()) {
                    val asset: JSONObject = assets.getJSONObject(i)
                    if (name.equals(asset.getString("name"))) return Release(version, name, asset)
                    i++
                }
            }
            return Release(version, name, null)
        }

        @Throws(Exception::class)
        @JvmStatic
        internal fun official(info: PackageInfo?): Boolean {
            return info != null &&
                "com.gathin.tvhome".equals(info.packageName) &&
                info.signatures != null &&
                info.signatures.size == 1 &&
                CERT.equals(
                    hex(
                        MessageDigest.getInstance("SHA-256")
                            .digest(info.signatures[0].toByteArray())
                    )
                )
        }

        @Throws(Exception::class)
        @JvmStatic
        private fun fetch(
            url: String,
            out: OutputStream,
            limit: Long,
            canceled: AtomicBoolean,
        ): String {
            var limit = limit
            val conn: HttpURLConnection = URL(url).openConnection() as HttpURLConnection
            conn.setConnectTimeout(12000)
            conn.setReadTimeout(20000)
            conn.setUseCaches(false)
            conn.setRequestProperty("User-Agent", "AstraLauncher")
            try {
                if (conn.getResponseCode() != 200 || !"https".equals(conn.getURL().getProtocol()))
                    throw IOException()
                val digest: MessageDigest = MessageDigest.getInstance("SHA-256")
                conn.getInputStream().use { `in`: InputStream ->
                    val buf: ByteArray = ByteArray(32768)
                    run {
                        var n: Int
                        while ((`in`.read(buf).also { n = it }) != -1) {
                            if (canceled.get() || ((limit - n).also { limit = it }) < 0)
                                throw IOException()
                            digest.update(buf, 0, n)
                            out.write(buf, 0, n)
                        }
                    }
                }
                return hex(digest.digest())
            } finally {
                conn.disconnect()
            }
        }

        @JvmStatic
        private fun hex(bytes: ByteArray): String {
            val text: StringBuilder = StringBuilder()
            for (b: Byte in bytes) text.append(
                String.format(java.util.Locale.ROOT, "%02x", b.toInt() and 255)
            )
            return text.toString()
        }
    }
}
