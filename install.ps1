# Installs the built APK on the USB-connected Android device.
#
# The release APK uses applicationId org.connectbot, so it replaces / conflicts with the
# Play Store ConnectBot. Uninstall the Play version first if Android refuses the install.
# The debug APK uses org.connectbot.debug and can coexist, but keep only one in daily use.

$ErrorActionPreference = "Stop"

$adb = "C:\Android\sdk\platform-tools\adb.exe"
if (-not (Test-Path $adb)) { throw "adb not found at $adb" }

$apk = Join-Path $PSScriptRoot "dist\ConnectBot-Custom-v1.12.0-oss-release.apk"
if (-not (Test-Path $apk)) {
    $apk = Join-Path $PSScriptRoot "app\build\outputs\apk\oss\release\app-oss-release.apk"
}
if (-not (Test-Path $apk)) {
    $apk = Join-Path $PSScriptRoot "app\build\outputs\apk\oss\debug\app-oss-debug.apk"
}
if (-not (Test-Path $apk)) { throw "No APK found. Run build.ps1 first." }

Write-Host "Installing $apk"
& $adb install -r $apk
if ($LASTEXITCODE -ne 0) { throw "adb install failed with exit code $LASTEXITCODE" }
Write-Host "Done." -ForegroundColor Green
