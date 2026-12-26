package com.gathin.tvhome;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Unified Liquid Glass notification banner matching the Arya Signature Edition visual language.
 * Uses a custom Toast view safely within launcher screens without requiring overlay permissions.
 */
final class GlassToast {
    private GlassToast() {}

    @SuppressWarnings("deprecation")
    static void show(Context ctx, int messageRes) {
        show(ctx, ctx.getString(messageRes), 0, Toast.LENGTH_SHORT);
    }

    @SuppressWarnings("deprecation")
    static void show(Context ctx, CharSequence message) {
        show(ctx, message, 0, Toast.LENGTH_SHORT);
    }

    @SuppressWarnings("deprecation")
    static void show(Context ctx, CharSequence message, int iconRes, int duration) {
        if (ctx == null || message == null) return;
        if (!AryaTheme.notifOverlayEnabled(ctx)) {
            Toast.makeText(ctx, message, duration).show();
            return;
        }
        try {
            View view = LayoutInflater.from(ctx).inflate(R.layout.toast_liquid_glass, null);
            TextView text = view.findViewById(R.id.glassToastText);
            ImageView icon = view.findViewById(R.id.glassToastIcon);
            text.setText(message);
            if (iconRes != 0) {
                icon.setImageResource(iconRes);
                icon.setVisibility(View.VISIBLE);
            } else {
                icon.setVisibility(View.GONE);
            }
            Toast toast = new Toast(ctx.getApplicationContext());
            toast.setView(view);
            toast.setDuration(duration);
            int bottomOffset = Math.round(32 * ctx.getResources().getDisplayMetrics().density);
            toast.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, bottomOffset);
            toast.show();
        } catch (RuntimeException e) {
            Toast.makeText(ctx, message, duration).show();
        }
    }
}
