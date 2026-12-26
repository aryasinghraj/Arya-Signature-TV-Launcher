package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;

import java.io.File;

/**
 * Genuine iOS/tvOS-style Wallpaper Depth Effect for centered hero clock compositions.
 *
 * Samples the outer left/right sky edges row-by-row so smooth twilight gradients never confuse
 * the mask, then isolates a clean foreground silhouette (e.g. a mountain peak) strictly inside
 * the lower centered clock region. Applies the exact same wallpaper dim factor as WallpaperPlayer
 * so there is zero seam or brightness mismatch. Gracefully hides itself with zero artifacts on
 * busy/portrait wallpapers (such as the user's Spider-Man wallpaper).
 */
final class DepthEffect {
    private static final int SAMPLE_W = 960;
    private static final int SAMPLE_H = 540;

    // Centered clock region matching activity_main.xml (left=20%..80%, y=12%..42%).
    private static final float BAND_LEFT_F = 0.22f;
    private static final float BAND_RIGHT_F = 0.78f;
    private static final float BAND_TOP_F = 0.14f;
    private static final float BAND_BOT_F = 0.40f;

    // Outer clean-sky sample columns (avoids the centered peak itself).
    private static final float SKY_LEFT_END_F = 0.20f;
    private static final float SKY_RIGHT_START_F = 0.80f;

    private static final double MAX_ROW_SKY_SPREAD = 36.0;
    private static final double MIN_FOREGROUND_RATIO = 0.04;
    private static final double MAX_FOREGROUND_RATIO = 0.50;
    private static final double MAX_TOP_CLEAR_RATIO = 0.10;
    private static final double LOW_THRESHOLD = 28.0;
    private static final double HIGH_THRESHOLD = 62.0;

    private final Handler main = new Handler(Looper.getMainLooper());
    private int generation;

    void apply(File wallpaper, ImageView target, boolean enabled, int dimPercent) {
        int gen = ++generation;
        if (target == null) return;
        if (!enabled || wallpaper == null || !wallpaper.isFile()) {
            target.setImageDrawable(null);
            target.setVisibility(View.GONE);
            return;
        }
        final int dimColor = dimPercent > 0 ? (Math.min(100, dimPercent) * 255 / 100) << 24 : 0;
        new Thread(() -> {
            Bitmap mask = extractForegroundBand(wallpaper, dimColor);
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

    private static Bitmap extractForegroundBand(File file, int dimColor) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int sample = Math.max(1, Math.min(bounds.outWidth / SAMPLE_W, bounds.outHeight / SAMPLE_H));
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            opts.inPreferredColorSpace = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB);
            Bitmap decoded = BitmapFactory.decodeFile(file.getPath(), opts);
            if (decoded == null) return null;

            // Match centerCrop aspect to SAMPLE_W x SAMPLE_H so overlay aligns pixel-for-pixel.
            Bitmap scaled = centerCropScale(decoded, SAMPLE_W, SAMPLE_H);
            if (scaled != decoded) decoded.recycle();

            // Paint identical dim factor onto pixels used for display so cutout blends invisibly.
            Bitmap displayScaled = scaled;
            if (dimColor != 0) {
                displayScaled = scaled.copy(Bitmap.Config.ARGB_8888, true);
                new Canvas(displayScaled).drawColor(dimColor);
            }

            int[] srcPx = new int[SAMPLE_W * SAMPLE_H];
            int[] dispPx = new int[SAMPLE_W * SAMPLE_H];
            scaled.getPixels(srcPx, 0, SAMPLE_W, 0, 0, SAMPLE_W, SAMPLE_H);
            displayScaled.getPixels(dispPx, 0, SAMPLE_W, 0, 0, SAMPLE_W, SAMPLE_H);
            if (displayScaled != scaled) displayScaled.recycle();
            scaled.recycle();

            int leftX = Math.round(SAMPLE_W * BAND_LEFT_F);
            int rightX = Math.round(SAMPLE_W * BAND_RIGHT_F);
            int topY = Math.round(SAMPLE_H * BAND_TOP_F);
            int botY = Math.round(SAMPLE_H * BAND_BOT_F);
            int skyLeftEnd = Math.round(SAMPLE_W * SKY_LEFT_END_F);
            int skyRightStart = Math.round(SAMPLE_W * SKY_RIGHT_START_F);

            // Compute row-by-row outer sky color & uniformity (handles vertical twilight gradients cleanly).
            double[] rowR = new double[botY - topY];
            double[] rowG = new double[botY - topY];
            double[] rowB = new double[botY - topY];
            double maxSpread = 0;

            for (int y = topY; y < botY; y++) {
                int row = y * SAMPLE_W;
                double sr = 0, sg = 0, sb = 0;
                int n = 0;
                for (int x = 0; x < skyLeftEnd; x += 2) {
                    int c = srcPx[row + x];
                    sr += Color.red(c); sg += Color.green(c); sb += Color.blue(c); n++;
                }
                for (int x = skyRightStart; x < SAMPLE_W; x += 2) {
                    int c = srcPx[row + x];
                    sr += Color.red(c); sg += Color.green(c); sb += Color.blue(c); n++;
                }
                double mr = sr / n, mg = sg / n, mb = sb / n;
                int idx = y - topY;
                rowR[idx] = mr; rowG[idx] = mg; rowB[idx] = mb;

                double var = 0;
                for (int x = 0; x < skyLeftEnd; x += 4) {
                    int c = srcPx[row + x];
                    double d = colorDistance(Color.red(c), Color.green(c), Color.blue(c), mr, mg, mb);
                    var += d * d;
                }
                for (int x = skyRightStart; x < SAMPLE_W; x += 4) {
                    int c = srcPx[row + x];
                    double d = colorDistance(Color.red(c), Color.green(c), Color.blue(c), mr, mg, mb);
                    var += d * d;
                }
                int vn = ((skyLeftEnd + 3) / 4) + ((SAMPLE_W - skyRightStart + 3) / 4);
                double spread = Math.sqrt(var / Math.max(1, vn));
                if (spread > maxSpread) maxSpread = spread;
            }
            if (maxSpread > MAX_ROW_SKY_SPREAD) return null;

            int bandH = botY - topY;
            int bandW = rightX - leftX;
            int topClearEndY = topY + Math.round(bandH * 0.24f);
            int topClearHits = 0;
            int topClearTotal = Math.max(1, (topClearEndY - topY) * bandW);
            int fgHits = 0;
            int totalBand = Math.max(1, bandH * bandW);

            float[] rawAlpha = new float[SAMPLE_W * SAMPLE_H];
            for (int y = topY; y < botY; y++) {
                int row = y * SAMPLE_W;
                int rIdx = y - topY;
                double mr = rowR[rIdx], mg = rowG[rIdx], mb = rowB[rIdx];
                // Smooth bottom feather so the mask vanishes seamlessly before the dock shelf.
                float botFade = Math.min(1f, (botY - y) / 28f);
                for (int x = leftX; x < rightX; x++) {
                    int c = srcPx[row + x];
                    double d = colorDistance(Color.red(c), Color.green(c), Color.blue(c), mr, mg, mb);
                    float a = softMaskAlpha(d);
                    if (a > 0.5f) {
                        fgHits++;
                        if (y < topClearEndY) topClearHits++;
                    }
                    // Feather left/right crop boundaries so there's never a hard box edge.
                    float sideFade = Math.min(1f, Math.min(x - leftX, rightX - 1 - x) / 24f);
                    rawAlpha[row + x] = a * botFade * sideFade;
                }
            }

            double fgRatio = (double) fgHits / totalBand;
            double topRatio = (double) topClearHits / topClearTotal;
            if (!isCenteredPeakSuitable(maxSpread, fgRatio, topRatio)) return null;

            // Output transparent canvas with softly feathered foreground pixels ONLY in the clock band.
            int[] out = new int[SAMPLE_W * SAMPLE_H];
            for (int y = topY; y < botY; y++) {
                int row = y * SAMPLE_W;
                for (int x = leftX; x < rightX; x++) {
                    // Light 3-tap horizontal/vertical smoothing removes tiny stair-step edges.
                    float a = rawAlpha[row + x];
                    if (x > leftX && x < rightX - 1 && y > topY && y < botY - 1) {
                        a = (a * 2f + rawAlpha[row + x - 1] + rawAlpha[row + x + 1]
                                + rawAlpha[row - SAMPLE_W + x] + rawAlpha[row + SAMPLE_W + x]) / 6f;
                    }
                    if (a <= 0.01f) continue;
                    int ai = Math.min(255, Math.round(a * 255f));
                    out[row + x] = (ai << 24) | (dispPx[row + x] & 0x00FFFFFF);
                }
            }
            return Bitmap.createBitmap(out, SAMPLE_W, SAMPLE_H, Bitmap.Config.ARGB_8888);
        } catch (Exception | OutOfMemoryError ignored) {
            return null;
        }
    }

