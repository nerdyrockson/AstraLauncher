package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import java.util.concurrent.atomic.AtomicBoolean;

/** Only Home schedules checks. Never downloads an APK or takes remote focus. */
final class HomeUpdates {
    static final String REVIEW = "review_release";
    private static final String ENABLED = "daily";
    private static final long HOUR = 3600000L;
    private static final long DAY = 24 * HOUR;
    private final MainActivity home;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::refresh;
    private final GradientDrawable dot = new GradientDrawable();
    private AtomicBoolean request;
    String available;

    HomeUpdates(MainActivity home) {
        this.home = home;
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(0xffff4848);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("release_checks", Context.MODE_PRIVATE);
    }

    static void bind(Context context, TextView row) {
        SharedPreferences p = prefs(context);
        boolean enabled = p.getBoolean(ENABLED, false);
        row.setText(row.getContext().getString(R.string.daily_status, row.getContext().getString(enabled ? R.string.on : R.string.off)));
        row.setOnClickListener(v -> {
            p.edit().clear().putBoolean(ENABLED, !enabled).apply();
            bind(context, row);
            Toast.makeText(context, enabled ? "Update checks off" :
                    "Home will check GitHub daily and notify you of new releases.", Toast.LENGTH_SHORT).show();
        });
    }

    void pause() {
        ui.removeCallbacks(tick);
        if (request != null) request.set(true);
        request = null;
    }

    void resume() {
        pause();
        available = null;
        View gear = home.findViewById(R.id.btnSettings);
        if (gear == null) return;
        gear.getOverlay().remove(dot);
        if (prefs(home).getBoolean(ENABLED, false)) ui.postDelayed(tick, 1600);
    }

    private void refresh() {
        SharedPreferences p = prefs(home);
        if (!p.getBoolean(ENABLED, false)) return;
        PackageInfo installed;
        try {
            installed = home.getPackageManager().getPackageInfo(home.getPackageName(), PackageManager.GET_SIGNATURES);
            if (!LauncherUpdater.official(installed)) return;
        } catch (Exception unavailable) {
            return;
        }
        long wait = p.getLong("next", 0) - System.currentTimeMillis();
        if (wait > 0 && wait <= DAY) {
            show(p, installed.versionName);
            ui.postDelayed(tick, wait);
            return;
        }
        AtomicBoolean token = new AtomicBoolean();
        request = token;
        new Thread(() -> {
            try {
                LauncherUpdater.Release release = LauncherUpdater.latest(token);
                boolean newer = ReleaseVersion.newer(release.version, installed.versionName);
                if (newer && !release.ready()) throw new IllegalStateException();
                finish(token, p, newer ? release.version : "", DAY);
            } catch (Exception offline) {
                finish(token, p, null, HOUR);
            }
        }, "AstraReleaseCheck").start();
    }

    private void finish(AtomicBoolean token, SharedPreferences p, String version, long delay) {
        ui.post(() -> {
            if (token.get() || !p.getBoolean(ENABLED, false)) return;
            SharedPreferences.Editor change = p.edit().putLong("next", System.currentTimeMillis() + delay);
            if (version != null) change.putString("candidate", version);
            change.apply();
            refresh();
        });
    }

    private void show(SharedPreferences p, String installed) {
        View gear = home.findViewById(R.id.btnSettings);
        gear.getOverlay().remove(dot);
        available = null;
        String version = p.getString("candidate", "");
        if (version.isEmpty() || !ReleaseVersion.newer(version, installed)) return;
        available = version;
        float density = home.getResources().getDisplayMetrics().density;
        int r = Math.round(6 * density);
        int x = gear.getWidth() - 2 * r;
        dot.setStroke(Math.max(1, Math.round(density)), 0xffffffff);
        dot.setBounds(x - r, r, x + r, 3 * r);
        gear.getOverlay().add(dot);
        if (!version.equals(p.getString("announced", ""))) {
            Toast.makeText(home, "Astra v" + version + " is available. Open Control Center to update.",
                    Toast.LENGTH_LONG).show();
            p.edit().putString("announced", version).apply();
        }
    }
}
