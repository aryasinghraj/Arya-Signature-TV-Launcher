package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;

import java.io.File;

/**
 * Lightweight, artifact-free iOS/tvOS-style Wallpaper Depth Effect.
 *
 * Inspects a tiny off-thread thumbnail of the active user wallpaper to check whether a clean
 * sky/backdrop sits behind a rising foreground subject (such as a mountain peak or silhouette)
 * in the upper clock region. When suitable, renders a soft-feathered foreground cutout right
 * over the lower edge of the clock while keeping the time readable. When unsuitable (busy or
 * low-contrast portraits), gracefully hides the overlay with zero visual artifacts.
 */
final class DepthEffect {
    private static final int SAMPLE_W = 320;
    private static final int SAMPLE_H = 180;
    private static final double MAX_SKY_SPREAD = 48.0;
    private static final double MIN_FOREGROUND_RATIO = 0.06;
    private static final double MAX_FOREGROUND_RATIO = 0.42;
    private static final double LOW_THRESHOLD = 42.0;
    private static final double HIGH_THRESHOLD = 82.0;

    private final Handler main = new Handler(Looper.getMainLooper());
    private int generation;

    void apply(File wallpaper, ImageView target, boolean enabled) {
        int gen = ++generation;
        if (target == null) return;
        if (!enabled || wallpaper == null || !wallpaper.isFile()) {
            target.setImageDrawable(null);
            target.setVisibility(View.GONE);
            return;
        }
        new Thread(() -> {
            Bitmap mask = extractForegroundBand(wallpaper);
            main.post(() -> {
                if (gen != generation) {
                    if (mask != null) mask.recycle();
                    return;
                }
                if (mask == null) {
                    target.setImageDrawable(null);
                    target.setVisibility(View.GONE);
                } else {
                    target.setImageBitmap(mask);
                    target.setVisibility(View.VISIBLE);
                }
            });
        }, "arya-depth-effect").start();
    }

    void cancel() {
        generation++;
    }

    private static Bitmap extractForegroundBand(File file) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = Math.max(1, Math.min(bounds.outWidth / SAMPLE_W, bounds.outHeight / SAMPLE_H));
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap small = BitmapFactory.decodeFile(file.getPath(), opts);
            if (small == null) return null;

            Bitmap scaled = (small.getWidth() == SAMPLE_W && small.getHeight() == SAMPLE_H)
                    ? small : Bitmap.createScaledBitmap(small, SAMPLE_W, SAMPLE_H, true);
            if (scaled != small) small.recycle();

            // Estimate backdrop color & uniformity from the upper 10% across the left half (clock zone).
            int skyRows = Math.max(1, SAMPLE_H / 10);
            int skyCols = SAMPLE_W / 2;
            double sumR = 0, sumG = 0, sumB = 0;
            int count = skyRows * skyCols;
            int[] px = new int[SAMPLE_W * SAMPLE_H];
            scaled.getPixels(px, 0, SAMPLE_W, 0, 0, SAMPLE_W, SAMPLE_H);
            for (int y = 0; y < skyRows; y++) {
                int row = y * SAMPLE_W;
                for (int x = 0; x < skyCols; x++) {
                    int c = px[row + x];
                    sumR += Color.red(c);
                    sumG += Color.green(c);
                    sumB += Color.blue(c);
                }
            }
            double bgR = sumR / count, bgG = sumG / count, bgB = sumB / count;
            double var = 0;
            for (int y = 0; y < skyRows; y++) {
                int row = y * SAMPLE_W;
                for (int x = 0; x < skyCols; x++) {
                    int c = px[row + x];
                    double d = colorDistance(Color.red(c), Color.green(c), Color.blue(c), bgR, bgG, bgB);
                    var += d * d;
                }
            }
            double spread = Math.sqrt(var / count);
            if (spread > MAX_SKY_SPREAD) {
                scaled.recycle();
                return null;
            }

            // Build foreground alpha strictly within the clock-overlap strip (y: 10%..30%).
            int topY = (int) (SAMPLE_H * 0.10f);
            int botY = (int) (SAMPLE_H * 0.30f);
            int fgHits = 0;
            int stripPixels = Math.max(1, (botY - topY) * skyCols);
            int[] out = new int[SAMPLE_W * SAMPLE_H];
            for (int y = topY; y < botY; y++) {
                int row = y * SAMPLE_W;
                float edgeFade = Math.min(1f, (botY - y) / 6f);
                for (int x = 0; x < skyCols; x++) {
                    int c = px[row + x];
                    double d = colorDistance(Color.red(c), Color.green(c), Color.blue(c), bgR, bgG, bgB);
                    float alpha = softMaskAlpha(d);
                    if (alpha > 0.5f) fgHits++;
                    int a = Math.round(alpha * edgeFade * 235f);
                    out[row + x] = (a << 24) | (c & 0x00FFFFFF);
                }
            }
            scaled.recycle();

            double ratio = (double) fgHits / stripPixels;
            if (!isSilhouetteBandSuitable(spread, ratio)) return null;

            return Bitmap.createBitmap(out, SAMPLE_W, SAMPLE_H, Bitmap.Config.ARGB_8888);
        } catch (Exception | OutOfMemoryError ignored) {
            return null;
        }
    }

    static double colorDistance(double r1, double g1, double b1, double r2, double g2, double b2) {
        double dr = r1 - r2, dg = g1 - g2, db = b1 - b2;
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    static float softMaskAlpha(double distance) {
        if (distance <= LOW_THRESHOLD) return 0f;
        if (distance >= HIGH_THRESHOLD) return 1f;
        return (float) ((distance - LOW_THRESHOLD) / (HIGH_THRESHOLD - LOW_THRESHOLD));
    }

    static boolean isSilhouetteBandSuitable(double skySpread, double foregroundRatio) {
        return skySpread <= MAX_SKY_SPREAD
                && foregroundRatio >= MIN_FOREGROUND_RATIO
                && foregroundRatio <= MAX_FOREGROUND_RATIO;
    }
}
