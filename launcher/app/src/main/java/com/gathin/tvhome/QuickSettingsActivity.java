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
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Apple tvOS Liquid Glass right-edge Control Center (Arya Signature Edition).
 * Matches the reference layout language with top-center clock, MADE BY ARYA header/footer,
 * 4 circular connectivity buttons, sleek capsule rows, white Liquid Glass sliders with circular
 * thumbs, and dual Power / Settings pills. Every control triggers a genuine Android/TCL action.
 */
public final class QuickSettingsActivity extends Activity {

    private static final int COLOR_DARK = 0xFF11141B;
    private static final int COLOR_DARK_SUB = 0xB811141B;
    private static final int COLOR_WHITE = 0xFFFFFFFF;
    private static final int COLOR_SUB = 0xB3FFFFFF;
    private static final int COLOR_ACTIVE_BLUE = 0xFF0A84FF;

    private AudioManager audio;
    private SeekBar volumeBar;
    private TextView volumeValue;
    private ImageView volumeIcon;
    private SeekBar brightnessBar;
    private TextView brightnessValue;
    private ImageView brightnessIcon;
    private TextView sleepStatusView;
    private View panel;
    private AlertDialog openDialog;
    private boolean closing;
    private boolean wifiConnected;
    private boolean btOn;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Ensure IDENTICAL Liquid Glass blur whether launched from on-screen Settings pill or remote Gear key!
        MainActivity.setBackdropBlurred(true);
        GlassBackdrop.applyWindowBlur(this);
        setContentView(R.layout.activity_quick_settings);
        panel = findViewById(R.id.panel);
        // Adapt panel width & margins proportionally to ANY TV screen size/DPI (reference: 30.4% width).
        DisplayMetrics dm = getResources().getDisplayMetrics();
        FrameLayout.LayoutParams pos = (FrameLayout.LayoutParams) panel.getLayoutParams();
        pos.width = DeviceProfile.controlCenterWidthPx(dm.widthPixels, dm.density);
        int sideMargin = DeviceProfile.controlCenterSideMarginPx(dm.widthPixels, dm.density);
        int vertMargin = DeviceProfile.controlCenterVertMarginPx(dm.heightPixels, dm.density);
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            pos.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            pos.setMarginEnd(0);
            pos.setMargins(sideMargin, vertMargin, 0, vertMargin);
        } else {
            pos.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            pos.setMargins(0, vertMargin, sideMargin, vertMargin);
        }
        panel.setLayoutParams(pos);

        findViewById(R.id.scrim).setOnClickListener(v -> closeSmoothly());

        Config cfg = Config.load(this);
        ClockFormat.apply(getWindow().getDecorView(), cfg.clockFormat);

        TextView brand = findViewById(R.id.ccBrand);
        TextView footer = findViewById(R.id.ccFooter);
        boolean showBrand = AryaTheme.showBrand(this);
        brand.setText(AryaTheme.brandText(this));
        brand.setVisibility(showBrand ? View.VISIBLE : View.GONE);
        if (footer != null) footer.setVisibility(showBrand ? View.VISIBLE : View.GONE);

        // 4 Circular Connectivity Buttons
        View tileWifi = findViewById(R.id.tileWifi);
        ImageView tileWifiIcon = findViewById(R.id.tileWifiIcon);
        View tileInputs = findViewById(R.id.tileInputs);
        ImageView tileInputsIcon = findViewById(R.id.tileInputsIcon);
        View tileBt = findViewById(R.id.tileBluetooth);
        ImageView tileBtIcon = findViewById(R.id.tileBtIcon);
        View tileAmbient = findViewById(R.id.tileAmbient);
        ImageView tileAmbientIcon = findViewById(R.id.tileAmbientIcon);

        updateNetworkTile(tileWifi, tileWifiIcon);
        updateBluetoothTile(tileBt, tileBtIcon);

        bindCircleFocus(tileWifi, tileWifiIcon, () -> wifiConnected);
        bindCircleFocus(tileInputs, tileInputsIcon, () -> false);
        bindCircleFocus(tileBt, tileBtIcon, () -> btOn);
        bindCircleFocus(tileAmbient, tileAmbientIcon, () -> false);

        tileWifi.setOnClickListener(v -> launchAndClose(SystemSettings.intent(this, Settings.ACTION_WIFI_SETTINGS)));
        tileInputs.setOnClickListener(v -> launchAndClose(
                new Intent(this, MainActivity.class).setAction(MainActivity.ACTION_VIEW_INPUTS)));
        tileBt.setOnClickListener(v -> {
            Intent bt = SystemSettings.bluetoothIntent(this);
            if (bt != null) launchAndClose(bt);
            else GlassToast.show(this, R.string.not_available);
        });
        tileAmbient.setOnClickListener(v -> launchAndClose(new Intent(this, ClockActivity.class)));

        // 4 Capsule Action Rows (including dedicated Customize button)
        View tileSound = findViewById(R.id.tileSound);
        View tilePicture = findViewById(R.id.tilePicture);
        View tileSleep = findViewById(R.id.tileSleep);
        View tileCustomize = findViewById(R.id.tileCustomize);
        sleepStatusView = findViewById(R.id.tileSleepStatus);
        sleepStatusView.setText(SleepManager.formatRemaining(this));

        bindCapsuleFocus(tileSound, findViewById(R.id.tileSoundIcon),
                findViewById(R.id.tileSoundLabel), findViewById(R.id.tileSoundSub),
                findViewById(R.id.tileSoundChevron));
        bindCapsuleFocus(tilePicture, findViewById(R.id.tilePictureIcon),
                findViewById(R.id.tilePictureLabel), findViewById(R.id.tilePictureSub),
                findViewById(R.id.tilePictureChevron));
        bindCapsuleFocus(tileSleep, findViewById(R.id.tileSleepIcon),
                findViewById(R.id.tileSleepLabel), sleepStatusView,
                findViewById(R.id.tileSleepChevron));
        bindCapsuleFocus(tileCustomize, findViewById(R.id.tileCustomizeIcon),
                findViewById(R.id.tileCustomizeLabel), findViewById(R.id.tileCustomizeSub),
                findViewById(R.id.tileCustomizeChevron));

        tileSound.setOnClickListener(v -> launchAndClose(SystemSettings.soundIntent(this)));
        tilePicture.setOnClickListener(v -> launchAndClose(SystemSettings.displayIntent(this)));
        tileSleep.setOnClickListener(v -> showSleepTimerDialog());
        tileCustomize.setOnClickListener(v -> launchAndClose(
                new Intent(this, MainActivity.class).setAction(MainActivity.ACTION_LAUNCHER_SETTINGS)));

        // Volume Slider (real AudioManager control)
        audio = getSystemService(AudioManager.class);
        View cardVolume = findViewById(R.id.cardVolume);
        volumeBar = findViewById(R.id.ccVolumeBar);
        volumeValue = findViewById(R.id.ccVolumeValue);
        volumeIcon = findViewById(R.id.ccVolumeIcon);
        bindSliderFocus(cardVolume, volumeIcon, volumeValue);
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

        // Brightness Slider (reads real system value; honestly opens TCL Picture Settings if write restricted)
        View cardBrightness = findViewById(R.id.cardBrightness);
        brightnessBar = findViewById(R.id.ccBrightnessBar);
        brightnessValue = findViewById(R.id.ccBrightnessValue);
        brightnessIcon = findViewById(R.id.ccBrightnessIcon);
        bindSliderFocus(cardBrightness, brightnessIcon, brightnessValue);
        updateBrightnessCard();

        cardBrightness.setOnClickListener(v -> launchAndClose(SystemSettings.displayIntent(this)));
        cardBrightness.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                if (canWriteSystemSettings()) {
                    stepSystemBrightness(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? 13 : -13);
                } else {
                    GlassToast.show(this, R.string.quick_brightness_hint);
                    launchAndClose(SystemSettings.displayIntent(this));
                }
                return true;
            }
            return false;
        });

        // Bottom Dual Pills: Power & Settings
        View btnPower = findViewById(R.id.btnPower);
        View btnSettings = findViewById(R.id.btnSettingsCC);
        bindPillFocus(btnPower, findViewById(R.id.btnPowerIcon), findViewById(R.id.btnPowerText));
        bindPillFocus(btnSettings, findViewById(R.id.btnSettingsCCIcon), findViewById(R.id.btnSettingsCCText));

        btnPower.setOnClickListener(v -> triggerPowerAction());
        btnSettings.setOnClickListener(v -> showSettingsMenuDialog());

        // Smooth right-edge slide-in & fade animation
        float shift = 68f * getResources().getDisplayMetrics().density;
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

    private void bindCircleFocus(View circle, ImageView icon, java.util.function.BooleanSupplier isActive) {
        circle.setOnFocusChangeListener((v, hasFocus) -> {
            v.animate().scaleX(hasFocus ? 1.09f : 1f).scaleY(hasFocus ? 1.09f : 1f).setDuration(140).start();
            applyCircleTint(icon, hasFocus, isActive.getAsBoolean());
        });
        applyCircleTint(icon, circle.hasFocus(), isActive.getAsBoolean());
    }

    private void applyCircleTint(ImageView icon, boolean focused, boolean active) {
        if (icon == null) return;
        int color = active ? COLOR_ACTIVE_BLUE : (focused ? COLOR_DARK : COLOR_WHITE);
        icon.setImageTintList(ColorStateList.valueOf(color));
    }

    private void bindCapsuleFocus(View row, ImageView icon, TextView title, TextView sub, ImageView chevron) {
        row.setOnFocusChangeListener((v, hasFocus) -> {
            v.animate().scaleX(hasFocus ? 1.02f : 1f).scaleY(hasFocus ? 1.02f : 1f).setDuration(120).start();
            applyCapsuleColors(hasFocus, icon, title, sub, chevron);
        });
        applyCapsuleColors(row.hasFocus(), icon, title, sub, chevron);
    }

    private void applyCapsuleColors(boolean focused, ImageView icon, TextView title, TextView sub, ImageView chevron) {
        int primary = focused ? COLOR_DARK : COLOR_WHITE;
        int secondary = focused ? COLOR_DARK_SUB : COLOR_SUB;
        if (icon != null) icon.setImageTintList(ColorStateList.valueOf(primary));
        if (title != null) title.setTextColor(primary);
        if (sub != null) sub.setTextColor(secondary);
        if (chevron != null) chevron.setImageTintList(ColorStateList.valueOf(secondary));
    }

    private void bindSliderFocus(View row, ImageView icon, TextView value) {
        row.setOnFocusChangeListener((v, hasFocus) -> {
            v.animate().scaleX(hasFocus ? 1.02f : 1f).scaleY(hasFocus ? 1.02f : 1f).setDuration(120).start();
            int c = hasFocus ? COLOR_DARK : COLOR_WHITE;
            if (icon != null) icon.setImageTintList(ColorStateList.valueOf(c));
            if (value != null) value.setTextColor(hasFocus ? COLOR_DARK : COLOR_SUB);
        });
        int c = row.hasFocus() ? COLOR_DARK : COLOR_WHITE;
        if (icon != null) icon.setImageTintList(ColorStateList.valueOf(c));
        if (value != null) value.setTextColor(row.hasFocus() ? COLOR_DARK : COLOR_SUB);
    }

    private void bindPillFocus(View pill, ImageView icon, TextView text) {
        pill.setOnFocusChangeListener((v, hasFocus) -> {
            v.animate().scaleX(hasFocus ? 1.04f : 1f).scaleY(hasFocus ? 1.04f : 1f).setDuration(120).start();
            int c = hasFocus ? COLOR_DARK : COLOR_WHITE;
            if (icon != null) icon.setImageTintList(ColorStateList.valueOf(c));
            if (text != null) text.setTextColor(c);
        });
        int c = pill.hasFocus() ? COLOR_DARK : COLOR_WHITE;
        if (icon != null) icon.setImageTintList(ColorStateList.valueOf(c));
        if (text != null) text.setTextColor(c);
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
        MainActivity.setBackdropBlurred(false);
        if (!closing) {
            finish();
            overridePendingTransition(0, android.R.anim.fade_out);
        }
    }

    @Override
    protected void onDestroy() {
        MainActivity.setBackdropBlurred(false);
        if (openDialog != null) {
            openDialog.dismiss();
            openDialog = null;
        }
        super.onDestroy();
    }

    private void closeSmoothly() {
        if (closing) return;
        closing = true;
        MainActivity.setBackdropBlurred(false);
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

    private void triggerPowerAction() {
        if (HomeKeyService.running != null) {
            closeSmoothly();
            HomeKeyService.openPowerMenu();
        } else {
            // Honest fallback when Accessibility helper isn't bound: open native TV Settings.
            launchAndClose(SystemSettings.intent(this, Settings.ACTION_SETTINGS));
        }
    }

    private void showSettingsMenuDialog() {
        String[] items = {
                getString(R.string.launcher_settings),
                getString(R.string.quick_system_info),
                getString(R.string.quick_apps),
                getString(R.string.tv_settings)
        };
        openDialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.settings)
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        launchAndClose(new Intent(this, MainActivity.class)
                                .setAction(MainActivity.ACTION_LAUNCHER_SETTINGS));
                    } else if (which == 1) {
                        showSystemInfoDialog();
                    } else if (which == 2) {
                        launchAndClose(SystemSettings.intent(this, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
                    } else {
                        launchAndClose(SystemSettings.intent(this, Settings.ACTION_SETTINGS));
                    }
                })
                .setOnDismissListener(d -> openDialog = null)
                .show();
    }

    private boolean canWriteSystemSettings() {
        return DeviceProfile.canWriteSystemSettings(this);
    }

    private void stepSystemBrightness(int delta) {
        try {
            int cur = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 102);
            int next = Math.max(10, Math.min(255, cur + delta));
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, next);
            updateBrightnessCard();
        } catch (SecurityException ignored) {
            launchAndClose(SystemSettings.displayIntent(this));
        }
    }

    private void updateBrightnessCard() {
        if (brightnessBar == null || brightnessValue == null) return;
        int cur = 102;
        try {
            cur = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 102);
        } catch (RuntimeException ignored) {}
        int pct = Math.max(0, Math.min(100, Math.round(cur * 100f / 255f)));
        brightnessBar.setProgress(pct);
        brightnessValue.setText(canWriteSystemSettings() ? (pct + "%") : "TV ›");
    }

    private void updateVolumeCard() {
        if (audio == null || volumeBar == null) return;
        int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean muted = audio.isStreamMute(AudioManager.STREAM_MUSIC) || cur == 0;
        int pct = Math.round(cur * 100f / max);
        volumeBar.setProgress(muted ? 0 : pct);
        volumeValue.setText(muted ? "0%" : pct + "%");
        volumeIcon.setImageResource(muted ? R.drawable.ic_volume_mute : R.drawable.ic_volume);
    }

    @SuppressWarnings("deprecation")
    private void updateNetworkTile(View tileWifi, ImageView icon) {
        TextView status = findViewById(R.id.tileWifiStatus);
        wifiConnected = false;
        try {
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            Network active = cm != null ? cm.getActiveNetwork() : null;
            NetworkCapabilities caps = active != null ? cm.getNetworkCapabilities(active) : null;
            if (caps == null) {
                status.setText(R.string.offline);
                tileWifi.setSelected(false);
                return;
            }
            wifiConnected = true;
            tileWifi.setSelected(true);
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
    private void updateBluetoothTile(View tileBt, ImageView icon) {
        TextView status = findViewById(R.id.tileBtStatus);
        btOn = false;
        Intent btIntent = SystemSettings.bluetoothIntent(this);
        if (btIntent == null) {
            status.setText(R.string.not_available);
            tileBt.setAlpha(0.55f);
            tileBt.setSelected(false);
            return;
        }
        tileBt.setAlpha(1f);
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                status.setText(R.string.quick_bluetooth);
            } else {
                btOn = adapter.isEnabled();
                tileBt.setSelected(btOn);
                status.setText(btOn ? R.string.quick_bluetooth_on : R.string.quick_bluetooth_off);
            }
        } catch (SecurityException ignored) {
            status.setText(R.string.quick_bluetooth);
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

        String body = DeviceProfile.buildCompatibilityReport(this) + "\n"
                + getString(R.string.sysinfo_ram) + ": " + ram + "\n"
                + getString(R.string.sysinfo_storage) + ": " + storage;

        openDialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.device_audit_title)
                .setMessage(body)
                .setPositiveButton(R.string.close, null)
                .setOnDismissListener(d -> openDialog = null)
                .show();
    }
}
