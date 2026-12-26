package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

/**
 * CleanYourTV – Arya Signature Edition preferences & accent system.
 * Stored in the existing launcher_settings SharedPreferences so resets and theme sync remain cohesive.
 */
final class AryaTheme {

    static final String KEY_ACCENT_PRESET = "arya_accent_preset";
    static final String KEY_SHOW_BRAND = "arya_show_brand";
    static final String KEY_SHOW_GREETING = "arya_show_greeting";
    static final String KEY_SHOW_CLOCK = "arya_show_clock";
    static final String KEY_BRAND_TEXT = "arya_brand_text";
    static final String KEY_STARTUP_GREETING = "arya_startup_greeting";
    static final String KEY_AMBIENT_TIMEOUT = "arya_ambient_timeout_min";
    static final String KEY_SLEEP_TIMEOUT = "arya_sleep_timeout_min";
    static final String KEY_AMBIENT_STYLE = "arya_ambient_style";
    static final String KEY_AMBIENT_WALLPAPER = "arya_ambient_wallpaper";
    static final String KEY_AMBIENT_BRAND = "arya_ambient_brand";
    static final String KEY_AMBIENT_WEATHER = "arya_ambient_weather";
    static final String KEY_WEATHER_TEXT = "arya_weather_cached_text";
    static final String KEY_VOLUME_OVERLAY = "arya_volume_overlay";
    static final String KEY_NOTIF_OVERLAY = "arya_notif_overlay";
    static final String KEY_DEPTH_EFFECT = "arya_depth_effect";

    static final String DEFAULT_BRAND = "MADE BY ARYA";

    static final String ACCENT_SILVER = "silver";
    static final String ACCENT_ICE = "ice";
    static final String ACCENT_CHAMPAGNE = "champagne";
    static final String ACCENT_EMERALD = "emerald";
    static final String ACCENT_CORAL = "coral";
    static final String ACCENT_VIOLET = "violet";

    static final String[] ACCENT_IDS = {
            ACCENT_SILVER, ACCENT_ICE, ACCENT_CHAMPAGNE, ACCENT_EMERALD, ACCENT_CORAL, ACCENT_VIOLET
    };

    static final String STYLE_MINIMAL = "minimal";
    static final String STYLE_GLASS = "glass";
    static final String STYLE_EDITORIAL = "editorial";

    static final String[] AMBIENT_STYLES = {STYLE_MINIMAL, STYLE_GLASS, STYLE_EDITORIAL};
    static final int[] AMBIENT_TIMEOUT_OPTIONS = {0, 1, 2, 3, 5, 10, 15, 30};
    static final int[] SLEEP_TIMEOUT_OPTIONS = {0, 5, 10, 15, 20, 30, 60};

