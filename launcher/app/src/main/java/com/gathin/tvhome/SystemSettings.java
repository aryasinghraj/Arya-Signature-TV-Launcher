package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.Settings;

/** The standard settings intent, or, when nothing usable answers it, the first vendor settings entry
 *  from settings_fallback_components whose activity is installed (Xiaomi China, TCL / FFALCON, Fire OS), else the
 *  AOSP TV settings app's main screen where it is installed. */
final class SystemSettings {
    private SystemSettings() {}

    static Intent intent(Context context, String action) {
        PackageManager pm = context.getPackageManager();
        Intent standard = new Intent(action);
        ResolveInfo resolved = pm.resolveActivity(standard, PackageManager.MATCH_DEFAULT_ONLY);
        // Fire OS resolves the standard actions to a CTS compliance stub that opens nothing;
        // treat it as missing so the vendor fallback runs.
        if (resolved != null && !resolved.activityInfo.name.contains("CTSDummy")) return standard;
        Intent vendor = vendorIntent(context);
        if (vendor != null) return vendor;
        Intent aosp = new Intent().setComponent(AOSP_TV_SETTINGS);
        try {
            pm.getPackageInfo(AOSP_TV_SETTINGS.getPackageName(), 0);
            return aosp;
        } catch (PackageManager.NameNotFoundException e) {
            return standard;
        }
    }

    private static final ComponentName AOSP_TV_SETTINGS =
            new ComponentName("com.android.tv.settings", "com.android.tv.settings.MainSettings");

    /** First safe vendor settings entry from settings_fallback_components whose activity is exported, or null. */
    static Intent vendorIntent(Context context) {
        PackageManager pm = context.getPackageManager();
        for (String value : context.getResources().getStringArray(R.array.settings_fallback_components)) {
            ComponentName component = ComponentName.unflattenFromString(value);
            if (component == null) continue;
            ActivityInfo info;
            try {
                info = pm.getActivityInfo(component, 0);
            } catch (PackageManager.NameNotFoundException e) {
                continue;
            }
            if (!info.exported) continue;
            return new Intent().setComponent(component);
        }
        return null;
    }

    /** The TV's App info page for pkg, or null where the firmware has none (CVTE's settings app, #1202). */
    static Intent appInfo(Context context, String pkg) {
        Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
        return context.getPackageManager().resolveActivity(info, PackageManager.MATCH_DEFAULT_ONLY) != null ? info : null;
    }

    /**
     * The TV's display or picture settings. Checks Xiaomi's PictureActivity, TCL's PictureActivity,
     * and finally standard Android DISPLAY_SETTINGS.
     */
    static Intent displayIntent(Context context) {
        PackageManager pm = context.getPackageManager();
        ComponentName[] candidates = {
                new ComponentName("com.android.tv.settings", "com.xiaomi.mitv.settings.picture.PictureActivity"),
                new ComponentName("com.tcl.settings", "com.tcl.settings.PictureActivity"),
                new ComponentName("com.tcl.settings", "com.tcl.settings.ui.PictureActivity"),
        };
        for (ComponentName cn : candidates) {
            try {
                ActivityInfo info = pm.getActivityInfo(cn, 0);
                if (info.exported) return new Intent().setComponent(cn);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        return intent(context, Settings.ACTION_DISPLAY_SETTINGS);
    }

    /** Sound settings: tries standard SOUND_SETTINGS, then TCL sound panel, then general Settings. */
    static Intent soundIntent(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent standard = new Intent(Settings.ACTION_SOUND_SETTINGS);
        ResolveInfo resolved = pm.resolveActivity(standard, PackageManager.MATCH_DEFAULT_ONLY);
        if (resolved != null && !resolved.activityInfo.name.contains("CTSDummy")) return standard;
        ComponentName[] candidates = {
                new ComponentName("com.tcl.settings", "com.tcl.settings.SoundActivity"),
                new ComponentName("com.tcl.settings", "com.tcl.settings.ui.SoundActivity"),
        };
        for (ComponentName cn : candidates) {
            try {
                ActivityInfo info = pm.getActivityInfo(cn, 0);
                if (info.exported) return new Intent().setComponent(cn);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        return intent(context, Settings.ACTION_SETTINGS);
    }

    /** Bluetooth settings: standard action, then Android TV Accessories screen, or null if absent. */
    static Intent bluetoothIntent(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent standard = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
        ResolveInfo resolved = pm.resolveActivity(standard, PackageManager.MATCH_DEFAULT_ONLY);
        if (resolved != null && !resolved.activityInfo.name.contains("CTSDummy")) return standard;
        ComponentName tvAcc = new ComponentName("com.android.tv.settings",
                "com.android.tv.settings.accessories.AccessoriesActivity");
        try {
            ActivityInfo info = pm.getActivityInfo(tvAcc, 0);
            if (info.exported) return new Intent().setComponent(tvAcc);
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        return null;
    }
}
