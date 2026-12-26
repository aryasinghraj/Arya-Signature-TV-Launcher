<#
.SYNOPSIS
    Unified one-command lifecycle manager for CleanYourTV - Arya Signature Edition (com.arya.tvhome).
.DESCRIPTION
    Supports: inspect_device, check_compatibility, backup_device, build_apk, run_tests,
    deploy_apk, verify_installation, rollback.
    Safety-first: never modifies com.gathin.tvhome, never changes the default launcher,
    and requires -Approved for deploy_apk and rollback.
#>
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("inspect_device", "check_compatibility", "backup_device", "build_apk", "run_tests", "deploy_apk", "verify_installation", "rollback")]
    [string]$Action,

    [string]$TvAddress = "",
    [string]$PackageId = "com.arya.tvhome",
    [string]$JavaHome = "",
    [string]$ConfigPath = "",
    [string]$WallpapersDir = "",
    [switch]$Approved
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path $PSScriptRoot -Parent
$LauncherDir = Join-Path $RepoRoot "launcher"
$ApkPath = Join-Path $LauncherDir "app\build\outputs\apk\release\app-release.apk"
$DefaultConfig = Join-Path $RepoRoot "themes\arya-signature\config.json"

function Resolve-JavaHome {
    if ($JavaHome -and (Test-Path $JavaHome)) { return $JavaHome }
    if ($env:JAVA_HOME -and (Test-Path $env:JAVA_HOME)) { return $env:JAVA_HOME }
    $unityJdk = "C:\Program Files\Unity\Hub\Editor\6000.3.31f1\Editor\Data\PlaybackEngines\AndroidPlayer\OpenJDK"
    if (Test-Path $unityJdk) { return $unityJdk }
    throw "JAVA_HOME not found. Pass -JavaHome or set `$env:JAVA_HOME to JDK 17."
}

function Require-Adb {
    if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
        throw "adb not found in PATH. Install Android Platform Tools or use tools\venv with adb-shell."
    }
    if (-not $TvAddress) {
        throw "-TvAddress <IP>:5555 is required for action '$Action'."
    }
    adb connect $TvAddress | Out-Host
    $state = (adb -s $TvAddress get-state 2>&1).Trim()
    if ($state -ne "device") {
        throw "ADB state for $TvAddress is '$state'. Authorize debugging on the TV and retry."
    }
}

function Guard-NotProtectedPackage {
    if ($PackageId -eq "com.gathin.tvhome") {
        throw "Refusing to target protected original package 'com.gathin.tvhome'."
    }
}

