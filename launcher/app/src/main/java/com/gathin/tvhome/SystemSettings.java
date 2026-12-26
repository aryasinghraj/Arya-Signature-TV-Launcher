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
    static final String ACTION_TV_ACCESSORIES = "com.android.tv.settings.ACCESSORIES_CONNECTED_DEVICES";
    static final String TV_SETTINGS_PKG = "com.android.tv.settings";

    private SystemSettings() {}

    static Intent intent(Context context, String action) {
        PackageManager pm = context.getPackageManager();
        Intent standard = new Intent(action);
        ResolveInfo resolved = pm.resolveActivity(standard, PackageManager.MATCH_DEFAULT_ONLY);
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
            new ComponentName(TV_SETTINGS_PKG, "com.android.tv.settings.MainSettings");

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

    /** The TV's display or picture settings. Checks vendor PictureActivity entries, then DISPLAY_SETTINGS. */
    static Intent displayIntent(Context context) {
        PackageManager pm = context.getPackageManager();
        ComponentName[] candidates = {
                new ComponentName(TV_SETTINGS_PKG, "com.xiaomi.mitv.settings.picture.PictureActivity"),
                new ComponentName("com.tcl.settings", "com.tcl.settings.PictureActivity"),
                new ComponentName("com.tcl.settings", "com.tcl.settings.ui.PictureActivity"),
                new ComponentName("com.sony.dtv.settings", "com.sony.dtv.settings.PictureActivity"),
                new ComponentName("com.hisense.tv.settings", "com.hisense.tv.settings.PictureActivity"),
                new ComponentName(TV_SETTINGS_PKG, "com.android.tv.settings.device.display.DisplayActivity"),
        };
        for (ComponentName cn : candidates) {
            Intent resolved = exportedComponent(pm, cn);
            if (resolved != null) return resolved;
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
                new ComponentName("com.xiaomi.mitv.settings", "com.xiaomi.mitv.settings.sound.SoundActivity"),
                new ComponentName("com.sony.dtv.settings", "com.sony.dtv.settings.SoundActivity"),
                new ComponentName(TV_SETTINGS_PKG, "com.android.tv.settings.device.sound.SoundActivity"),
        };
        for (ComponentName cn : candidates) {
            Intent found = exportedComponent(pm, cn);
            if (found != null) return found;
        }
        return intent(context, Settings.ACTION_SETTINGS);
    }

    /**
     * Bluetooth / Remotes & Accessories settings.
     * Verified on TCL G10 Google TV 14: android.settings.BLUETOOTH_SETTINGS resolves to nothing,
     * while com.android.tv.settings.ACCESSORIES_CONNECTED_DEVICES opens the native
     * com.android.tv.settings/com.tcl.settings.accessories.AccessoriesActivity screen.
     */
    static Intent bluetoothIntent(Context context) {
        PackageManager pm = context.getPackageManager();
        String[] actions = {
                ACTION_TV_ACCESSORIES,
                Settings.ACTION_BLUETOOTH_SETTINGS,
        };
        for (String action : actions) {
            Intent candidate = new Intent(action);
            ResolveInfo resolved = pm.resolveActivity(candidate, PackageManager.MATCH_DEFAULT_ONLY);
            if (resolved != null && resolved.activityInfo != null
                    && !resolved.activityInfo.name.contains("CTSDummy")) {
                return candidate;
            }
        }
        ComponentName[] components = {
                new ComponentName(TV_SETTINGS_PKG, "com.tcl.settings.accessories.AccessoriesActivity"),
                new ComponentName(TV_SETTINGS_PKG, "com.android.tv.settings.accessories.AccessoriesActivity"),
        };
        for (ComponentName cn : components) {
            Intent found = exportedComponent(pm, cn);
            if (found != null) return found;
        }
        return null;
    }

    /** Pure helper for unit testing fallback ordering. */
    static String[] bluetoothActionOrder() {
        return new String[]{ACTION_TV_ACCESSORIES, Settings.ACTION_BLUETOOTH_SETTINGS};
    }

    private static Intent exportedComponent(PackageManager pm, ComponentName cn) {
        try {
            ActivityInfo info = pm.getActivityInfo(cn, 0);
            if (info.exported) return new Intent().setComponent(cn);
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        return null;
    }
}
