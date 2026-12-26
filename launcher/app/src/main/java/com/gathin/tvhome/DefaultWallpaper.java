package com.gathin.tvhome;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Extracts the bundled default wallpaper (assets/default_wallpaper.jpg) into app external storage
 * when no wallpaper.jpg exists yet. Never overwrites a user's customized wallpaper on existing TVs,
 * and allows switching or restoring the default anytime via Customize -> Wallpaper.
 */
final class DefaultWallpaper {
    static final String ASSET_NAME = "default_wallpaper.jpg";

    private DefaultWallpaper() {}

    static void ensureInstalled(Context ctx) {
        if (ctx == null) return;
        File dir = ctx.getExternalFilesDir(null);
        if (dir == null) return;
        File target = new File(dir, Config.WALLPAPER_NAME);
        if (target.isFile() && target.length() > 0) return;
        if (!dir.exists() && !dir.mkdirs()) return;
        try (InputStream in = ctx.getAssets().open(ASSET_NAME);
             OutputStream out = new FileOutputStream(target)) {
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        } catch (Exception ignored) {
        }
    }
}
