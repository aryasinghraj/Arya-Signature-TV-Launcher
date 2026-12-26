package com.gathin.tvhome;

import android.app.Activity;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;
import android.view.WindowManager;

/**
 * Lightweight Liquid Glass backdrop blur helper.
 * Uses hardware-accelerated RenderEffect / Window blur-behind on Android 12+ (API 31+),
 * and gracefully falls back to a crisp dark translucent scrim on API 26–30 with zero CPU blur cost.
 */
final class GlassBackdrop {
    private static final int DEFAULT_BLUR_PX = 30;
    private static final int WINDOW_BLUR_PX = 56;

    private GlassBackdrop() {}

    static void blurView(View target, boolean enabled) {
        if (target == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            target.setRenderEffect(enabled
                    ? RenderEffect.createBlurEffect(DEFAULT_BLUR_PX, DEFAULT_BLUR_PX, Shader.TileMode.CLAMP)
                    : null);
        }
    }

    static void applyWindowBlur(Activity activity) {
        if (activity == null || activity.getWindow() == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
                lp.setBlurBehindRadius(WINDOW_BLUR_PX);
                activity.getWindow().setAttributes(lp);
            } catch (RuntimeException ignored) {
                // Some TV WindowManagers restrict blur-behind; translucent scrim stays active.
            }
        }
    }

    static boolean supportsHardwareBlur() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
    }
}
