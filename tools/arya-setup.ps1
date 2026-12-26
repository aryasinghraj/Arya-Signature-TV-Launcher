param(
    [Parameter(Mandatory = $true)]
    [string]$TvAddress,
    [string]$ApkPath = "$PSScriptRoot\..\launcher\app\build\outputs\apk\release\app-release.apk",
    [string]$ConfigPath = "",
    [string]$WallpapersDir = ""
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path $ApkPath)) {
    throw "APK not found at $ApkPath. Build first with gradlew assembleRelease -PlauncherApplicationId=com.arya.tvhome"
}

Write-Host "1. Connecting to $TvAddress ..." -ForegroundColor Cyan
adb connect $TvAddress | Out-Host
$state = (adb -s $TvAddress get-state).Trim()
if ($state -ne "device") {
    throw "TV state is '$state'. Approve ADB debugging on the TV and retry."
}

$model = ((adb -s $TvAddress shell getprop ro.product.model) -replace '[^a-zA-Z0-9_-]', '_').Trim()
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$backupDir = Join-Path (Split-Path $PSScriptRoot -Parent) "backup\$model-$stamp"
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null

Write-Host "2. Backing up device info & packages to $backupDir ..." -ForegroundColor Cyan
adb -s $TvAddress shell pm list packages -f > (Join-Path $backupDir "packages-all.txt")
adb -s $TvAddress shell pm list packages -d > (Join-Path $backupDir "packages-disabled.txt")
adb -s $TvAddress shell getprop > (Join-Path $backupDir "getprop.txt")
adb -s $TvAddress shell wm size > (Join-Path $backupDir "wm-size.txt")
adb -s $TvAddress shell wm density > (Join-Path $backupDir "wm-density.txt")
adb -s $TvAddress shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN > (Join-Path $backupDir "default-home.txt")

Write-Host "3. Installing com.arya.tvhome side-by-side (existing launcher preserved) ..." -ForegroundColor Cyan
adb -s $TvAddress install -r $ApkPath | Out-Host

$remoteFiles = "/sdcard/Android/data/com.arya.tvhome/files"
adb -s $TvAddress shell "mkdir -p $remoteFiles/wallpapers" | Out-Null
if ($ConfigPath -and (Test-Path $ConfigPath)) {
    Write-Host "   Pushing custom config.json ..." -ForegroundColor Cyan
    adb -s $TvAddress push $ConfigPath "$remoteFiles/config.json" | Out-Host
}
if ($WallpapersDir -and (Test-Path $WallpapersDir)) {
    Write-Host "   Pushing optional wallpapers ..." -ForegroundColor Cyan
    Get-ChildItem $WallpapersDir -File | ForEach-Object {
        adb -s $TvAddress push $_.FullName "$remoteFiles/wallpapers/$($_.Name)" | Out-Host
    }
}

Write-Host "4. Binding HomeKeyService & launching Arya ..." -ForegroundColor Cyan
adb -s $TvAddress shell "settings put secure enabled_accessibility_services com.arya.tvhome/com.gathin.tvhome.HomeKeyService; settings put secure accessibility_enabled 1; am start -n com.arya.tvhome/com.gathin.tvhome.MainActivity" | Out-Host
Start-Sleep -Seconds 3

Write-Host "5. Pulling Device Compatibility Audit ..." -ForegroundColor Cyan
$auditOut = Join-Path $backupDir "device-audit.txt"
adb -s $TvAddress shell "cat $remoteFiles/device-audit.txt" | Set-Content -Path $auditOut -Encoding UTF8
Get-Content $auditOut | Out-Host

Write-Host "`nDone! Backup & audit saved in: $backupDir" -ForegroundColor Green
Write-Host "To roll back safely: adb -s $TvAddress uninstall com.arya.tvhome" -ForegroundColor Yellow
