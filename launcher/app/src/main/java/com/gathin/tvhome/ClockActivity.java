package com.gathin.tvhome;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Always-On Ambient Display & Deep-Idle Sleep Activity (Arya Signature Edition).
 *
 * State flow:
 *   Active -> Idle (default 5 min) -> Ambient Display (this screen)
 *   Ambient Display -> Deep Idle Sleep (default +10 min, configurable) via IdlePowerManager
 *   Any remote button -> Wake & restore previous Home screen + focus without restarting launcher.
 */
public class ClockActivity extends Activity {
    private static final long CHECK_INTERVAL_MS = 60_000L;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    private ClockScene scene;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long deepIdleMs;
    private boolean sleepSent;

    private final Runnable enterDeepIdle = new Runnable() {
        @Override
        public void run() {
            if (sleepSent) return;
            if (IdlePowerManager.shouldSuppressIdle(ClockActivity.this)) {
                handler.postDelayed(this, CHECK_INTERVAL_MS);
                return;
            }
            sleepSent = true;
            IdlePowerManager.enterSleep(ClockActivity.this);
        }
    };

    private final Runnable checkSleepTimer = new Runnable() {
        @Override
        public void run() {
            if (SleepManager.isExpired(ClockActivity.this)) {
                SleepManager.clear(ClockActivity.this);
                if (!sleepSent) {
                    sleepSent = true;
                    IdlePowerManager.enterSleep(ClockActivity.this);
                }
                return;
            }
            handler.postDelayed(this, CHECK_INTERVAL_MS);
        }
    };

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Keep screen on softly only until Deep-Idle Sleep fires.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.dream_clock);
        ClockFormat.apply(getWindow().getDecorView(), Config.load(this).clockFormat);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE);
        scene = new ClockScene(getWindow().getDecorView());
        scene.useHomeWallpaper(this);
        deepIdleMs = AryaTheme.sleepTimeoutMinutes(this) * 60_000L;
    }

    @Override
    protected void onResume() {
        super.onResume();
        sleepSent = false;
        IdlePowerManager.restoreWindowBrightness(this);
        scene.start();
        handler.removeCallbacks(enterDeepIdle);
        handler.removeCallbacks(checkSleepTimer);
        if (deepIdleMs > 0) handler.postDelayed(enterDeepIdle, deepIdleMs);
        handler.postDelayed(checkSleepTimer, CHECK_INTERVAL_MS);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(enterDeepIdle);
        handler.removeCallbacks(checkSleepTimer);
        scene.stop();
        super.onPause();
        finish();
    }

    private void wake() {
        handler.removeCallbacks(enterDeepIdle);
        handler.removeCallbacks(checkSleepTimer);
        IdlePowerManager.restoreWindowBrightness(this);
        finish();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // Consume the waking key so it never activates a tile underneath.
        if (event.getAction() == KeyEvent.ACTION_UP) wake();
        return true;
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        wake();
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