switch ($Action) {
    "inspect_device" {
        Require-Adb
        Write-Host "=== DEVICE IDENTITY ===" -ForegroundColor Cyan
        $inspectCmd = @'
echo "Manufacturer: $(getprop ro.product.manufacturer)"
echo "Model: $(getprop ro.product.model)"
echo "Device: $(getprop ro.product.device)"
echo "Platform: $(getprop ro.board.platform)"
echo "Android: $(getprop ro.build.version.release) API $(getprop ro.build.version.sdk)"
echo "Build: $(getprop ro.build.display.id)"
echo "=== DISPLAY / RAM / STORAGE ==="
wm size
wm density
head -n 3 /proc/meminfo
df -h /data
echo "=== DEFAULT HOME & INPUT DEVICES ==="
cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN
grep -E 'Name=|Handlers=' /proc/bus/input/devices | head -n 30
'@
        $inspectCmd | adb -s $TvAddress shell sh | Out-Host
    }

    "check_compatibility" {
        Require-Adb
        $sdk = [int]((adb -s $TvAddress shell getprop ro.build.version.sdk).Trim())
        Write-Host "=== COMPATIBILITY CHECK ===" -ForegroundColor Cyan
        Write-Host ("Android API {0} (minSdk 26): {1}" -f $sdk, $(if ($sdk -ge 26) { "SUPPORTED" } else { "UNSUPPORTED" }))
        Write-Host ("Hardware RenderEffect blur (API 31+): {0}" -f $(if ($sdk -ge 31) { "SUPPORTED" } else { "SCRIM FALLBACK" }))
        Write-Host ("Native Accessibility standby (API 28+): {0}" -f $(if ($sdk -ge 28) { "SUPPORTED (requires HomeKeyService)" } else { "DIM FALLBACK" }))
        $compatCmd = @'
echo "--- Settings Intents ---"
for act in android.settings.SETTINGS android.settings.WIFI_SETTINGS android.settings.DISPLAY_SETTINGS android.settings.SOUND_SETTINGS android.settings.BLUETOOTH_SETTINGS com.android.tv.settings.ACCESSORIES_CONNECTED_DEVICES android.settings.MANAGE_APPLICATIONS_SETTINGS; do
    res=$(cmd package resolve-activity --brief -a "$act" 2>/dev/null | tail -n 1)
    echo "$act => $res"
done
echo "--- Brightness Settings ---"
echo "screen_brightness=$(settings get system screen_brightness) mode=$(settings get system screen_brightness_mode)"
echo "--- Key Packages ---"
for p in com.gathin.tvhome com.arya.tvhome com.google.android.apps.tv.launcherx com.tcl.browser; do
    pm list packages "$p"
done
'@
        $compatCmd | adb -s $TvAddress shell sh | Out-Host
    }

    "backup_device" {
        Require-Adb
        $model = ((adb -s $TvAddress shell getprop ro.product.model) -replace '[^a-zA-Z0-9_-]', '_').Trim()
        $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
        $backupDir = Join-Path $RepoRoot "backup\$model-$stamp"
        New-Item -ItemType Directory -Force -Path $backupDir | Out-Null
        Write-Host "Saving read-only backup to $backupDir ..." -ForegroundColor Cyan
        adb -s $TvAddress shell pm list packages -f > (Join-Path $backupDir "packages-all.txt")
        adb -s $TvAddress shell pm list packages -d > (Join-Path $backupDir "packages-disabled.txt")
        adb -s $TvAddress shell getprop > (Join-Path $backupDir "getprop.txt")
        adb -s $TvAddress shell wm size > (Join-Path $backupDir "wm-size.txt")
        adb -s $TvAddress shell wm density > (Join-Path $backupDir "wm-density.txt")
        adb -s $TvAddress shell settings list secure > (Join-Path $backupDir "settings-secure.txt")
        adb -s $TvAddress shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN > (Join-Path $backupDir "default-home.txt")
        Write-Host "Backup complete: $backupDir" -ForegroundColor Green
    }

    "run_tests" {
        $env:JAVA_HOME = Resolve-JavaHome
        Push-Location $LauncherDir
        try {
            .\gradlew.bat testReleaseUnitTest "-PlauncherApplicationId=$PackageId" --no-daemon --console=plain
            if ($LASTEXITCODE -ne 0) { throw "Unit tests failed (exit $LASTEXITCODE)." }
        } finally {
            Pop-Location
        }
    }

    "build_apk" {
        Guard-NotProtectedPackage
        $env:JAVA_HOME = Resolve-JavaHome
        Push-Location $LauncherDir
        try {
            .\gradlew.bat assembleRelease "-PlauncherApplicationId=$PackageId" -x lintVitalRelease -x lintVitalAnalyzeRelease -x lintVitalReportRelease --no-daemon --console=plain
            if ($LASTEXITCODE -ne 0) { throw "APK build failed (exit $LASTEXITCODE)." }
        } finally {
            Pop-Location
        }
        $size = (Get-Item $ApkPath).Length
        Write-Host ("Built APK: {0} ({1:N0} bytes)" -f $ApkPath, $size) -ForegroundColor Green
    }

    "deploy_apk" {
        Guard-NotProtectedPackage
        if (-not $Approved) {
            throw "Safety stop: deploy_apk modifies the connected TV. Review plan first and re-run with -Approved after explicit user consent."
        }
        if (-not (Test-Path $ApkPath)) {
            throw "APK not found at $ApkPath. Run -Action build_apk first."
        }
        Require-Adb
        Write-Host "Installing $PackageId side-by-side (existing launcher untouched) ..." -ForegroundColor Cyan
        adb -s $TvAddress install -r $ApkPath | Out-Host
        $remoteFiles = "/sdcard/Android/data/$PackageId/files"
        adb -s $TvAddress shell "mkdir -p $remoteFiles/wallpapers" | Out-Null
        $cfg = if ($ConfigPath -and (Test-Path $ConfigPath)) { $ConfigPath } elseif (Test-Path $DefaultConfig) { $DefaultConfig } else { "" }
        if ($cfg) {
            adb -s $TvAddress push $cfg "$remoteFiles/config.json" | Out-Host
        }
        if ($WallpapersDir -and (Test-Path $WallpapersDir)) {
            Get-ChildItem $WallpapersDir -File | ForEach-Object {
                adb -s $TvAddress push $_.FullName "$remoteFiles/wallpapers/$($_.Name)" | Out-Host
            }
        }
        adb -s $TvAddress shell "settings put secure enabled_accessibility_services $PackageId/com.gathin.tvhome.HomeKeyService; settings put secure accessibility_enabled 1; am start -W -n $PackageId/com.gathin.tvhome.MainActivity" | Out-Host
        Write-Host "Deployment complete. Run -Action verify_installation next." -ForegroundColor Green
    }

    "verify_installation" {
        Require-Adb
        $remoteFiles = "/sdcard/Android/data/$PackageId/files"
        Write-Host "=== HOMEKEY SERVICE ===" -ForegroundColor Cyan
        adb -s $TvAddress shell "dumpsys accessibility | grep -E 'Bound services|Enabled services|Crashed services' | head -n 5" | Out-Host
        Write-Host "=== DEVICE AUDIT ===" -ForegroundColor Cyan
        adb -s $TvAddress shell "cat $remoteFiles/device-audit.txt" | Out-Host
        Write-Host "=== RECENT CRASHES ===" -ForegroundColor Cyan
        adb -s $TvAddress shell "logcat -d -s AndroidRuntime:E | tail -n 15" | Out-Host
        $shotsDir = Join-Path $RepoRoot "shots"
        New-Item -ItemType Directory -Force -Path $shotsDir | Out-Null
        adb -s $TvAddress shell "screencap -p /data/local/tmp/arya-verify.png" | Out-Null
        adb -s $TvAddress pull /data/local/tmp/arya-verify.png (Join-Path $shotsDir "verify-home.png") | Out-Host
    }

    "rollback" {
        Guard-NotProtectedPackage
        if (-not $Approved) {
            throw "Safety stop: rollback uninstalls '$PackageId'. Re-run with -Approved after explicit user consent."
        }
        Require-Adb
        adb -s $TvAddress uninstall $PackageId | Out-Host
        Write-Host "Rolled back '$PackageId'. Original com.gathin.tvhome and stock launcher were not touched." -ForegroundColor Green
    }
}