    private AryaTheme() {}

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
    }

    static String accentPreset(Context ctx) {
        String v = prefs(ctx).getString(KEY_ACCENT_PRESET, ACCENT_SILVER);
        for (String id : ACCENT_IDS) {
            if (id.equals(v)) return v;
        }
        return ACCENT_SILVER;
    }

    static void setAccentPreset(Context ctx, String preset) {
        prefs(ctx).edit().putString(KEY_ACCENT_PRESET, preset).apply();
    }

    /** Returns 0 for default pure Liquid Glass silver-white, or the chosen ARGB accent color. */
    static int accentColor(Context ctx) {
        return accentColorFor(accentPreset(ctx));
    }

    static int accentColorFor(String preset) {
        if (preset == null) return 0;
        switch (preset) {
            case ACCENT_ICE: return 0xFF7AC8FF;
            case ACCENT_CHAMPAGNE: return 0xFFF2D29B;
            case ACCENT_EMERALD: return 0xFF7AE5BE;
            case ACCENT_CORAL: return 0xFFFF9A9E;
            case ACCENT_VIOLET: return 0xFFC2AEFF;
            case ACCENT_SILVER:
            default:
                return 0; // pure white Liquid Glass highlight
        }
    }

    /** Solid tint color for UI indicators, progress bars, and selected pills. */
    static int uiAccentColor(Context ctx) {
        int c = accentColor(ctx);
        return c == 0 ? 0xFFEAEFF5 : c;
    }

    static String accentLabel(Context ctx, String preset) {
        switch (preset) {
            case ACCENT_ICE: return ctx.getString(R.string.accent_ice);
            case ACCENT_CHAMPAGNE: return ctx.getString(R.string.accent_champagne);
            case ACCENT_EMERALD: return ctx.getString(R.string.accent_emerald);
            case ACCENT_CORAL: return ctx.getString(R.string.accent_coral);
            case ACCENT_VIOLET: return ctx.getString(R.string.accent_violet);
            case ACCENT_SILVER:
            default:
                return ctx.getString(R.string.accent_silver);
        }
    }

    static String brandText(Context ctx) {
        String custom = prefs(ctx).getString(KEY_BRAND_TEXT, "").trim();
        return custom.isEmpty() ? ctx.getString(R.string.made_by_arya) : custom;
    }

    static boolean showBrand(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_BRAND, true);
    }

    static boolean showGreeting(Context ctx, boolean configDefault) {
        return prefs(ctx).getBoolean(KEY_SHOW_GREETING, configDefault);
    }

    static boolean showClock(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_CLOCK, true);
    }

    static boolean startupGreeting(Context ctx) {
        return prefs(ctx).getBoolean(KEY_STARTUP_GREETING, false);
    }

    static boolean depthEffectEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_DEPTH_EFFECT, true);
    }

    static int ambientTimeoutMinutes(Context ctx, int fallback) {
        int def = fallback > 0 ? fallback : 5;
        int v = prefs(ctx).getInt(KEY_AMBIENT_TIMEOUT, def);
        return v < 0 ? def : Math.min(v, 1440);
    }

    static int sleepTimeoutMinutes(Context ctx) {
        int v = prefs(ctx).getInt(KEY_SLEEP_TIMEOUT, 10);
        return v < 0 ? 10 : Math.min(v, 1440);
    }

    static String ambientStyle(Context ctx) {
        String v = prefs(ctx).getString(KEY_AMBIENT_STYLE, STYLE_MINIMAL);
        for (String s : AMBIENT_STYLES) {
            if (s.equals(v)) return v;
        }
        return STYLE_MINIMAL;
    }

    static String ambientStyleLabel(Context ctx, String style) {
        switch (style) {
            case STYLE_GLASS: return ctx.getString(R.string.ambient_style_glass);
            case STYLE_EDITORIAL: return ctx.getString(R.string.ambient_style_editorial);
            case STYLE_MINIMAL:
            default:
                return ctx.getString(R.string.ambient_style_minimal);
        }
    }

    static boolean ambientWallpaper(Context ctx, boolean fallback) {
        return prefs(ctx).getBoolean(KEY_AMBIENT_WALLPAPER, fallback);
    }

    static boolean ambientBrand(Context ctx) {
        return prefs(ctx).getBoolean(KEY_AMBIENT_BRAND, true);
    }

    static boolean ambientWeather(Context ctx) {
        return prefs(ctx).getBoolean(KEY_AMBIENT_WEATHER, false);
    }

    /** Returns optional cached weather string pushed by a local provider/add-on; empty when unavailable. */
    static String cachedWeather(Context ctx) {
        return prefs(ctx).getString(KEY_WEATHER_TEXT, "").trim();
    }

    static boolean volumeOverlayEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_VOLUME_OVERLAY, true);
    }

    static boolean notifOverlayEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_NOTIF_OVERLAY, true);
    }

    static int withAlpha(int rgb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0x00FFFFFF);
    }

    static int liftColor(int color, float amount) {
        int r = Math.round(Color.red(color) + (255 - Color.red(color)) * amount);
        int g = Math.round(Color.green(color) + (255 - Color.green(color)) * amount);
        int b = Math.round(Color.blue(color) + (255 - Color.blue(color)) * amount);
        return Color.argb(Color.alpha(color), Math.min(255, r), Math.min(255, g), Math.min(255, b));
    }

    static void clearAryaChoices(SharedPreferences.Editor editor) {
        editor.remove(KEY_ACCENT_PRESET)
                .remove(KEY_SHOW_BRAND)
                .remove(KEY_SHOW_GREETING)
                .remove(KEY_SHOW_CLOCK)
                .remove(KEY_STARTUP_GREETING)
                .remove(KEY_AMBIENT_TIMEOUT)
                .remove(KEY_SLEEP_TIMEOUT)
                .remove(KEY_AMBIENT_STYLE)
                .remove(KEY_AMBIENT_WALLPAPER)
                .remove(KEY_AMBIENT_BRAND)
                .remove(KEY_AMBIENT_WEATHER)
                .remove(KEY_VOLUME_OVERLAY)
                .remove(KEY_NOTIF_OVERLAY)
                .remove(KEY_DEPTH_EFFECT);
    }

    static boolean hasAnyAryaChoice(SharedPreferences p) {
        return p.contains(KEY_ACCENT_PRESET) || p.contains(KEY_SHOW_BRAND)
                || p.contains(KEY_SHOW_GREETING) || p.contains(KEY_SHOW_CLOCK)
                || p.contains(KEY_STARTUP_GREETING) || p.contains(KEY_AMBIENT_TIMEOUT)
                || p.contains(KEY_SLEEP_TIMEOUT)
                || p.contains(KEY_AMBIENT_STYLE) || p.contains(KEY_AMBIENT_WALLPAPER)
                || p.contains(KEY_AMBIENT_BRAND) || p.contains(KEY_AMBIENT_WEATHER)
                || p.contains(KEY_VOLUME_OVERLAY) || p.contains(KEY_NOTIF_OVERLAY)
                || p.contains(KEY_DEPTH_EFFECT);
    }
}
