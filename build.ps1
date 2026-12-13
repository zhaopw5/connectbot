# Builds the modified ConnectBot APK.
#
# Toolchain used on this machine:
#   JDK 21  : C:\Android\jdk      (Gradle launcher)
#   JDK 17  : C:\Android\jdk17    (Gradle toolchain required by build-logic)
#   SDK     : C:\Android\sdk      (platforms;android-37.1, build-tools;37.0.0, NDK 28.2)
#
# Mosh native binaries are pre-seeded in gradle\mosh-cache so the build works even when
# github.com is unreachable from the Gradle JVM.

$ErrorActionPreference = "Stop"

$env:JAVA_HOME = "C:\Android\jdk"
$env:ANDROID_HOME = "C:\Android\sdk"
$env:PATH = "C:\Android\jdk\bin;$env:PATH"
Set-Location $PSScriptRoot

Write-Host "== Building osDebug ==" -ForegroundColor Cyan
& .\gradlew.bat :app:assembleOssDebug --console=plain
if ($LASTEXITCODE -ne 0) { throw "assembleOssDebug failed with exit code $LASTEXITCODE" }

$debugApk = Join-Path $PSScriptRoot "app\build\outputs\apk\oss\debug\app-oss-debug.apk"

Write-Host "== Building signed osRelease ==" -ForegroundColor Cyan
$keystore = Join-Path $PSScriptRoot "signing\connectbot-custom.keystore"
& .\gradlew.bat :app:assembleOssRelease --console=plain `
    "-PkeystoreFile=$keystore" `
    "-PkeystorePassword=connectbot123" `
    "-PkeystoreAlias=connectbot-custom"
if ($LASTEXITCODE -ne 0) { throw "assembleOssRelease failed with exit code $LASTEXITCODE" }

$releaseApk = Join-Path $PSScriptRoot "app\build\outputs\apk\oss\release\app-oss-release.apk"

$dist = Join-Path $PSScriptRoot "dist"
New-Item -ItemType Directory -Force $dist | Out-Null
if (Test-Path $releaseApk) {
    Copy-Item $releaseApk (Join-Path $dist "ConnectBot-Custom-v1.12.0-oss-release.apk") -Force
    Write-Host "Release APK: $dist\ConnectBot-Custom-v1.12.0-oss-release.apk" -ForegroundColor Green
}
if (Test-Path $debugApk) {
    Copy-Item $debugApk (Join-Path $dist "ConnectBot-Custom-v1.12.0-oss-debug.apk") -Force
    Write-Host "Debug APK:   $dist\ConnectBot-Custom-v1.12.0-oss-debug.apk" -ForegroundColor Green
}