    private static Bitmap centerCropScale(Bitmap src, int targetW, int targetH) {
        int sw = src.getWidth(), sh = src.getHeight();
        float targetAspect = (float) targetW / targetH;
        float srcAspect = (float) sw / sh;
        int cropX = 0, cropY = 0, cropW = sw, cropH = sh;
        if (srcAspect > targetAspect) {
            cropW = Math.round(sh * targetAspect);
            cropX = (sw - cropW) / 2;
        } else if (srcAspect < targetAspect) {
            cropH = Math.round(sw / targetAspect);
            cropY = (sh - cropH) / 2;
        }
        Bitmap cropped = (cropX == 0 && cropY == 0 && cropW == sw && cropH == sh)
                ? src : Bitmap.createBitmap(src, cropX, cropY, cropW, cropH);
        Bitmap out = (cropped.getWidth() == targetW && cropped.getHeight() == targetH)
                ? cropped : Bitmap.createScaledBitmap(cropped, targetW, targetH, true);
        if (cropped != src && cropped != out) cropped.recycle();
        return out;
    }

    static double colorDistance(double r1, double g1, double b1, double r2, double g2, double b2) {
        double dr = r1 - r2, dg = g1 - g2, db = b1 - b2;
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    static float softMaskAlpha(double distance) {
        if (distance <= LOW_THRESHOLD) return 0f;
        if (distance >= HIGH_THRESHOLD) return 1f;
        float t = (float) ((distance - LOW_THRESHOLD) / (HIGH_THRESHOLD - LOW_THRESHOLD));
        return t * t * (3f - 2f * t); // smoothstep for silky anti-aliased edge
    }

    static boolean isCenteredPeakSuitable(double maxRowSkySpread, double foregroundRatio, double topClearRatio) {
        return maxRowSkySpread <= MAX_ROW_SKY_SPREAD
                && foregroundRatio >= MIN_FOREGROUND_RATIO
                && foregroundRatio <= MAX_FOREGROUND_RATIO
                && topClearRatio <= MAX_TOP_CLEAR_RATIO;
    }
}
