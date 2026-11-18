# Install Musiync on your phone

One-time phone setup: Settings > About phone > tap "Build number" 7 times. Then Settings > System > Developer options > turn on "USB debugging". Plug the phone in by USB and accept the "Allow USB debugging" prompt on the phone.

Run these in PowerShell from `D:\ZenzenLife\AI_Projects\Musyinc\musiync`.

## 1. Check the phone is connected

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
```

It should list one device marked `device` (not `unauthorized`).

## 2a. Small, fast build (recommended, about 13 min)

R8-minified, signed with the debug key, installs next to other builds as `io.musiync.app.dev.benchmark`.

```powershell
.\gradlew.bat :app:assembleDevBenchmark
```

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r app\build\outputs\apk\dev\benchmark\app-dev-arm64-v8a-benchmark.apk
```

## 2b. Debug build (bigger and slower, but quicker to build after small changes)

```powershell
.\gradlew.bat :app:assembleDevDebug
```

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r app\build\outputs\apk\dev\debug\app-dev-arm64-v8a-debug.apk
```

## Wireless instead of a cable (Android 11+)

Developer options > Wireless debugging > Pair device with pairing code. Then:

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" pair 192.168.x.x:PAIRPORT
```

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" connect 192.168.x.x:PORT
```

After that, the install commands above work without a cable.

## Notes

- Use the `arm64-v8a` APK for almost every phone made since 2017.
- If Gradle fails with "Could not find or load main class VS", your PATH has a stray `"` after `C:\Program Files\Tailscale`. Remove it in Windows environment variables.
- `adb install -r` keeps your app data. If it says `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, uninstall the old one first: `adb uninstall io.musiync.app.dev.benchmark`.
