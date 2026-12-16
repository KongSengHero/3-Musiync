<#
.SYNOPSIS
  When YouTube playback breaks: moves InnerTubeX (the stream library) to a
  newer version, builds the phone APK, and installs it if the phone is plugged in.

.DESCRIPTION
  By default it takes the version upstream BitChord uses (they test it first;
  on 2026-12-11 they went back from v0.14.0 to v0.13.2). If the build fails,
  both gradle files are put back the way they were.

  This fixes the usual "no playable clients" breakage. It cannot fix a change
  that needs code (e.g. a new streaming protocol): then the build fails or
  playback stays broken, and the log from the player's "Copy log" goes to Claude.

.EXAMPLE
  .\update-innertubex.ps1              # upstream BitChord's version
  .\update-innertubex.ps1 -Latest      # newest InnerTubeX release
  .\update-innertubex.ps1 -Version v0.13.2
  .\update-innertubex.ps1 -NoInstall   # build only
#>
param(
    [switch]$Latest,
    [string]$Version,
    [switch]$NoInstall
)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$files = @('app\build.gradle.kts', 'shared\build.gradle.kts')
$pattern = '(innertubex:innertubex(?:-android)?:)(v[0-9][0-9.]*)'

$current = [regex]::Match((Get-Content $files[0] -Raw), $pattern).Groups[2].Value
if (-not $current) { throw "Could not find the InnerTubeX version in $($files[0])." }

function Get-LatestRelease {
    (Invoke-RestMethod 'https://api.github.com/repos/MetrolistGroup/innertubex/releases/latest').tag_name
}

if ($Version) {
    $target = $Version
} elseif ($Latest) {
    $target = Get-LatestRelease
} else {
    try {
        $upstream = Invoke-RestMethod 'https://raw.githubusercontent.com/kushagrasinghx/BitChord/main/app/build.gradle.kts'
        $target = [regex]::Match($upstream, $pattern).Groups[2].Value
    } catch { $target = $null }
    if (-not $target) {
        Write-Host "Couldn't read upstream BitChord's version; using the newest release." -ForegroundColor Yellow
        $target = Get-LatestRelease
    }
}

Write-Host "InnerTubeX: now $current, target $target"
if ($target -eq $current) {
    Write-Host "Already on $target. If playback is still broken, try: .\update-innertubex.ps1 -Latest" -ForegroundColor Yellow
    exit 0
}

# Keep the old files so a failed build changes nothing.
$backup = @{}
foreach ($f in $files) {
    $text = Get-Content $f -Raw
    $backup[$f] = $text
    [IO.File]::WriteAllText((Resolve-Path $f), ([regex]::Replace($text, $pattern, "`${1}$target")))
}

# A stray quote in PATH (left by an installer) breaks gradlew.
$env:Path = $env:Path -replace '"', ''
Write-Host "Building the APK (about 8-15 minutes)..."
$log = Join-Path $env:TEMP 'musiync-innertubex-build.log'
& .\gradlew.bat :app:assembleDevBenchmark --console=plain *> $log
if ($LASTEXITCODE -ne 0) {
    foreach ($f in $files) { [IO.File]::WriteAllText((Resolve-Path $f), $backup[$f]) }
    Write-Host "Build FAILED with $target; put $current back. This one needs code changes." -ForegroundColor Red
    Select-String -Path $log -Pattern '^e: |What went wrong' -Context 0, 3 | Select-Object -First 10 | ForEach-Object { $_.ToString() }
    Write-Host "Full log: $log"
    exit 1
}
Write-Host "Built with InnerTubeX $target." -ForegroundColor Green

$apk = 'app\build\outputs\apk\dev\benchmark\app-dev-arm64-v8a-benchmark.apk'
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
if ($NoInstall) {
    Write-Host "APK: $apk"
} elseif ((& $adb devices) -match "`tdevice$") {
    & $adb install -r $apk
    Write-Host "Installed. Play something to check." -ForegroundColor Green
} else {
    Write-Host "No phone plugged in. Plug it in, then run:"
    Write-Host "  & `"$adb`" install -r $apk"
}
Write-Host "Nothing is committed; tell Claude when it works, or commit it yourself."
