# Arya Signature TV Launcher

A premium, Apple tvOS **Liquid Glass**-inspired Android TV / Google TV launcher (`com.arya.tvhome`), built on top of [Gathin23/CleanYourTV](https://github.com/Gathin23/cleanyourtv) (MIT License).

> **AI Coding Agents:** Start at **[`START_HERE.md`](START_HERE.md)** and read **[`AI_AGENT_GUIDE.md`](AI_AGENT_GUIDE.md)**.

## Highlights
- **Liquid Glass Home Screen:** Clean layout with NO top navigation tabs, subtle `HOME` indicator dot, centered frosted double-rim clock capsule (`Clock`, `Date`, `MADE BY ARYA`), compact top-right frosted pills (`Inputs`, `Wi-Fi`, `Settings`), and an ultra-translucent Liquid Glass 4-tile dock with pagination dots & down chevron.
- **Compact Floating Control Center:** Adaptive **`30.4%` width** (`292dp` on `1920×1080 @ 320dpi`), frosted `RenderEffect` blur (unified across on-screen pill & remote Settings key), top-center clock, 4 circular connectivity buttons (`Wi-Fi`, `Inputs`, real native `Bluetooth`, `Ambient`), 4 capsule action rows (`Audio & Sound`, `Display & Picture`, `Sleep timer`, **`Customize`**), 2 white sliders with circular thumb knobs (`Volume` + honest `Brightness`), `Power` & `Settings` pills, and `DESIGNED BY ARYA · TV OS` footer.
- **Always-On Display (AOD):** Dead-center, steady `alpha=1f`, razor-sharp typography with silent `±2px` integer-pixel burn-in ring every 3 minutes + configurable Deep-Idle TV sleep that respects active media playback.
- **Optional Depth Effect:** Clean row-by-row sky-gradient mask for mountain/horizon wallpapers with graceful automatic fallback on busy or glowing-halo artwork.
- **Portable Device Adaptation:** Auto-detects manufacturer/model/family, Android/API level, display density, blur, Bluetooth/Wi-Fi routes, brightness writeability, and standby readiness (`DeviceProfile.java` + `device_profiles.json` + automatic `device-audit.txt`).
- **Safe Side-by-Side Architecture:** Installs as `com.arya.tvhome` without uninstalling or modifying `com.gathin.tvhome` or the stock launcher.

## Quick Start (Windows PowerShell)
```powershell
.\tools\arya-manage.ps1 -Action inspect_device      -TvAddress <TV_IP>:5555
.\tools\arya-manage.ps1 -Action check_compatibility -TvAddress <TV_IP>:5555
.\tools\arya-manage.ps1 -Action backup_device       -TvAddress <TV_IP>:5555
.\tools\arya-manage.ps1 -Action run_tests
.\tools\arya-manage.ps1 -Action build_apk
# Only after reviewing the plan & approving:
.\tools\arya-manage.ps1 -Action deploy_apk          -TvAddress <TV_IP>:5555
.\tools\arya-manage.ps1 -Action verify_installation -TvAddress <TV_IP>:5555
# Safe rollback anytime:
.\tools\arya-manage.ps1 -Action rollback            -TvAddress <TV_IP>:5555
```

## Licensing & Asset Notice
- **Code:** MIT License — see [`LICENSE`](LICENSE) (upstream copyright Gathin, 2026).
- **Font:** Outfit typeface (`launcher/app/src/main/res/font/outfit.ttf`) — SIL Open Font License 1.1 (`launcher/FONT-LICENSE-OFL.txt`).
- **Default Wallpaper (`launcher/app/src/main/assets/default_wallpaper.jpg`):** User-supplied cosmic Lord Krishna artwork. Verify third-party redistribution rights before publishing to a **public** repository.
- **Local Screenshots & Backups:** Excluded via `.gitignore` (`shots/`, `backup/`, `device-audit*.txt`) because they may contain Wi-Fi SSIDs, device serials, or personal metadata.

## Requirements
- Windows PowerShell 5.1+ (or macOS/Linux with `adb` + JDK 17 + Android SDK)
- Temurin JDK 17 & Android SDK (`platforms;android-34`, `build-tools;36.0.0`)
- Android TV / Google TV running Android 8.0+ (API 26+); `RenderEffect` blur requires Android 12+ (API 31+)
