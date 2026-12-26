package com.gathin.tvhome;

import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.os.Build;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Portable device-adaptive compatibility & layout profile for Arya Signature Edition.
 * Automatically detects hardware, display density, system settings activities, blur/standby support,
 * and remote-control hints on any Android/Google TV instead of hardcoding one TCL model.
 */
final class DeviceProfile {
    private static final String TAG = "AryaDeviceProfile";
    private static final String AUDIT_FILE = "device-audit.txt";
    private static final String PREF_AUDIT_KEY = "arya_first_run_audit_sdk";

    /** Exact panel proportion measured from the reference tvOS screenshot (608 / 2000 px). */
    static final float CC_WIDTH_FRACTION = 0.304f;
    static final float CC_SIDE_MARGIN_FRACTION = 0.022f;
    static final float CC_VERT_MARGIN_FRACTION = 0.036f;
    private static final float CC_MIN_WIDTH_DP = 264f;
    private static final float CC_MAX_WIDTH_DP = 320f;

    enum Family {
        TCL, SONY, HISENSE, XIAOMI, GOOGLE_TV, PHILIPS, GENERIC_ANDROID_TV
    }

    private DeviceProfile() {}

    static Family classifyFamily(String manufacturer, String brand, String model) {
        String s = ((manufacturer == null ? "" : manufacturer) + " "
                + (brand == null ? "" : brand) + " "
                + (model == null ? "" : model)).toLowerCase(Locale.ROOT);
        if (s.contains("tcl") || s.contains("ffalcon") || s.contains("thomson")) return Family.TCL;
        if (s.contains("sony") || s.contains("bravia")) return Family.SONY;
        if (s.contains("hisense") || s.contains("vidaa")) return Family.HISENSE;
        if (s.contains("xiaomi") || s.contains("mitv") || s.contains("redmi")) return Family.XIAOMI;
        if (s.contains("philips") || s.contains("tpv")) return Family.PHILIPS;
        if (s.contains("google") || s.contains("chromecast") || s.contains("sabrina")) return Family.GOOGLE_TV;
        return Family.GENERIC_ANDROID_TV;
    }

    static Family currentFamily() {
        return classifyFamily(Build.MANUFACTURER, Build.BRAND, Build.MODEL);
    }

    /**
     * Computes Control Center panel width proportionally from the actual screen width & density.
     * On 1920x1080 @ 320dpi (960dp wide): 0.304 * 960 = 292dp (matches reference 0.584 W:H ratio).
     */
    static int controlCenterWidthPx(int screenWidthPx, float density) {
        float safeDensity = Math.max(0.75f, density);
        float minPx = CC_MIN_WIDTH_DP * safeDensity;
        float maxPx = CC_MAX_WIDTH_DP * safeDensity;
        float raw = screenWidthPx * CC_WIDTH_FRACTION;
        return Math.round(Math.max(minPx, Math.min(maxPx, raw)));
    }

    static int controlCenterSideMarginPx(int screenWidthPx, float density) {
        float safeDensity = Math.max(0.75f, density);
        return Math.round(Math.max(14f * safeDensity, Math.min(32f * safeDensity, screenWidthPx * CC_SIDE_MARGIN_FRACTION)));
    }

    static int controlCenterVertMarginPx(int screenHeightPx, float density) {
        float safeDensity = Math.max(0.75f, density);
        return Math.round(Math.max(14f * safeDensity, Math.min(30f * safeDensity, screenHeightPx * CC_VERT_MARGIN_FRACTION)));
    }

    /** Reusable remote Settings keycode defaults by TV family (never forces unverified keys). */
    static int[] recommendedSettingsKeycodes(Family family) {
        if (family == Family.TCL) return new int[]{83, 176}; // Verified Gear=83 on BT_RC833A_B4 + standard KEYCODE_SETTINGS
        return new int[]{176}; // Standard Android KEYCODE_SETTINGS fallback for portable setups
    }

    static boolean canWriteSystemSettings(Context ctx) {
        if (ctx == null) return false;
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.System.canWrite(ctx);
    }

