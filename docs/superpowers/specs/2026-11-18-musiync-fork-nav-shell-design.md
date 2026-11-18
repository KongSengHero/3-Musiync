# Musiync fork: fork setup + navigation shell (sub-projects 1 and 2)

Date: 2026-11-18

## Goal

Own fork of BitChord (Kotlin Multiplatform + Compose, GPLv3) named **Musiync**, Android phone only, with a customizable bottom bar and a top bar that carries a Musiync-style search field. Later sub-projects add features from Mochy, Grayjay, Musiync web, Namida and Blossom on top of this shell.

## Decomposition (each gets its own spec, plan, build)

1. Fork setup and rename (this spec)
2. Navigation shell: customizable bottom bar + top bar search (this spec)
3. Explore tab: port Mochy Home (Kotlin to Kotlin)
4. Library tab: local folders + connected playlists (BitChord already has local folders, Spotify, YouTube account)
5. Star tab: subscriptions (Grayjay behavior, reimplemented)
6. Home Feed tab: YouTube home-feed behavior (signed-in innertube feed)

Order of 3 to 6 is open; revisit after 1 and 2 ship.

## Licensing constraints (checked 2026-11-18)

- BitChord: GPLv3. Mochy: GPLv3. Fork and cross-copy between them allowed; Musiync must stay GPLv3 and keep notices.
- Grayjay: FUTO Source First License 1.1. Not open source. Do not copy its code; study behavior and reimplement.
- Namida: custom EULA, personal use only, no redistribution, no rebranding or repackaging. Do not copy its code. Bottom-bar customization is reimplemented from scratch from the idea only.
- Musiync web repo and Blossom: user's own, free to reuse.

## Sub-project 1: fork setup and rename

- `Musyinc` folder becomes the fork root. It already holds `docs/`, so set up with `git init`, `git remote add upstream https://github.com/kushagrasinghx/BitChord.git`, fetch, check out main (not a plain `git clone` into a non-empty folder). No GitHub push.
- Phone-only: `settings.gradle.kts` includes `:shared`, `:sharedUi`, `:app`. Remove `tv`, `web` and `wearos` in one commit, except `wearos/protocol/`, which `app/build.gradle.kts` uses as a source dir (kept). No separate desktop module exists; `sharedUi` jvm targets are left alone.
- Rename in one mechanical commit: app name Musiync, `applicationId` and `namespace` `io.musiync.app`, package folders `com.music.bitchord` to `io.musiync.app`, resource package `sharedui.resources`, debug flavor id `io.musiync.app.dev`. Launcher icon unchanged for now.
- Prerequisite: JDK and Android SDK present. Verify first; if missing, stop and ask before installing.
- Check: `./gradlew :app:assembleDebug` passes after each commit.

## Sub-project 2: navigation shell

### Tab model

- `NavTab` typed enum: `HomeFeed`, `Explore`, `Star`, `Library`, each with label, icon, route. Replaces int constants `TAB_HOME/EXPLORE/LIBRARY/SEARCH` in `MainActivity.kt`.
- Search is not a tab. Settings is not a tab.
- Unbuilt tabs: `Star` shows a "Coming soon" placeholder. `HomeFeed` reuses BitChord Home, `Explore` reuses BitChord Explore until sub-projects 3, 5, 6.

### Customization

- `NavConfig`: ordered list of enabled `NavTab`, persisted in `AppSettings`. Default `[HomeFeed, Explore, Star, Library]`.
- Rules: 2 to 4 tabs (the pool size), no duplicates. Reorder uses up/down buttons, not drag. Stored value is parsed at the read boundary; unknown names, duplicates or wrong length fall back to default.
- Settings screen "Navigation bar": toggle each tab from the pool, drag to reorder, reset to default.
- `GlassNavBar` and `FloatingBottomBar` take `List<NavTab>`. Back handling, mini-player offset, per-tab scroll state, feed selection (`MainViewModel.Feed`) read the typed tab, not constants.
- Nav code moves from `MainActivity.kt` into `ui/shell/` (`NavTab`, `NavConfig`, nav host wiring, nav settings screen). No wider refactor.

### Top bar and search

- `FrostedTopBar` keeps its current items (wordmark or back, account button). Adds a pill search field on every tab, reusing existing `AccessoryPill` and `LocalSearchFieldOnSurface`.
- Tap pill opens a full-screen overlay (Musiync `SearchOverlay` behavior): focused field, history list, "Clear history" with confirm dialog, debounced live suggestions from BitChord's existing suggestion source.
- Submit (Enter, or tap a history or suggestion item) pushes a results page on `AppNavigator`. Back pops to the previous tab with scroll state kept. Every new search pushes a new page.
- Results page wraps the existing `SearchScreen` content as a route.
- History: last 50 queries in `AppSettings`, de-duplicated, newest first.
- Pill collapses to compact form when the bar hides on scroll.
- Old `TAB_SEARCH` and its retap-to-focus logic removed.

### Testing

- Unit tests: `NavConfig` validation (bounds, duplicates, fallback), reorder logic, search history (dedupe, cap, clear).
- UI checked by running the app on device or emulator. No claim of UI pass without a run.

## Features likely overlooked (decide in later sub-projects)

- Home Feed needs Google sign-in for a real personalized feed; signed-out state needs a fallback (trending or Explore).
- Star: audio-only or also video? Subscriptions source: YouTube account subs, local-only subs, or both. New-upload notifications and a "mark seen" state.
- Library: where connected playlists sync from (YouTube, Spotify, both), offline cache of playlists, merge with local folder tracks, sort/filter.
- Explore: Mochy Home depends on its `providers/innertube` and `modules/*`; decide whether to port providers or call BitChord's existing YouTube layer.
- Settings reorg once more tabs exist; onboarding screens mention BitChord; rename and attribution screen (credits for BitChord, Mochy, GPL notice).
- Mini player and full player interaction with a 5-tab bar.
- Backup/restore of nav config and search history.
- Update channel: with a renamed package, BitChord's in-app update check and release URLs must be removed or repointed.
- Telemetry or stats endpoints in BitChord (`api.bitchord...`) should be removed or kept deliberately.
- Branding assets: launcher icon, wordmark, splash.

## Out of scope here

Everything in sub-projects 3 to 6, theming changes, new players, publishing to GitHub or stores.
