# Search glass chips, YouTube search cards, size, and open findings

Date 2026-11-18. The user approved running this unattended.

## Done in this round

1. **Liquid glass search chips.** The YouTube / Library / Addons switcher and the All / Songs / Videos / ... filters moved out of the search page into the top bar's new `belowBar` slot (`FrostedTopBar`). They sit outside the page layer that glass samples, so with Liquid Glass on they use the same surface as the search pill (`glassChipTrack()`). With it off they keep the flat fill. `PillSegmentedControl` got an optional `track` modifier; `SearchScreen` got `showFilters` (false from the app). The page's top padding follows the measured chip height.
2. **YouTube-style search result cards.** `YouTubeResultCard` (sharedUi components), ported from Project-Musiync `HomeCard` variant 1: full-width 16:9 thumbnail with a duration stamp, a round avatar, a two-line title, artist (and album for songs), and the more button. Long press, swipe-to-queue and the playing highlight are kept. Videos use YouTube's `hqdefault` frame; songs ask for a 544px cover. YouTube Music search gives no channel avatar or view count, so the avatar is the thumbnail (same fallback as the original) and there is no views line. Albums, artists and playlists keep their list rows.
3. **Size.** `packaging.jniLibs.useLegacyPackaging = true`: the ~34 MB of `.so` files are compressed inside the APK. Measured: the arm64 benchmark APK went from 83.0 MB to 61.8 MB (universal 184 MB to 101.7 MB). Cost: the libraries are unpacked at install, so the installed size grows.
4. **Install guide:** `INSTALL-ON-PHONE.md`.
5. **Repo fix:** the fork's git history lived in `Musyinc\.git` while the files had moved to `Musyinc\musiync\`. It was copied to `musiync\.git` (status clean). The old `Musyinc\.git` could not be moved (locked) and should be deleted by hand once nothing has it open.

## Not done, needs the user

### Explore is not an exact copy of Mochy's Home

Known differences, from the earlier port's own spec and plan:
- The hero no longer runs under the top bar, and Mochy's glass layer on the hero (`glassRoot` with `heroGlassActive`) was not ported.
- Mochy's page background is pure black; ours is the theme background.
- Mochy's launch animation (`launchRise` per section) was not ported.
- Hero slides trimmed: the gacha roller, canvas video artwork, daily discover and playlist picks.
- Rows skipped for lack of a data source: community playlists, all-time hits.

To fix the rest exactly, the user should send one screenshot of Mochy's Home and one of our Explore, so each visible difference is fixed rather than guessed.

### Home tab like YouTube (the real YouTube, not YouTube Music)

Proposal, not started:
- One vertical feed of video cards (`YouTubeResultCard` style), chips row at the top (All, Music, Mixes, Live, recently uploaded, plus topics), Shorts shelf left out.
- Source: YouTube's own `FEwhat_to_watch` browse feed through InnerTube (WEB client) when signed in, which is YouTube's real recommendation algorithm. Signed out: a feed seeded from BitChord's listening stats (related videos of the most played).
- Infinite scroll by continuation token; pull to refresh.
- Decision needed: video-first (true YouTube, plays video) or audio-first (YouTube layout, plays as music).

## Performance notes

- Release-type builds already use R8 with resource shrinking and a baseline profile (`app/src/main/baseline-prof.txt`). Sideloaded APKs only apply that profile through `androidx.profileinstaller`, which Compose brings in transitively; to verify on device run `adb shell cmd package compile -m speed-profile -f io.musiync.app.dev.benchmark` once and compare scroll smoothness.
- Use the benchmark build to judge speed. A debug build is interpreted and always feels slow.
- Liquid Glass costs a full-page draw pass. The app's "Glass performance" and "Reduce dynamic blur" settings exist for slower phones.
