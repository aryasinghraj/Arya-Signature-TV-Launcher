package com.gathin.tvhome;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Redesigned full-height Apple tvOS 26 Liquid Glass right-edge Control Center (Arya Signature Edition).
 * Every tile executes a genuine Android/TCL system action — zero fake controls.
 */
public final class QuickSettingsActivity extends Activity {

    private AudioManager audio;
    private ProgressBar volumeBar;
    private TextView volumeValue;
    private ImageView volumeIcon;
    private TextView sleepStatusView;
    private View panel;
    private AlertDialog openDialog;
    private boolean closing;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        GlassBackdrop.applyWindowBlur(this);
        setContentView(R.layout.activity_quick_settings);
        panel = findViewById(R.id.panel);
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            FrameLayout.LayoutParams pos = (FrameLayout.LayoutParams) panel.getLayoutParams();
            pos.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            int inset = pos.getMarginEnd();
            pos.setMarginEnd(0);
            pos.setMargins(inset, pos.topMargin, 0, pos.bottomMargin);
            panel.setLayoutParams(pos);
        }

        findViewById(R.id.scrim).setOnClickListener(v -> closeSmoothly());

        Config cfg = Config.load(this);
        ClockFormat.apply(getWindow().getDecorView(), cfg.clockFormat);

        TextView brand = findViewById(R.id.ccBrand);
        brand.setText(AryaTheme.brandText(this));
        brand.setVisibility(AryaTheme.showBrand(this) ? View.VISIBLE : View.GONE);

        // Hero 2x2 tiles
        View tileWifi = findViewById(R.id.tileWifi);
        View tileBt = findViewById(R.id.tileBluetooth);
        View tilePicture = findViewById(R.id.tilePicture);
        View tileSound = findViewById(R.id.tileSound);

        updateNetworkTile();
        updateBluetoothTile(tileBt);

        tileWifi.setOnClickListener(v -> launchAndClose(SystemSettings.intent(this, Settings.ACTION_WIFI_SETTINGS)));
        tileBt.setOnClickListener(v -> {
            Intent bt = SystemSettings.bluetoothIntent(this);
            if (bt != null) launchAndClose(bt);
            else GlassToast.show(this, R.string.not_available);
        });
        tilePicture.setOnClickListener(v -> launchAndClose(SystemSettings.displayIntent(this)));
        tileSound.setOnClickListener(v -> launchAndClose(SystemSettings.soundIntent(this)));

        // Wide Volume capsule slider
        audio = getSystemService(AudioManager.class);
        View cardVolume = findViewById(R.id.cardVolume);
        volumeBar = findViewById(R.id.ccVolumeBar);
        volumeValue = findViewById(R.id.ccVolumeValue);
        volumeIcon = findViewById(R.id.ccVolumeIcon);
        volumeBar.setProgressTintList(ColorStateList.valueOf(AryaTheme.uiAccentColor(this)));
        updateVolumeCard();

        cardVolume.setOnClickListener(v -> {
            if (audio != null) {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0);
                updateVolumeCard();
            }
        });
        cardVolume.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN || audio == null) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0);
                updateVolumeCard();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0);
                updateVolumeCard();
                return true;
            }
            return false;
        });

        // Secondary 2x2 action tiles
        sleepStatusView = findViewById(R.id.tileSleepStatus);
        sleepStatusView.setText(SleepManager.formatRemaining(this));
        findViewById(R.id.tileSleep).setOnClickListener(v -> showSleepTimerDialog());
        findViewById(R.id.tileAmbient).setOnClickListener(v -> launchAndClose(new Intent(this, ClockActivity.class)));
        findViewById(R.id.tileBrightness).setOnClickListener(v -> launchAndClose(SystemSettings.displayIntent(this)));
        findViewById(R.id.tileApps).setOnClickListener(v -> launchAndClose(
                SystemSettings.intent(this, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)));

        // Bottom utility glass chips
        findViewById(R.id.chipCustomize).setOnClickListener(v -> launchAndClose(
                new Intent(this, MainActivity.class).setAction(MainActivity.ACTION_LAUNCHER_SETTINGS)));
        findViewById(R.id.chipSysInfo).setOnClickListener(v -> showSystemInfoDialog());
        findViewById(R.id.chipTvSettings).setOnClickListener(v -> launchAndClose(
                SystemSettings.intent(this, Settings.ACTION_SETTINGS)));

        // Smooth Apple tvOS right-edge drawer slide-in & fade
        float shift = 72f * getResources().getDisplayMetrics().density;
        panel.setAlpha(0f);
        panel.setTranslationX(getResources().getBoolean(R.bool.rtl_menu_bar) ? -shift : shift);
        panel.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(240)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .start();

        tileWifi.requestFocus();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        closeSmoothly();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        closeSmoothly();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_SETTINGS && event.getAction() == KeyEvent.ACTION_UP) {
            closeSmoothly();
            return true;
        }
        if ((event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP
                || event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN
                || event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_MUTE)
                && event.getAction() == KeyEvent.ACTION_DOWN) {
            panel.postDelayed(this::updateVolumeCard, 50);
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onPause() {
        super.onPause();
        if (openDialog != null && openDialog.isShowing()) return;
        if (!closing) {
            finish();
            overridePendingTransition(0, android.R.anim.fade_out);
        }
    }

    @Override
    protected void onDestroy() {
        if (openDialog != null) {
            openDialog.dismiss();
            openDialog = null;
        }
        super.onDestroy();
    }

    private void closeSmoothly() {
        if (closing) return;
        closing = true;
        float shift = 60f * getResources().getDisplayMetrics().density;
        panel.animate()
                .alpha(0f)
                .translationX(getResources().getBoolean(R.bool.rtl_menu_bar) ? -shift : shift)
                .setDuration(160)
                .withEndAction(() -> {
                    finish();
                    overridePendingTransition(0, 0);
                })
                .start();
    }

    private void launchAndClose(Intent target) {
        try {
            startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException | SecurityException e) {
            GlassToast.show(this, R.string.not_available);
        }
        closeSmoothly();
    }

    private void updateVolumeCard() {
        if (audio == null || volumeBar == null) return;
        int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean muted = audio.isStreamMute(AudioManager.STREAM_MUSIC) || cur == 0;
        int pct = Math.round(cur * 100f / max);
        volumeBar.setProgress(muted ? 0 : pct);
        volumeValue.setText(muted ? getString(R.string.quick_muted) : pct + "%");
        volumeIcon.setImageResource(muted ? R.drawable.ic_volume_mute : R.drawable.ic_volume);
    }

    @SuppressWarnings("deprecation")
    private void updateNetworkTile() {
        TextView status = findViewById(R.id.tileWifiStatus);
        ImageView icon = findViewById(R.id.tileWifiIcon);
        try {
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            Network active = cm != null ? cm.getActiveNetwork() : null;
            NetworkCapabilities caps = active != null ? cm.getNetworkCapabilities(active) : null;
            if (caps == null) {
                status.setText(R.string.offline);
                return;
            }
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                icon.setImageResource(R.drawable.ic_ethernet);
                status.setText(R.string.ethernet);
                return;
            }
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                WifiManager wm = getApplicationContext().getSystemService(WifiManager.class);
                WifiInfo info = wm != null ? wm.getConnectionInfo() : null;
                String ssid = info != null ? info.getSSID() : null;
                if (ssid != null && ssid.startsWith("\"") && ssid.endsWith("\"") && ssid.length() > 2) {
                    ssid = ssid.substring(1, ssid.length() - 1);
                }
                status.setText(ssid != null && !ssid.isEmpty() && !"<unknown ssid>".equalsIgnoreCase(ssid)
                        ? ssid : getString(R.string.connected));
                return;
            }
            status.setText(R.string.connected);
        } catch (RuntimeException ignored) {
            status.setText(R.string.wifi);
        }
    }

    @SuppressWarnings("deprecation")
    private void updateBluetoothTile(View tileBt) {
        TextView status = findViewById(R.id.tileBtStatus);
        Intent btIntent = SystemSettings.bluetoothIntent(this);
        if (btIntent == null) {
            status.setText(R.string.not_available);
            tileBt.setAlpha(0.55f);
            return;
        }
        tileBt.setAlpha(1f);
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                status.setText(R.string.manage_devices);
            } else {
                status.setText(adapter.isEnabled() ? R.string.quick_bluetooth_on : R.string.quick_bluetooth_off);
            }
        } catch (SecurityException ignored) {
            // Android 12+ restricts reading adapter state without BLUETOOTH_CONNECT; opening native screen works directly.
            status.setText(R.string.manage_devices);
        }
    }

    private void showSleepTimerDialog() {
        String[] labels = new String[SleepManager.OPTIONS_MINUTES.length];
        for (int i = 0; i < labels.length; i++) {
            int m = SleepManager.OPTIONS_MINUTES[i];
            labels[i] = m == 0 ? getString(R.string.off) : m + " min";
        }
        openDialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.quick_sleep_timer)
                .setItems(labels, (d, which) -> {
                    int minutes = SleepManager.OPTIONS_MINUTES[which];
                    SleepManager.setMinutes(this, minutes);
                    if (sleepStatusView != null) {
                        sleepStatusView.setText(SleepManager.formatRemaining(this));
                    }
                    if (minutes == 0) {
                        GlassToast.show(this, R.string.quick_sleep_cancelled);
                    } else {
                        GlassToast.show(this, getString(R.string.quick_sleep_set, minutes + " min"),
                                R.drawable.ic_sleep, Toast.LENGTH_SHORT);
                    }
                })
                .setOnDismissListener(d -> openDialog = null)
                .show();
    }

    private void showSystemInfoDialog() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        ActivityManager am = getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        String ram = "—";
        if (am != null) {
            am.getMemoryInfo(mi);
            long usedMb = (mi.totalMem - mi.availMem) / (1024L * 1024L);
            long totalMb = mi.totalMem / (1024L * 1024L);
            ram = usedMb + " / " + totalMb + " MB";
        }
        String storage = "—";
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            double freeGb = sf.getAvailableBytes() / (1024.0 * 1024.0 * 1024.0);
            double totalGb = sf.getTotalBytes() / (1024.0 * 1024.0 * 1024.0);
            storage = String.format(java.util.Locale.US, "%.1f / %.1f GB free", freeGb, totalGb);
        } catch (RuntimeException ignored) {}

        String body = getString(R.string.sysinfo_model) + ": " + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + getString(R.string.sysinfo_android) + ": " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                + getString(R.string.sysinfo_resolution) + ": " + dm.widthPixels + " × " + dm.heightPixels + "\n"
                + getString(R.string.sysinfo_ram) + ": " + ram + "\n"
                + getString(R.string.sysinfo_storage) + ": " + storage + "\n"
                + getString(R.string.sysinfo_blur) + ": " + getString(
                        GlassBackdrop.supportsHardwareBlur() ? R.string.sysinfo_blur_hw : R.string.sysinfo_blur_fallback) + "\n"
                + getString(R.string.sysinfo_standby) + ": " + getString(
                        IdlePowerManager.canTriggerNativeStandby() ? R.string.standby_native : R.string.standby_dim_fallback);

        openDialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.sysinfo_title)
                .setMessage(body)
                .setPositiveButton(R.string.close, null)
                .setOnDismissListener(d -> openDialog = null)
                .show();
    }
}
