# ARYA Signature Edition — Portable Setup & Device Adaptation Guide

CleanYourTV – **Arya Signature Edition** (`com.arya.tvhome`) is designed to install side-by-side on any compatible **Android TV / Google TV (API 26–34+)** without removing the stock launcher or repeating custom development.

## What Adapts Automatically on Every TV
Handled at runtime by [`DeviceProfile.java`](launcher/app/src/main/java/com/gathin/tvhome/DeviceProfile.java) and [`SystemSettings.java`](launcher/app/src/main/java/com/gathin/tvhome/SystemSettings.java):
- **Device & OS detection:** manufacturer, model, device code, Android version, API level, RAM, storage.
- **TV family classification:** `TCL`, `SONY`, `HISENSE`, `XIAOMI`, `PHILIPS`, `GOOGLE_TV`, `GENERIC_ANDROID_TV`.
- **Adaptive Control Center proportions:** calculates width proportionally (`30.4%` of screen width, clamped `264–320dp`, `~92.5%` height) matching the tvOS floating glass proportion across `720p`, `1080p`, `1440p`, and `4K`.
- **Hardware blur capability:** uses native `RenderEffect` / `FLAG_BLUR_BEHIND` on API 31+; gracefully falls back to a crisp translucent frosted scrim on API 26–30.
- **System Settings routing:** probes standard Android intents and vendor fallbacks (TCL, Xiaomi, Sony, Hisense, AOSP TV Settings). Missing routes report unavailable honestly instead of crashing.
- **Brightness & Standby honesty:** detects `Settings.System.canWrite(...)` and Accessibility standby readiness (`HomeKeyService`) dynamically; falls back safely to TV Picture Settings or display dimming when restricted by firmware.
- **First-run audit report:** automatically logs under tag `AryaDeviceProfile` and writes:
  `/sdcard/Android/data/com.arya.tvhome/files/device-audit.txt`

## Quick Install on Any New Android / Google TV
1. Enable **Developer Options → USB/Network Debugging** on the TV.
2. Run the reusable setup script from PowerShell:
   ```powershell
   .\tools\arya-setup.ps1 -TvAddress <TV_IP>:5555
   ```
   This script automatically:
   - Verifies ADB connectivity (`device`, not `unauthorized`).
   - Backs up the existing package list, system properties, display metrics, and current default Home launcher info to `backup/<model>-<timestamp>/`.
   - Installs `com.arya.tvhome` side-by-side (never uninstalling the existing launcher).
   - Optionally pushes a custom `config.json` and `wallpapers/` folder if supplied.
   - Binds `HomeKeyService` (required for native standby, Power menu dialog, and remote Settings key interception).
   - Launches Arya, pulls `device-audit.txt`, and prints any unsupported features.

## Remote Key Mapping (Per-TV)
- **Default portable fallback:** standard `KEYCODE_SETTINGS` (`176`).
- **Verified TCL `BT_RC833A_B4` profile:** `settings_key_keycodes: [83]` (Gear button).
- Never guess keycodes on a new TV — run a read-only `getevent -lt` + `logcat` capture and add only verified codes to `/sdcard/Android/data/com.arya.tvhome/files/config.json`.

## Safe Backup & Rollback
- **Never uninstall the stock launcher** before verifying Arya.
- **Rollback to original launcher:**
  1. Press **Home** and select the original launcher, or remove `com.arya.tvhome`:
     ```powershell
     adb -s <TV_IP>:5555 uninstall com.arya.tvhome
     ```
  2. If `HomeKeyService` was bound exclusively to Arya, clear it:
     ```powershell
     adb -s <TV_IP>:5555 shell settings delete secure enabled_accessibility_services
     ```

## Inspecting the Device Compatibility Audit
Either open **Control Center → Settings → System Info** on the TV, or pull it via ADB:
```powershell
adb -s <TV_IP>:5555 shell cat /sdcard/Android/data/com.arya.tvhome/files/device-audit.txt
```
