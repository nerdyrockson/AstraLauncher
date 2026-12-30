package com.gathin.tvhome;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.widget.TextView;
import androidx.core.content.FileProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicBoolean;

/** Foreground checks against Astra's stable GitHub releases. */
final class LauncherUpdater {
    private static final String REPO = "nerdyrockson/AstraLauncher";
    private static final String CERT = "4b17ba544a6ff32f46ac8bda096982d965ec1407d53a8d28b9d0547e46b7af4d";
    private final LauncherSettingsActivity host;
    private final PackageManager pm;
    private final PackageInfo current;

    LauncherUpdater(LauncherSettingsActivity host) {
        this.host = host;
        pm = host.getPackageManager();
        try {
            current = pm.getPackageInfo(host.getPackageName(), PackageManager.GET_SIGNATURES);
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    void bind(TextView row) {
        row.setText(row.getContext().getString(R.string.update_version, current.versionName));
        row.setOnClickListener(v -> check());
    }

    private AlertDialog.Builder dialog(String title, String text) {
        return new AlertDialog.Builder(host, R.style.GlassDialog).setTitle(title).setMessage(text);
    }

    private void notice(String title, String message) {
        host.showGlass(dialog(title, message).setPositiveButton("OK", null).create());
    }

    private interface Job { Runnable run(AtomicBoolean canceled) throws Exception; }

    private void run(String message, Job job) {
        AtomicBoolean canceled = new AtomicBoolean();
        AlertDialog progress = dialog("Launcher update", message)
                .setNegativeButton("Cancel", null).create();
        progress.setOnDismissListener(d -> canceled.set(true));
        host.showGlass(progress);
        new Thread(() -> {
            Runnable result;
            try {
                result = job.run(canceled);
            } catch (SecurityException bad) {
                result = () -> notice("Update blocked", "The release could not be verified. No changes were made.");
            } catch (Exception failure) {
                result = () -> notice("Update unavailable", "Check your network and free storage, then try again later.");
            }
            Runnable finish = result;
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed() || !progress.isShowing()) return;
                progress.dismiss();
                finish.run();
            });
        }, "AstraUpdate").start();
    }

    static final class Release {
        final String version, url, digest;
        final long size;

        Release(String version, String name, JSONObject asset) {
            this.version = version;
            url = "https://github.com/" + REPO + "/releases/download/v" + version + "/" + name;
            digest = asset == null ? "" : asset.optString("digest");
            size = asset == null ? 0 : asset.optLong("size");
        }

        boolean ready() {
            return digest.matches("sha256:[a-f0-9]{64}") && size > 0 && size <= 100 * 1024 * 1024;
        }
    }

    static Release latest(AtomicBoolean canceled) throws Exception {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        fetch("https://api.github.com/repos/" + REPO + "/releases/latest",
                data, 1024 * 1024, canceled);
        JSONObject release = new JSONObject(data.toString("UTF-8"));
        String tag = release.getString("tag_name");
        if (!tag.startsWith("v") || release.getBoolean("draft") || release.getBoolean("prerelease"))
            throw new SecurityException();
        String version = tag.substring(1);
        String name = "AstraLauncher-" + version + ".apk";
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            if (name.equals(asset.getString("name"))) return new Release(version, name, asset);
        }
        return new Release(version, name, null);
    }

    void check() {
        run("Checking GitHub for a stable release...", canceled -> {
            Release r = latest(canceled);
            boolean newer = ReleaseVersion.newer(r.version, current.versionName);
            String summary = "Installed  v" + current.versionName + "\nGitHub  v" + r.version;
            if (!official(current))
                return () -> notice("Different signing key", summary +
                        "\nThis build cannot install GitHub updates in place. Your settings are unchanged.");
            if (!newer) return () -> notice("You're up to date", summary);
            if (!r.ready()) return () -> notice("APK unavailable", "No verified release asset is available yet.");
            return () -> host.showGlass(dialog("Update available", summary +
                    "\nDownload from GitHub? Android will ask before installing.")
                    .setNegativeButton("Later", null)
                    .setPositiveButton("Download", (d,w) -> download(r.url, r.version, r.digest, r.size)).create());
        });
    }

    private void download(String url, String version, String expected, long size) {
        run("Downloading and verifying v" + version + "…", canceled -> {
            File dir = new File(host.getCacheDir(), "astra-updates");
            if (!dir.mkdirs() && !dir.isDirectory()) throw new IOException();
            File file = File.createTempFile("update-", ".apk", dir);
            boolean verified = false;
            try {
                String digest;
                try (OutputStream out = new FileOutputStream(file)) {
                    digest = fetch(url, out, size, canceled);
                }
                if (file.length() != size || !expected.equals("sha256:" + digest))
                    throw new SecurityException();
                PackageInfo apk = pm.getPackageArchiveInfo(file.getPath(), PackageManager.GET_SIGNATURES);
                if (!official(apk) || !version.equals(apk.versionName) || apk.versionCode <= current.versionCode)
                    throw new SecurityException();
                verified = true;
                return () -> install(file);
            } finally {
                if (!verified || canceled.get()) file.delete();
            }
        });
    }

    private void install(File file) {
        try {
            if (!pm.canRequestPackageInstalls()) {
                host.showGlass(dialog("Allow updates", "Allow Astra Launcher to install unknown apps, then return to continue.")
                    .setNegativeButton("Cancel", null).setPositiveButton("Settings", (d,w) -> {
                        try {
                            host.pendingUpdate = () -> {
                                if (pm.canRequestPackageInstalls()) install(file);
                                else notice("Permission required", "Installation was not allowed.");
                            };
                            host.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + host.getPackageName())));
                        } catch (RuntimeException unavailable) {
                            host.pendingUpdate = null;
                            unsupported();
                        }
                    }).create());
                return;
            }
            Uri uri = FileProvider.getUriForFile(host, host.getPackageName() + ".updates", file);
            host.startActivity(new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (RuntimeException unavailable) {
            unsupported();
        }
    }

    private void unsupported() {
        notice("Installer unavailable", "Use the ADB instructions on the Astra GitHub release page.");
    }

    static boolean official(PackageInfo info) throws Exception {
        return info != null && "com.gathin.tvhome".equals(info.packageName)
                && info.signatures != null && info.signatures.length == 1
                && CERT.equals(hex(MessageDigest.getInstance("SHA-256").digest(info.signatures[0].toByteArray())));
    }

    private static String fetch(String url, OutputStream out, long limit, AtomicBoolean canceled) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(12000);
        conn.setReadTimeout(20000);
        conn.setUseCaches(false);
        conn.setRequestProperty("User-Agent", "AstraLauncher");
        try {
            if (conn.getResponseCode() != 200 || !"https".equals(conn.getURL().getProtocol()))
                throw new IOException();
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = conn.getInputStream()) {
                byte[] buf = new byte[32768];
                for (int n; (n = in.read(buf)) != -1;) {
                    if (canceled.get() || (limit -= n) < 0) throw new IOException();
                    digest.update(buf, 0, n);
                    out.write(buf, 0, n);
                }
            }
            return hex(digest.digest());
        } finally {
            conn.disconnect();
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder();
        for (byte b : bytes) text.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        return text.toString();
    }
}