    static boolean hasBluetoothFeature(Context ctx) {
        if (ctx == null) return false;
        PackageManager pm = ctx.getPackageManager();
        return pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
                || pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE);
    }

    static boolean hasWifiFeature(Context ctx) {
        return ctx != null && ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_WIFI);
    }

    static boolean hasEthernetFeature(Context ctx) {
        return ctx != null && ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_ETHERNET);
    }

    @SuppressWarnings("deprecation")
    static boolean isBluetoothEnabledSafe(Context ctx) {
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            return adapter != null && adapter.isEnabled();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    static boolean canResolveIntent(Context ctx, Intent intent) {
        return ctx != null && intent != null
                && ctx.getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null;
    }

    /** Builds a human-readable Device Compatibility & Audit Report usable on any TV. */
    static String buildCompatibilityReport(Context ctx) {
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        Family family = currentFamily();
        int widthDp = Math.round(dm.widthPixels / Math.max(0.5f, dm.density));
        int heightDp = Math.round(dm.heightPixels / Math.max(0.5f, dm.density));
        int ccWidthDp = Math.round(controlCenterWidthPx(dm.widthPixels, dm.density) / Math.max(0.5f, dm.density));

        boolean wifiSettings = canResolveIntent(ctx, SystemSettings.intent(ctx, Settings.ACTION_WIFI_SETTINGS));
        boolean btSettings = SystemSettings.bluetoothIntent(ctx) != null;
        boolean soundSettings = canResolveIntent(ctx, SystemSettings.soundIntent(ctx));
        boolean displaySettings = canResolveIntent(ctx, SystemSettings.displayIntent(ctx));
        boolean appsSettings = canResolveIntent(ctx, SystemSettings.intent(ctx, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
        boolean sysSettings = canResolveIntent(ctx, SystemSettings.intent(ctx, Settings.ACTION_SETTINGS));
        boolean connMgr = ctx.getSystemService(ConnectivityManager.class) != null;

        StringBuilder sb = new StringBuilder();
        sb.append("Device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
                .append(" (").append(Build.DEVICE).append(")\n");
        sb.append("Profile Family: ").append(family.name()).append('\n');
        sb.append("Android / API: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Display: ").append(dm.widthPixels).append("x").append(dm.heightPixels)
                .append(" @ ").append(dm.densityDpi).append("dpi (")
                .append(widthDp).append("x").append(heightDp).append("dp)\n");
        sb.append("Control Center Width: ").append(ccWidthDp).append("dp (")
                .append(Math.round(CC_WIDTH_FRACTION * 100f)).append("% adaptive)\n");
        sb.append("Hardware Blur: ").append(GlassBackdrop.supportsHardwareBlur() ? "Supported (RenderEffect)" : "Scrim fallback").append('\n');
        sb.append("Wi-Fi / Ethernet: ").append(hasWifiFeature(ctx) ? "Wi-Fi" : "No Wi-Fi")
                .append(" / ").append(hasEthernetFeature(ctx) ? "Ethernet" : "No Ethernet")
                .append(connMgr ? " (ConnectivityManager OK)" : " (No ConnectivityManager)").append('\n');
        sb.append("Bluetooth: ").append(hasBluetoothFeature(ctx) ? "Hardware present" : "Not reported")
                .append(" · Settings route: ").append(btSettings ? "Available" : "Unavailable").append('\n');
        sb.append("Settings Routes: ")
                .append("Wi-Fi=").append(okNo(wifiSettings))
                .append(", Sound=").append(okNo(soundSettings))
                .append(", Picture=").append(okNo(displaySettings))
                .append(", Apps=").append(okNo(appsSettings))
                .append(", System=").append(okNo(sysSettings)).append('\n');
        sb.append("Direct Brightness Write: ").append(canWriteSystemSettings(ctx)
                ? "Permitted" : "Restricted (opens TV Picture Settings)").append('\n');
        sb.append("Deep-Idle Standby: ").append(IdlePowerManager.canTriggerNativeStandby()
                ? "Native standby ready" : "Display dim fallback (bind HomeKeyService for native standby)").append('\n');
        sb.append("Power Menu Action: ").append(HomeKeyService.running != null
                ? "GLOBAL_ACTION_POWER_DIALOG ready" : "Falls back to TV Settings").append('\n');
        return sb.toString().trim();
    }

    /** Logs and writes device-audit.txt once per SDK version / first launch on any new TV. */
    static void runFirstRunAuditIfNeeded(Context ctx) {
        if (ctx == null) return;
        SharedPreferences prefs = AryaTheme.prefs(ctx);
        String marker = Build.MODEL + ":" + Build.VERSION.SDK_INT + ":" + dmMarker(ctx);
        if (marker.equals(prefs.getString(PREF_AUDIT_KEY, ""))) return;
        String report = buildCompatibilityReport(ctx);
        Log.i(TAG, "First-run compatibility audit:\n" + report);
        prefs.edit().putString(PREF_AUDIT_KEY, marker).apply();
        writeAuditFile(ctx, report);
    }

    static void writeAuditFile(Context ctx, String report) {
        try {
            File dir = ctx.getExternalFilesDir(null);
            if (dir == null) return;
            File out = new File(dir, AUDIT_FILE);
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write((report + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
        }
    }

    private static String dmMarker(Context ctx) {
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        return dm.widthPixels + "x" + dm.heightPixels + "@" + dm.densityDpi;
    }

    private static String okNo(boolean v) {
        return v ? "OK" : "Missing";
    }
}
