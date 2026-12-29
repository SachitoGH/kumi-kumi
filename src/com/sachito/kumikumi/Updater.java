package com.sachito.kumikumi;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Looks on GitHub for a newer version, fetches it when asked, and hands it to Android, which asks the player and refuses
 * a file signed with another key. Without internet nothing happens, and nothing is said.
 */
final class Updater {
    static final int NONE = 0, READY = 1, FETCHING = 2, FAILED = 3;
    private static final String PAGE = "https://github.com/SachitoGH/kumi-kumi/releases/latest", APK = PAGE + "/download/KumiKumi.apk";
    private static final Pattern TAG = Pattern.compile("/tag/v([0-9]+(?:\\.[0-9]+)*)$");
    private static final long EVERY = 60 * 60 * 1000;

    private final Context c;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private long lookedAt = -EVERY;
    private int state;
    private String found = "";

    Updater(Context c, Runnable changed) {
        this.c = c;
        this.changed = changed;
    }

    int state() {
        return state;
    }

    /** The version that can be fetched. */
    String found() {
        return found;
    }

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** At most once an hour, unless it failed. */
    void look() {
        long now = SystemClock.elapsedRealtime();
        if (state != NONE || now - lookedAt < EVERY) return;
        lookedAt = now;
        String mine = version(c);
        new Thread(() -> {
            HttpURLConnection h = null;
            try {
                h = open(PAGE);
                h.setInstanceFollowRedirects(false); // the address it points to ends with the version
                h.setRequestMethod("HEAD");
                h.getResponseCode(); // fails without internet, where the next line would only say nothing
                String to = h.getHeaderField("Location");
                if (to == null) throw new IOException("no answer");
                Matcher m = TAG.matcher(to);
                if (m.find() && newer(m.group(1), mine)) set(READY, m.group(1));
            } catch (IOException e) {
                main.post(() -> lookedAt = -EVERY); // no internet: next time
            } finally {
                if (h != null) h.disconnect();
            }
        }, "look for an update").start();
    }

    void fetch() {
        if (state != READY && state != FAILED) return;
        state = FETCHING;
        changed.run();
        String version = found;
        new Thread(() -> {
            HttpURLConnection h = null;
            try {
                h = open(APK);
                File part = new File(c.getCacheDir(), "update.part"), whole = ApkProvider.file(c);
                try (InputStream in = h.getInputStream()) {
                    Files.copy(in, part.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                PackageInfo p = c.getPackageManager().getPackageArchiveInfo(part.getPath(), 0);
                if (p == null || !c.getPackageName().equals(p.packageName)) throw new IOException("not the app");
                Files.move(part.toPath(), whole.toPath(), StandardCopyOption.REPLACE_EXISTING);
                main.post(this::install);
                set(READY, version); // the player may say no, and ask again
            } catch (IOException e) {
                set(FAILED, version);
            } finally {
                if (h != null) h.disconnect();
            }
        }, "fetch the update").start();
    }

    /** In a task of its own, so that Android can offer to open the new version once this one is gone. */
    @SuppressWarnings("deprecation")
    private void install() {
        c.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://" + ApkProvider.NAME + "/KumiKumi.apk"), ApkProvider.TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void set(int state, String version) {
        main.post(() -> {
            this.state = state;
            found = version;
            changed.run();
        });
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(10_000);
        h.setReadTimeout(20_000);
        h.setRequestProperty("User-Agent", "KumiKumi");
        return h;
    }

    /** 4.10 comes after 4.9. */
    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = (i < x.length ? Integer.parseInt(x[i]) : 0) - (i < y.length ? Integer.parseInt(y[i]) : 0);
            if (d != 0) return d > 0;
        }
        return false;
    }
}
