package com.gathin.tvhome;

import android.animation.ArgbEvaluator;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextClock;
import android.widget.TextView;

import java.io.File;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Always-On Ambient Display scene (Arya Signature Edition).
 * Supports Minimal, Liquid Glass Card, and Editorial clock styles, optional Home wallpaper,
 * optional local-provider weather line, MADE BY ARYA signature branding, and slow anti-burn-in drift.
 * Shared by ClockDream (system screensaver) and ClockActivity (Home idle Ambient Display).
 */
final class ClockScene {

    private static final long TICK_MS = 60_000L;
    private static final int MICRO_SHIFT_EVERY_TICKS = 3;
    private static final int GLOW_STEPS = 16;
    private static final long GLOW_STEP_MS = 500L;
    /** Subtle dark neutral-cool Liquid Glass tones for Ambient fallback when no wallpaper is shown. */
    private static final int[] PALETTE = {0xFF1F2B3D, 0xFF1A222E, 0xFF232530, 0xFF182428};
    /** Imperceptible integer-pixel anti-burn-in ring (max ±2 physical px; clock always looks dead-center & crisp). */
    private static final int[][] MICRO_OFFSETS_PX = {
            {0, 0}, {1, 0}, {2, 1}, {1, 2}, {0, 2}, {-1, 2}, {-2, 1}, {-1, 0}, {-1, -1}, {0, -2}, {1, -1}
    };
    private int tickCount;
    private int shiftIndex;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final View content;
    private final TextClock clockView;
    private final TextView weatherView;
    private final TextView brandView;
    private final TextView sleepStatusView;
    private final ClockRefresh clockRefresh;
    private final ImageView ambient;
    private final GradientDrawable glow;
    private Context sceneContext;
    private int colorIndex;
    private int glowColor;
    private boolean wallpaperShown;
    private boolean glowOff;
    private boolean trueColor;
    private File wallpaperFile;
    private int wallpaperShade;
    private Resources wallpaperRes;
    private int wallpaperGeneration;
    private List<File> rotation;
    private long rotationMs;
    private long shownMs;
    private String order;
    private Map<String, Set<String>> moods;
    private String latitude, longitude;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            tickCount++;
            if (tickCount % MICRO_SHIFT_EVERY_TICKS == 0) {
                applyMicroPixelShift();
            }
            shiftGlow();
            advanceWallpaper();
            updateSleepStatus();
            handler.postDelayed(this, TICK_MS);
        }
    };

    ClockScene(View root) {
        content = root.findViewById(R.id.dreamContent);
        clockView = root.findViewById(R.id.dreamClock);
        weatherView = root.findViewById(R.id.dreamWeather);
        brandView = root.findViewById(R.id.dreamBrand);
        sleepStatusView = root.findViewById(R.id.dreamSleepStatus);
        clockRefresh = new ClockRefresh(content);
        ambient = root.findViewById(R.id.dreamAmbient);
        glow = new GradientDrawable();
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        ambient.setBackground(glow);
        ambient.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                glow.setGradientRadius((r - l) * 0.55f));
        colorIndex = random.nextInt(PALETTE.length);
        setGlow(PALETTE[colorIndex]);
    }

    void start() {
        tickCount = 0;
        shiftIndex = 0;
        content.setAlpha(1f);
        content.setTranslationX(0f);
        content.setTranslationY(0f);
        centerGlow();
        updateSleepStatus();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, TICK_MS);
        clockRefresh.start();
        if (wallpaperFile != null && !wallpaperShown) loadWallpaper();
    }

    void stop() {
        handler.removeCallbacksAndMessages(null);
        clockRefresh.stop();
        content.animate().cancel();
        wallpaperGeneration++;
    }

    void useHomeWallpaper(Context ctx) {
        sceneContext = ctx.getApplicationContext();
        Config cfg;
        try {
            cfg = Config.load(ctx);
        } catch (RuntimeException e) {
            return;
        }
        applyAryaStyle(ctx);

        glowOff = !cfg.clockGlow;
        if (glowOff) ambient.setBackground(null);

        if (!AryaTheme.ambientWallpaper(ctx, cfg.clockWallpaper)) return;
        if (cfg.wallpapers.isEmpty()) {
            wallpaperFile = null;
        } else {
            rotation = new ArrayList<>(cfg.wallpapers);
            String shown = ctx.getSharedPreferences("wallpaper_rotation", Context.MODE_PRIVATE)
                    .getString("image", "");
            File current = WallpaperRotation.find(rotation, shown);
            wallpaperFile = current != null ? current : rotation.get(0);
            rotationMs = cfg.wallpaperRotationMinutes * 60_000L;
            order = cfg.wallpaperOrder;
            moods = cfg.wallpaperMoods;
            latitude = moods.isEmpty() ? "" : ctx.getString(R.string.latitude);
            longitude = moods.isEmpty() ? "" : ctx.getString(R.string.longitude);
        }
        trueColor = cfg.wallpaperTrueColor;
        int dim = Math.max(70, Math.min(92, cfg.clockWallpaperDim));
        wallpaperShade = (dim * 255 / 100) << 24;
        wallpaperRes = ctx.getResources();
    }

    private void applyAryaStyle(Context ctx) {
        float density = ctx.getResources().getDisplayMetrics().density;
        String style = AryaTheme.ambientStyle(ctx);
        if (AryaTheme.STYLE_GLASS.equals(style)) {
            content.setBackgroundResource(R.drawable.liquid_glass_ambient_card);
            int pxH = Math.round(44 * density);
            int pxV = Math.round(30 * density);
            content.setPadding(pxH, pxV, pxH, pxV);
            if (clockView != null) clockView.setTextSize(108f);
        } else if (AryaTheme.STYLE_EDITORIAL.equals(style)) {
            content.setBackground(null);
            content.setPadding(0, 0, 0, 0);
            if (clockView != null) {
                clockView.setTextSize(138f);
                clockView.setLetterSpacing(-0.06f);
            }
        } else {
            content.setBackground(null);
            content.setPadding(0, 0, 0, 0);
            if (clockView != null) {
                clockView.setTextSize(126f);
                clockView.setLetterSpacing(-0.045f);
            }
        }

        if (brandView != null) {
            brandView.setText(AryaTheme.brandText(ctx));
            brandView.setVisibility(AryaTheme.ambientBrand(ctx) ? View.VISIBLE : View.GONE);
        }

        if (weatherView != null) {
            String weather = AryaTheme.ambientWeather(ctx) ? AryaTheme.cachedWeather(ctx) : "";
            if (!weather.isEmpty()) {
                weatherView.setText(weather);
                weatherView.setVisibility(View.VISIBLE);
            } else {
                weatherView.setVisibility(View.GONE);
            }
        }
    }

    private void updateSleepStatus() {
        if (sleepStatusView == null || sceneContext == null) return;
        if (SleepManager.isActive(sceneContext)) {
            sleepStatusView.setText(sceneContext.getString(R.string.sleep_status_format,
                    SleepManager.formatRemaining(sceneContext)));
            sleepStatusView.setVisibility(View.VISIBLE);
        } else {
            sleepStatusView.setVisibility(View.GONE);
        }
    }

    private void loadWallpaper() {
        File file = wallpaperFile;
        int shade = wallpaperShade;
        boolean deep = trueColor;
        Resources res = wallpaperRes;
        DisplayMetrics dm = res.getDisplayMetrics();
        int w = dm.widthPixels, h = dm.heightPixels;
        int generation = ++wallpaperGeneration;
        new Thread(() -> {
            Bitmap bmp = decode(file, w, h, deep);
            if (bmp == null) return;
            handler.post(() -> {
                if (generation != wallpaperGeneration || wallpaperShown) {
                    bmp.recycle();
                    return;
                }
                wallpaperShown = true;
                ambient.setBackground(null);
                ambient.setImageDrawable(new LayerDrawable(new Drawable[]{
                        new BitmapDrawable(res, bmp), new ColorDrawable(shade)}));
            });
        }, "clock-wallpaper").start();
    }

    private static Bitmap decode(File file, int screenW, int screenH, boolean trueColor) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            int degrees = WallpaperOrientation.degrees(file);
            boolean sideways = WallpaperOrientation.sideways(degrees);
            int width = sideways ? options.outHeight : options.outWidth;
            int height = sideways ? options.outWidth : options.outHeight;
            if (width <= 0 || height <= 0) return null;
            int sample = WallpaperSize.sampleSize(width, height, screenW, screenH);
            if (!WallpaperSize.accepted(width / sample, height / sample)) return null;
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            int[] scale = WallpaperSize.coverScale(width / sample, height / sample, screenW, screenH);
            if (scale != null) {
                options.inScaled = true;
                options.inDensity = scale[0];
                options.inTargetDensity = scale[1];
            }
            options.inPreferredConfig = trueColor ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
            options.inPreferredColorSpace = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB);
            return WallpaperOrientation.apply(BitmapFactory.decodeFile(file.getPath(), options), degrees);
        } catch (Exception | OutOfMemoryError failure) {
            return null;
        }
    }

    private void advanceWallpaper() {
        if (rotation == null || rotationMs <= 0 || rotation.size() < 2) return;
        shownMs += TICK_MS;
        if (shownMs < rotationMs) return;
        shownMs = 0;
        File next = WallpaperRotation.pick(playable(), wallpaperFile.getName(), order, random);
        if (next.equals(wallpaperFile)) return;
        wallpaperFile = next;
        wallpaperShown = false;
        loadWallpaper();
    }

    private List<File> playable() {
        if (moods.isEmpty()) return rotation;
        LocalDateTime now = LocalDateTime.now();
        int[] sun = WallpaperMood.sun(now.toLocalDate(), latitude, longitude, ZoneId.systemDefault());
        return WallpaperMood.select(rotation, moods,
                WallpaperMood.timeOfDay(now.getHour() * 60 + now.getMinute(), sun[0], sun[1]));
    }

    /** Silent integer-pixel micro-shift (±2px max) — zero fade, zero blur, zero visible drift. */
    private void applyMicroPixelShift() {
        shiftIndex = (shiftIndex + 1) % MICRO_OFFSETS_PX.length;
        int[] off = MICRO_OFFSETS_PX[shiftIndex];
        content.setTranslationX(off[0]);
        content.setTranslationY(off[1]);
    }

    private void centerGlow() {
        glow.setGradientCenter(0.5f, 0.5f);
    }

    private void shiftGlow() {
        if (wallpaperShown || glowOff) return;
        int from = glowColor;
        colorIndex = (colorIndex + 1) % PALETTE.length;
        int to = PALETTE[colorIndex];
        ArgbEvaluator mix = new ArgbEvaluator();
        for (int i = 1; i <= GLOW_STEPS; i++) {
            float f = (float) i / GLOW_STEPS;
            handler.postDelayed(() -> setGlow((int) mix.evaluate(f, from, to)), i * GLOW_STEP_MS);
        }
    }

    private void setGlow(int color) {
        glowColor = color;
        int c = color & 0x00FFFFFF;
        glow.setColors(new int[]{0x40000000 | c, 0x14000000 | c, 0x00000000 | c});
    }
}
