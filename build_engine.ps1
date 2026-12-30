$ErrorActionPreference = "Stop"
# Lance ce script dans PowerShell avec Git Bash, Android SDK/NDK, CMake et Ninja installés.
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
if (-not $env:ANDROID_HOME) { throw "ANDROID_HOME doit pointer vers ton Android SDK." }
$env:ANDROID_NDK_HOME = Join-Path $env:ANDROID_HOME "ndk\27.1.12297006"
if (-not (Test-Path $env:ANDROID_NDK_HOME)) { throw "Installe le NDK 27.1.12297006 depuis Android Studio > SDK Tools." }
$env:ANDROID_NDK_ROOT = $env:ANDROID_NDK_HOME
$env:ABIS = "arm64-v8a"
$env:ANDROID_API = "29"
$env:JOBS = "2"
bash (Join-Path $root "scripts/build-xmrig-android.sh")
Write-Host "Moteur XMRig ARM64 compilé et ajouté au projet."
