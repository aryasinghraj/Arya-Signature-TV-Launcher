package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

/**
 * Lightweight persisted countdown Sleep Timer shared between Control Center, Home, and Ambient Display.
 */
final class SleepManager {
    private static final String PREFS = "arya_sleep_timer";
    private static final String KEY_DEADLINE_ELAPSED = "deadline_elapsed_ms";
    private static final String KEY_DURATION_MIN = "duration_min";

    static final int[] OPTIONS_MINUTES = {0, 15, 30, 45, 60, 90, 120};

    private SleepManager() {}

    static void setMinutes(Context ctx, int minutes) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (minutes <= 0) {
            p.edit().clear().apply();
        } else {
            long deadline = SystemClock.elapsedRealtime() + minutes * 60_000L;
            p.edit().putLong(KEY_DEADLINE_ELAPSED, deadline)
                    .putInt(KEY_DURATION_MIN, minutes)
                    .apply();
        }
    }

    static void clear(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    static long remainingMs(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long deadline = p.getLong(KEY_DEADLINE_ELAPSED, 0L);
        if (deadline <= 0L) return 0L;
        long now = SystemClock.elapsedRealtime();
        // Handle device reboot (elapsedRealtime resets below stored deadline? check duration bound too).
        long maxSpan = p.getInt(KEY_DURATION_MIN, 120) * 60_000L + 60_000L;
        long left = deadline - now;
        if (left <= 0L || left > maxSpan) {
            return 0L;
        }
        return left;
    }

    static boolean isActive(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_DEADLINE_ELAPSED, 0L) > 0L
                && remainingMs(ctx) > 0L;
    }

    static boolean isExpired(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long deadline = p.getLong(KEY_DEADLINE_ELAPSED, 0L);
        if (deadline <= 0L) return false;
        long now = SystemClock.elapsedRealtime();
        return now >= deadline;
    }

    static String formatRemaining(Context ctx) {
        long ms = remainingMs(ctx);
        if (ms <= 0L) return ctx.getString(R.string.off);
        long totalMin = (ms + 59_999L) / 60_000L;
        if (totalMin >= 60) {
            long h = totalMin / 60;
            long m = totalMin % 60;
            return m == 0 ? h + "h" : h + "h " + m + "m";
        }
        return totalMin + "m";
    }
}
