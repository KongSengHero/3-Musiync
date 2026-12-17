# How to release Musiync

A release is a GitHub release on `KongSengHero/3-Musiync` with three APKs attached.
Every installed Musiync checks that repo's **latest release** on launch and offers the
update, so publishing a release is all it takes to ship.

Run every command below in PowerShell, from the `musiync` folder:

```powershell
cd D:\ZenzenLife\AI_Projects\Musyinc\musiync
```

## One-time setup

You only do this once per computer.

1. **Signing key.** `keystore.properties` sits in this folder. It points at the release
   keystore and holds its passwords, and git ignores it.
   - Every release must be signed with this **same key**. If you sign with another key,
     phones refuse the update, and people have to uninstall Musiync and lose their data.
   - Keep a backup of the `.jks` file and its passwords somewhere other than this PC
     (the `musiync-signing` folder holds the current copy).
2. **GitHub CLI.** Install it with `winget install GitHub.cli`, then run `gh auth login`.
   Check it works with `gh auth status`.
3. **Android SDK.** `ANDROID_HOME` must point at your SDK. You only need this for
   `adb`, to install on your phone. Gradle finds the SDK on its own.

## Every release

### 1. Pick the version

The version is the date, written `YYYY.MM.DD`. A second release on the same day adds
`.1`, then `.2`, and so on (for example `2026.12.17.1`).

The app compares versions number by number, so `2026.12.17.1` counts as newer than
`2026.12.17`.

### 2. Bump the version in `build.gradle.kts` (root folder, not `app/`)

```kotlin
extra["bitchordVersionCode"] = 41            // always +1 from the last release
extra["bitchordVersionName"] = "2026.12.17.1" // the version from step 1
```

- **versionCode** must go up by one every release. Android refuses to install an
  update whose versionCode isn't higher.
- **versionName** must match the tag exactly, minus the `v`. Tag `v2026.12.17.1`
  means versionName `2026.12.17.1`. If they don't match, phones on this build keep
  being offered an "update" to the version they already have.

### 3. Build

```powershell
./gradlew :app:assembleProdRelease
```

This takes about 5–10 minutes. The log prints some `e:` lines about Kotlin metadata
versions; they are harmless. What counts is `BUILD SUCCESSFUL` at the end.

The APKs land in `app\build\outputs\apk\prod\release\`.

If the build stops with a Gradle error, run `./gradlew --stop` and build again. Don't
kill `java.exe` from Task Manager: that corrupts Gradle's cache.

### 4. Rename the APKs into `release\`

The in-app updater looks for files named `Musiync-<version>-arm64.apk`,
`-armv7.apk` and `-universal.apk`. The `release\` folder is gitignored.

```powershell
$v = "2026.12.17.1"
$out = "app\build\outputs\apk\prod\release"
Copy-Item "$out\app-prod-arm64-v8a-release.apk"   "release\Musiync-$v-arm64.apk"
Copy-Item "$out\app-prod-armeabi-v7a-release.apk" "release\Musiync-$v-armv7.apk"
Copy-Item "$out\app-prod-universal-release.apk"   "release\Musiync-$v-universal.apk"
```

### 5. Test it on your phone first (recommended)

Plug in the phone with USB debugging on. `-r` installs over your current Musiync and
keeps all its data:

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r "release\Musiync-$v-arm64.apk"
```

### 6. Write release notes

Create `release\notes-$v.md` with a short list of what changed. The update sheet in
the app shows this text:

```markdown
## What's new
- Fixed ...
- Added ...
```

### 7. Commit and push

```powershell
git add -A
git status          # check: no keystore.properties, no .jks, no release\ files
git commit -m "release: $v"
git push origin main
```

If the push is rejected because the remote has new commits (the contributors bot
adds some), run `git pull --rebase origin main`, then push again.

### 8. Publish the release

```powershell
gh release create "v$v" -R KongSengHero/3-Musiync --target main `
  --title "Musiync $v" --notes-file "release\notes-$v.md" --latest `
  "release\Musiync-$v-arm64.apk" "release\Musiync-$v-armv7.apk" "release\Musiync-$v-universal.apk"
```

### 9. Check it

```powershell
gh release list -R KongSengHero/3-Musiync --limit 3
```

The new release should say **Latest**. Open Musiync on a phone running the older
version: the update sheet should appear on launch.

## Which APK do people download?

- **arm64**: nearly every phone from the last 7 years. Pick this when unsure.
- **armv7**: old 32-bit phones.
- **universal**: works on any phone, but is bigger.

The in-app updater picks the right one by itself.

## "File might be harmful" in Chrome

Chrome shows this for any APK that doesn't come from the Play Store. It's not about
Musiync. Tap **Download anyway**. Updating from inside Musiync skips Chrome, so the
warning never shows there.
