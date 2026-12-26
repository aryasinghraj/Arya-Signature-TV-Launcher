package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.content.Context;
import android.media.AudioManager;
import android.os.Build;
import android.view.WindowManager;

/**
 * Safe idle-state and sleep-management helper for Ambient Display & Deep Idle Sleep.
 *
 * Respects active media playback and never uses root, shell hacks, or unsafe shutdown commands.
 * Prefers Android's native GLOBAL_ACTION_LOCK_SCREEN standby via HomeKeyService/InputKeyService
 * (SDK 28+), and falls back to clearing FLAG_KEEP_SCREEN_ON + minimum backlight on the Ambient
 * window so the TV's own hardware power management can sleep cleanly.
 */
final class IdlePowerManager {

    enum SleepResult {
        NATIVE_STANDBY_SENT,
        DISPLAY_DIMMED_FALLBACK,
        SUPPRESSED_ACTIVE_MEDIA
    }

    private IdlePowerManager() {}

    /** True when media audio is actively playing (e.g., music/video/cast playback). */
    static boolean isMediaPlaying(Context ctx) {
        if (ctx == null) return false;
        try {
            AudioManager audio = ctx.getSystemService(AudioManager.class);
            return audio != null && audio.isMusicActive();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /** True when idle transition to Ambient Display or Sleep should be postponed. */
    static boolean shouldSuppressIdle(Context ctx) {
        return isMediaPlaying(ctx);
    }

    /** True when the launcher can trigger native Android TV standby without root. */
    static boolean canTriggerNativeStandby() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                && (HomeKeyService.running != null || InputKeyService.running != null);
    }

    /** Attempts safe deep-idle TV sleep / standby. */
    static SleepResult enterSleep(Activity activity) {
        if (isMediaPlaying(activity)) return SleepResult.SUPPRESSED_ACTIVE_MEDIA;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            AccessibilityService svc = HomeKeyService.running != null
                    ? HomeKeyService.running : InputKeyService.running;
            if (svc != null) {
                boolean ok = svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
                if (ok) return SleepResult.NATIVE_STANDBY_SENT;
            }
        }
        // Safe fallback: allow the TV's own screen-off timeout to fire and drop window brightness.
        if (activity != null && activity.getWindow() != null) {
            activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
            lp.screenBrightness = 0.01f;
            activity.getWindow().setAttributes(lp);
        }
        return SleepResult.DISPLAY_DIMMED_FALLBACK;
    }

    /** Restores default window brightness when waking back from deep-idle dim fallback. */
    static void restoreWindowBrightness(Activity activity) {
        if (activity == null || activity.getWindow() == null) return;
        WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        activity.getWindow().setAttributes(lp);
    }
}
