# AI_AGENT_GUIDE.md — CleanYourTV: Arya Signature Edition

Comprehensive technical reference for any AI coding agent or developer inspecting, configuring, building, testing, and deploying **Arya Signature Edition** (`com.arya.tvhome`) to an Android TV / Google TV.

> **Upstream Lineage:** Forked from [Gathin23/CleanYourTV](https://github.com/Gathin23/cleanyourtv) (MIT License, Copyright (c) 2026 Gathin). Typeface: Outfit (`launcher/app/src/main/res/font/outfit.ttf`, SIL Open Font License 1.1, see `launcher/FONT-LICENSE-OFL.txt`).  
> **Project Identity & Branding:** `ARYA SIGNATURE EDITION` · `MADE BY ARYA` · `DESIGNED BY ARYA · TV OS`.  
> **Package ID:** `com.arya.tvhome` (side-by-side install; preserves original `com.gathin.tvhome` untouched).

---

## 1. What This Project Does
An Apple tvOS / Liquid Glass-inspired Android TV & Google TV launcher providing:
- Minimal **Home Screen** with NO `Home / Apps / Library / Search` top tabs, subtle top-left `HOME` dot indicator, centered double-rim **frosted Liquid Glass clock capsule** (`Clock`, `Date`, `MADE BY ARYA`), compact top-right action pills (`Inputs`, `Wi-Fi`, `Settings`), and an **ultra-translucent Liquid Glass 4-tile dock** with pagination dots and down chevron.
- **Compact floating Liquid Glass Control Center** (`QuickSettingsActivity`) sized proportionally at **`30.4%` of screen width** (`292dp` on `1920×1080 @ 320dpi`, clamped `264–320dp`), featuring top-center live clock, `MADE BY ARYA`, 4 circular connectivity buttons (`Wi-Fi`, `Inputs`, real native `Bluetooth`, `Ambient`), 4 capsule action rows (`Audio & Sound`, `Display & Picture`, `Sleep timer`, **`Customize`**), 2 white sliders w/ circular white thumb knobs (`Volume` real `AudioManager`, `Brightness` honest hardware readout / Picture Settings route), `Power` & `Settings` pills, and centered `DESIGNED BY ARYA · TV OS` footer.
- **Always-On Ambient Display (AOD)** (`ClockActivity` / `ClockDream` / `ClockScene`): mathematically dead-center, steady `alpha = 1f` (no drifting, fading, flickering, or resampling blur), imperceptible `±2px` silent integer-pixel burn-in ring every 3 minutes, optional wallpaper/weather/branding, plus configurable Deep-Idle TV sleep (`IdlePowerManager`).
- **Optional iOS/tvOS Wallpaper Depth Effect** (`DepthEffect.java`): row-by-row sky-gradient mask that places clean mountain/horizon silhouettes subtly over the lower edge of centered clocks and gracefully hides itself (`View.GONE`) on busy/portrait/halo wallpapers.
- **Portable Device Adaptation** (`DeviceProfile.java`): auto-detects manufacturer/model/family, Android/API level, resolution/DPI, adaptive panel width, hardware blur (`API 31+`), Bluetooth/Wi-Fi hardware & Settings routes, direct brightness write permission, and standby readiness. Writes `/sdcard/Android/data/com.arya.tvhome/files/device-audit.txt` on first run.
- **Bundled Default Wallpaper** (`launcher/app/src/main/assets/default_wallpaper.jpg`, exact `2000×1125` `16:9` Lord Krishna cosmic image, `255,756` bytes), extracted once on fresh installs without overwriting user picks.

---

## 2. Repository Structure
```text
.
├── START_HERE.md                       # Concise AI-agent entrypoint & 13-step workflow
├── AI_AGENT_GUIDE.md                   # This complete technical guide
├── PORTABILITY_GUIDE.md                # Multi-TV install, rollback, & adaptation notes
├── README_ARYA.md                      # Arya Signature Edition overview & setup
├── device_profiles.json                # Machine-readable TV profiles + generic template
├── LICENSE                             # MIT (upstream Gathin23/CleanYourTV)
├── launcher/
│   ├── FONT-LICENSE-OFL.txt            # SIL OFL 1.1 for Outfit typeface
│   ├── gradlew / gradlew.bat           # Gradle 8.9 wrapper
│   └── app/
│       ├── build.gradle                # AGP config (compileSdk 34, buildToolsVersion 36.0.0, minSdk 26)
│       └── src/
│           ├── main/
│           │   ├── AndroidManifest.xml # Queries for TV Settings & ACCESSORIES_CONNECTED_DEVICES
│           │   ├── assets/default_wallpaper.jpg   # Bundled default wallpaper (extracted once)
│           │   ├── java/com/gathin/tvhome/        # Launcher Java sources
│           │   └── res/                # Layouts, drawables, fonts, strings, themes
│           └── test/java/com/gathin/tvhome/       # JVM JUnit 4 unit tests (55 suites, 393 tests)
├── themes/arya-signature/
│   ├── config.json                     # Reference TCL G10 theme configuration
│   └── wallpapers/                     # Optional wallpapers (Krishna cosmic, mountain depth demo)
└── tools/
    ├── arya-manage.ps1                 # Unified one-command lifecycle script (Windows PowerShell)
    └── arya-setup.ps1                  # Legacy quick setup wrapper
```

---

## 3. Feature → Source Code Map
| Feature | Key File(s) | Notes |
|---|---|---|
| Home Screen UI & layout | `res/layout/activity_main.xml`, `MainActivity.java` | No top tabs; centered glass clock capsule; top-left `HOME` dot; `depthOverlay` behind pills/dock |
| Bundled default wallpaper | `DefaultWallpaper.java`, `assets/default_wallpaper.jpg` | Extracts once to `files/wallpaper.jpg` if missing; never overwrites user picks |
| Wallpaper playback & dim | `WallpaperPlayer.java`, `WallpaperRotation.java`, `Config.java` | Exposes `DisplayListener` so `DepthEffect` tracks active image & `wallpaper_dim` |
| Translucent Liquid Glass dock | `DockDecoration.java` | Vertical frosted sheen (`0x2EFFFFFF` → `0x0E0E131D` → `0x1AFFFFFF`), luminous rim, top specular line, pagination dots & chevron |
| Neutral focus / no color bleed | `MainActivity.java`, `AryaTheme.java`, `GlassView.java` | `ambientGlow = false`, `appGlow = false`; wallpaper never changes color per focused app |
| Control Center UI & logic | `res/layout/activity_quick_settings.xml`, `QuickSettingsActivity.java` | Adaptive `30.4%` width (`292dp` on 1080p@320dpi), 4 circular buttons, 4 capsule rows incl. `Customize`, 2 white sliders w/ circular thumbs, `Power` & `Settings` pills |
| Unified Control Center blur | `GlassBackdrop.java`, `MainActivity.setBackdropBlurred()`, `HomeKeyService.java`, `QuickSettingsActivity.java` | `RenderEffect` blur applied consistently from on-screen `Settings` pill, `HomeKeyService` remote Gear key, `MainActivity.handleSettingsKey`, and `QuickSettingsActivity.onCreate()` |
| Customization screen | `LauncherSettingsActivity.java`, `res/layout/activity_launcher_settings.xml` | Layout, dock opacity, accent presets, wallpaper picker, depth toggle, greeting/clock/brand toggles, Ambient & sleep timeouts |
| Always-On Display (AOD) | `ClockActivity.java`, `ClockDream.java`, `ClockScene.java`, `res/layout/dream_clock.xml` | Centered `layout_gravity="center"`, steady `alpha=1f`, silent `±2px` integer ring every 3 min |
| Deep-Idle Sleep & Media guard | `IdlePowerManager.java`, `SleepManager.java` | Suppresses idle/sleep during `AudioManager.isMusicActive()`; uses `GLOBAL_ACTION_LOCK_SCREEN` when Accessibility is bound, else dim fallback |
| Depth Effect | `DepthEffect.java`, `DepthEffectTest.java` | `960×540` off-thread center-crop mask; outer-sky row-by-row gradient reference; smoothstep alpha; matching `wallpaper_dim` |
| Native Settings & Bluetooth | `SystemSettings.java`, `AndroidManifest.xml` `<queries>` | Probes `com.android.tv.settings.ACCESSORIES_CONNECTED_DEVICES` first, then `BLUETOOTH_SETTINGS`, then vendor components (TCL, Xiaomi, Sony, Hisense, AOSP) |
| Device profiling & audit | `DeviceProfile.java`, `DeviceProfileTest.java` | Auto-detects TV family, metrics, blur, intents, brightness write, standby; writes `files/device-audit.txt` |
| Remote key & `launcherx` redirect | `HomeKeyService.java`, `RemoteKeys.java`, `InputKeyService.java` | Preserves Google Assistant & global shortcuts via `stock_home_redirect = "com.google.android.apps.tv.launcherx"` |
| Liquid Glass drawables | `res/drawable/liquid_glass_*.xml`, `home_top_scrim.xml`, `home_bottom_scrim.xml`, `home_indicator_dot.xml` | Reusable pure-XML vector/layer-list drawables (low RAM, crisp at 4K) |
| Branding & strings | `res/values/strings.xml`, `AryaTheme.java` | `MADE BY ARYA`, `DESIGNED BY ARYA · TV OS`, configurable greeting/clock/brand toggles |

---

## 4. UI & Liquid Glass Design Tokens
- **Target reference viewport:** `1920×1080 @ 320dpi` (`960×540dp`). All Control Center widths adapt proportionally via `DeviceProfile.controlCenterWidthPx()`.
- **Control Center drawer (`liquid_glass_drawer.xml`):** `#802A3342 → #6E1D2430 → #85151A24`, corner radius `32dp`, hairline border `1.2dp #61FFFFFF`, specular top glow `#33FFFFFF → #00FFFFFF`, `FLAG_BLUR_BEHIND` (`56px`) + underlying `RenderEffect` (`30px`).
- **Home clock capsule (`liquid_glass_clock_capsule.xml`):** outer halo `4dp #1AFFFFFF`, fill `#29FFFFFF → #14FFFFFF → #1A0C0E16`, inner rim `1.2dp #5EFFFFFF`, corner radius `68dp`.
- **Dock band (`DockDecoration.java`):** translucent gradient `0x2EFFFFFF → 0x16FFFFFF → 0x0E0E131D → 0x1AFFFFFF`, rim `1.1dp 0x52FFFFFF`, top highlight `1.2dp 0x66FFFFFF`.
- **Typography:** Outfit (`outfit.ttf`, bundled) via `@string/font_extralight`, `font_light`, `font_regular`, `font_medium`, tabular numerals (`tnum`) on clocks.

---

## 5. Verified TCL G10 Reference Hardware & Remote Mappings
- **Device:** TCL Smart TV (`G10` / `G10_4K_GB_NF_32BIT`), Realtek `rtd6748`, Android 14 / Google TV (API 34), physical `3840×2160`, UI override `1920×1080 @ 320dpi`, ~1.9 GB RAM.
- **Bluetooth remote:** `BT_RC833A_B4 Consumer Control` (`/dev/input/event4`, `Vendor_0417_Product_0304.kl`).
- **Verified keycodes** (all 7 shortcut keys share `scanCode=240` `KEY_UNKNOWN`, distinguished by `keyCode`):
  - **Gear / Settings:** `83` (`KEYCODE_NOTIFICATION`) → `settings_key_keycodes: [83]` opens Control Center.
  - **Netflix:** `4062` · **YouTube:** `190` · **Prime Video:** `4099` · **Sony LIV:** `4166` · **Web (`com.tcl.browser`):** `4159` · **TV / Live TV:** `4001` (`KEYCODE_GUIDE`).
  - **Subtitle:** `175` (`KEYCODE_CAPTIONS`, scan `370`).
  - **D-pad / OK / Back / Home:** `19/20/21/22`, `23`, `4`, `3`.
- **`app_keys` kept empty** so `com.google.android.apps.tv.launcherx` handles streaming shortcuts & Google Assistant natively.
- **Bluetooth route verified live:** `com.android.tv.settings.ACCESSORIES_CONNECTED_DEVICES` → `com.android.tv.settings/com.tcl.settings.accessories.AccessoriesActivity`.

---

## 6. Build, Dependencies, Signing & Known Environment Notes
- **Build command (Windows PowerShell):**
  ```powershell
  $env:JAVA_HOME='C:\Program Files\Unity\Hub\Editor\6000.3.31f1\Editor\Data\PlaybackEngines\AndroidPlayer\OpenJDK'
  Set-Location launcher
  .\gradlew.bat testReleaseUnitTest assembleRelease '-PlauncherApplicationId=com.arya.tvhome' -x lintVitalRelease -x lintVitalAnalyzeRelease -x lintVitalReportRelease --no-daemon --console=plain
  ```
- **Why those flags:**
  - `'-PlauncherApplicationId=com.arya.tvhome'` builds side-by-side (quote in PowerShell so `=` is not split!).
  - `-x lintVitalRelease -x lintVitalAnalyzeRelease -x lintVitalReportRelease` works around AGP 8.x failing to parse Unity SDK's `platforms\android-37.0` directory.
  - `buildToolsVersion '36.0.0'` is set in `launcher/app/build.gradle`.
- **Signing:** Release build currently uses `signingConfigs.debug` (for sideloading over ADB; **never** publish private release keystores). Because original `com.gathin.tvhome` v3.4 uses a different keystore, installing `com.arya.tvhome` side-by-side is mandatory.
- **Dependencies:** `androidx.recyclerview:recyclerview:1.3.2`, `androidx.dynamicanimation:dynamicanimation:1.0.0`, test-only `junit:junit:4.13.2`.

---

## 7. One-Command PowerShell Lifecycle (`tools/arya-manage.ps1`)
| Action | Command |
|---|---|
| Inspect TV | `.\tools\arya-manage.ps1 -Action inspect_device -TvAddress <IP>:5555` |
| Check compatibility | `.\tools\arya-manage.ps1 -Action check_compatibility -TvAddress <IP>:5555` |
| Backup TV | `.\tools\arya-manage.ps1 -Action backup_device -TvAddress <IP>:5555` |
| Build APK | `.\tools\arya-manage.ps1 -Action build_apk` |
| Run unit tests | `.\tools\arya-manage.ps1 -Action run_tests` |
| Deploy APK (after approval!) | `.\tools\arya-manage.ps1 -Action deploy_apk -TvAddress <IP>:5555` |
| Verify installation + screenshots | `.\tools\arya-manage.ps1 -Action verify_installation -TvAddress <IP>:5555` |
| Rollback safely | `.\tools\arya-manage.ps1 -Action rollback -TvAddress <IP>:5555` |

---

## 8. ADB Inspection, Screenshots & Rollback
- **Read-only inspection:** `adb shell getprop`, `wm size`, `wm density`, `cat /proc/meminfo`, `df -h /data`, `pm list packages -d`, `cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN`.
- **Capture screenshot:** `adb shell screencap -p /data/local/tmp/shot.png` → `adb pull /data/local/tmp/shot.png shots/shot.png`.
- **Verify `HomeKeyService`:** `adb shell dumpsys accessibility | grep -E "Bound services|Enabled services|Crashed services"`.
- **Rollback:** `adb uninstall com.arya.tvhome` (leaves `com.gathin.tvhome` and stock launcher untouched).

---

## 9. Implemented vs. Limited vs. Planned Status (Honest Matrix)
- **Implemented & Verified Live on TCL G10:**
  - Bundled Lord Krishna wallpaper (`assets/default_wallpaper.jpg`, exact `2000×1125`), Home Screen glass clock capsule, top-left `HOME` indicator, NO top tabs, ultra-translucent Liquid Glass dock w/ dots & chevron.
  - Compact `292dp` (`30.4%`) floating Control Center w/ top-center clock, `MADE BY ARYA`, 4 circular buttons, 4 capsule rows incl. `Customize`, Volume slider, `Power` & `Settings` pills, centered `DESIGNED BY ARYA · TV OS`.
  - Real native TCL Bluetooth screen (`ACCESSORIES_CONNECTED_DEVICES` → `AccessoriesActivity`).
  - `Customize` button opening `LauncherSettingsActivity`.
  - Dead-center razor-sharp AOD (`ClockActivity` / `ClockScene`) with silent `±2px` micro-ring.
  - Real Depth Effect verified on optional `arya-mountain-depth.jpg` + graceful fallback on Spider-Man and Krishna cosmic halo.
  - `DeviceProfile` first-run audit (`files/device-audit.txt`) + `393/393` JVM unit tests passing across `55` suites.
  - Unified `MainActivity.setBackdropBlurred(...)` code path across on-screen pill, `HomeKeyService`, `MainActivity.handleSettingsKey`, and `QuickSettingsActivity.onCreate()`.
- **Known Hardware / Platform Limitations:**
  - **Direct backlight brightness slider:** Realtek `rtd6748` reports `mBacklight=null` and `mBrightness=0.0`; Brightness bar reads system value and opens real TCL Picture Settings instead of faking backlight control.
  - **Weather line on AOD:** Launcher intentionally declares no `INTERNET` permission; weather shows only if an external local provider supplies cached text (`arya_weather_cached_text`).
  - **Synthetic `adb input keyevent 83`:** Bypasses accessibility filtering on TCL Google TV and invokes Google TV's native panel instead of `HomeKeyService`. Physical remote Gear button, Volume hold-repeat, Mic/Assistant, reboot wallpaper persistence, and multi-hour idle AOD stability require hands-on physical verification.
  - **Depth Effect scope:** Works on clean gradient sky + central peak wallpapers; automatically hides on busy/portrait/glowing-halo wallpapers.
- **Not Yet Automated / Planned:**
  - Automatic per-TV remote `getevent` keycode discovery wizard (must be performed interactively by user + agent).
  - Signed production release keystore workflow (deliberately excluded from git; sideload debug signing used).
