# START HERE — Instructions for AI Coding Agents

> **Mission:** Inspect the connected Android/Google TV, understand its hardware and software, read the project documentation, identify compatibility requirements, prepare **CleanYourTV – Arya Signature Edition** (`com.arya.tvhome`) for this device, and apply it **safely only after explicit user approval**.

## Required Reading (In Order)
1. **[`AI_AGENT_GUIDE.md`](AI_AGENT_GUIDE.md)** — Complete architecture, exact source file map, Liquid Glass specs, remote mapping rules, build commands, known hardware limitations, and rollback guide.
2. **[`device_profiles.json`](device_profiles.json)** — Verified TCL G10 profile and portable templates for other Android/Google TVs.
3. **[`PORTABILITY_GUIDE.md`](PORTABILITY_GUIDE.md)** — Side-by-side install and device-adaptation notes.

## Exact 13-Step Agent Workflow
1. **Verify ADB connectivity** — run `tools/arya-manage.ps1 -Action inspect_device -TvAddress <IP>:5555` (confirm `device`, never `unauthorized`).
2. **Confirm device identity** — manufacturer, model, Android/API level, resolution, density, RAM, storage.
3. **Run compatibility check** — `tools/arya-manage.ps1 -Action check_compatibility -TvAddress <IP>:5555` (Wi-Fi/Ethernet, Bluetooth routes, Sound/Picture/Apps/Settings intents, `RenderEffect` blur API 31+, `WRITE_SETTINGS` status).
4. **Compare against `device_profiles.json`** — pick matching family (`TCL`, `SONY`, `HISENSE`, `XIAOMI`, `PHILIPS`, `GOOGLE_TV`, or `generic_android_tv`). Never assume identical hardware or keycodes!
5. **Inspect existing launcher & remote** — record current default Home (`cmd package resolve-activity ...`), check `launcherx` / Google Assistant packages, and capture real remote keycodes via read-only `getevent -lt` + `logcat` if customizing remote keys.
6. **Create a backup BEFORE any change** — `tools/arya-manage.ps1 -Action backup_device -TvAddress <IP>:5555`.
7. **Prepare build configuration** — keep `applicationId = com.arya.tvhome` unless the user explicitly approves another ID; update `themes/arya-signature/config.json` with ONLY verified keycodes.
8. **Build APK** — `tools/arya-manage.ps1 -Action build_apk`.
9. **Run automated tests** — `tools/arya-manage.ps1 -Action run_tests` (confirm 0 failures before proposing deployment).
10. **Present deployment plan & warnings** — show detected device capabilities, unsupported features (e.g., restricted backlight write, missing vendor intents), backup location, and exact install commands.
11. **WAIT FOR EXPLICIT USER APPROVAL** — never install, uninstall, disable packages, or change the default Home launcher without approval.
12. **Deploy & verify** — `tools/arya-manage.ps1 -Action deploy_apk -TvAddress <IP>:5555` then `verify_installation` (captures screenshots, checks `HomeKeyService` binding, checks `AndroidRuntime:E` crashes, pulls `device-audit.txt`).
13. **Deliver final report** — include live screenshots, verified features, unsupported/limited items, and rollback instructions (`tools/arya-manage.ps1 -Action rollback -TvAddress <IP>:5555`).

## Non-Negotiable Safety Rules
- **NEVER** uninstall, overwrite, or modify the original **`com.gathin.tvhome`** or the TV's stock launcher.
- **NEVER** switch the default Home launcher automatically.
- **NEVER** disable Google TV `launcherx` or Google Assistant components if the user uses voice search or global remote shortcuts.
- **NEVER** invent or guess remote keycodes — verify live via ADB `getevent`/`logcat`.
- **NEVER** commit or push secrets, keystores (`*.keystore`, `*.jks`), `backup/`, `shots/`, or `device-audit.txt`.
- **NEVER** claim a feature works on hardware without testing it on that TV.

## Tooling Alternatives
- **Primary (Windows PowerShell 5.1+):** `adb` + `tools/arya-manage.ps1` + Temurin JDK 17 + Android SDK build-tools 36.0.0.
- **No `adb` binary available:** use the repo's Python venv (`tools/venv`) with `adb-shell` (`tools/tv.py`).
- **macOS / Linux:** run the equivalent `gradlew` commands in `AI_AGENT_GUIDE.md` and standard `adb` commands directly.
