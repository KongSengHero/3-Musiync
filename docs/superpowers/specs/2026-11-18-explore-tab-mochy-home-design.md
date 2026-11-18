# Explore tab: Mochy's Home design (sub-project D, item 4)

Date: 2026-11-18. Follows `2026-11-18-size-and-glass-pill-design.md` (which lists the sub-project split).

## Goal

The Explore tab shows Mochy's Home design: a hero carousel on top, then the card rows and track grids, with Mochy's card sizes, spacing, corner radius, section titles, reveal-on-scroll animation and loading skeletons. It replaces BitChord's mood and genre grid. Rows are fed from BitChord's own data.

## Decisions (from the user)

- Layout: Mochy's default "Mochyy" hero-carousel layout only. No style setting, no "Listen now" or "Hop in" layouts.
- Rows: every Mochy row BitChord has a data source for. Community playlists and all-time hits are skipped (no source here).
- BitChord's mood and genre grid on Explore: removed.
- Approach: copy Mochy's visual building blocks, build the screen and its data in BitChord. Do not import Mochy's Room entities, Hilt view model or `HomeScreen.kt` as a whole.

## Reference facts (read from the two repos)

- Mochy Home (`ui/screens/HomeScreen.kt`, 1,897 lines) uses `HeroCarousel` (2,167 lines), `HomeCards.kt` (674), `HomeTopGlow.kt` (158), `Items.kt` (1,534) and Mochy's Room entities and Hilt `HomeViewModel`. Its sections are: hero; speed dial; recently played; most played; history; community playlists; artist list; all-time hits; music videos / live shows; YouTube rows (new from your artists, because you like, more like an artist, your genre, try something new); your playlists; forgotten favorites; generic YouTube home sections.
- BitChord Explore today: `sharedUi/src/jvmSharedMain/kotlin/io/musiync/app/ui/screens/ExploreScreen.kt` (344 lines: `ExploreScreen`, `MoodGenreRow`, `MoodGenreCard`, `MoodGenreSleeve`, `MoodGenrePlaylistsScreen`), driven by `MainViewModel` (`Feed.EXPLORE`, `loadExplore`, `onExploreShown`, `openMoodGenre`, `closeMoodGenre`, `selectedMoodGenre`).
- Both apps use Compose, Coil 3.0.4, Haze 1.3.1 and Palette, so no new dependency is needed.
- BitChord already records listening: `app/.../data/stats/ListeningRecorder.kt`, `ListeningStats.kt`, and the History and Replay screens; library and playlist data and YouTube shelves (`HomeShelf`, `ShelfItem`) exist.
- Both apps are GPLv3, so copying Mochy's code is allowed; keep the licence notice.

## Design

### Units

- `ui/explore/` (app module), visual building blocks adapted from Mochy: hero carousel, cover card, track row/grid, section title, loading skeletons, reveal-on-appear. (Mochy's `HomeTopGlow` belongs only to its "Listen now" and "Hop in" layouts, so it is not ported. The hero's roughly 750-line gacha roller, TV and landscape layouts and canvas video are not ported either; the plan lists every trimmed feature.) Inputs are small UI-only models (title, subtitle, image URL, ids, callbacks), never Mochy or BitChord database types.
- `ExploreRows` (pure Kotlin, unit tested): takes BitChord's data (listening stats, history, library playlists, artists, YouTube shelves, top picks) and returns the ordered list of rows to draw. A row with no items is dropped.
- `ExploreScreen` (rewritten in the same location): draws hero then the rows from `ExploreRows`; pull-to-refresh and loading, empty and error states as the Explore feed already has them.
- `MainViewModel`: `Feed.EXPLORE` keeps loading and refreshing; the explore state becomes what `ExploreRows` needs.

### Row sources

| Row | Source |
|---|---|
| Hero carousel | BitChord's Top Picks feed (static cover; see Out of scope) |
| Speed dial, recently played, most played, history, forgotten favorites | `ListeningStats` / `ListeningRecorder` / history |
| Your playlists, artists | existing library data |
| New from your artists, because you like, more like an artist, try something new, generic home sections | YouTube Music shelves BitChord already loads |
| Community playlists, all-time hits, music videos / live shows | not built |

Each row's items open and play through the existing paths (play radio, open release page, long-press menu), not new ones.

### Removal

- Delete the mood and genre grid and `MoodGenrePlaylistsScreen`, and the Explore-only state and functions (`selectedMoodGenre`, `openMoodGenre`, `closeMoodGenre`, mood-page branch in `MainActivity`, and the calls to `closeMoodGenre()` from the tab and navigation handlers) only if nothing else references them.
- Keep `AppRoute.Moods`, `MoodGridPage` and `playMood`: BitChord's Home still links to them until the Home redesign (item 3).

## Testing

- Unit tests for `ExploreRows`: row order, empty rows dropped, hero absent when no top picks, rows built from history only when there is no YouTube data, and from YouTube data only for a new install.
- Compile, assemble, and the existing suite must stay at 1270 tests plus the new ones, with the same 17 `LocaleStringsTest` failures.
- Layout, scroll animation, hero swipe behavior and glass look are visual: no device, so reported as unverified.

## Out of scope

- Mochy's canvas (video) artwork in the hero, the Home style setting, and the other two Home layouts.
- Community playlists, all-time hits, music videos rows.
- The Home tab redesign (item 3) and the Mochy player and bottom sheets (items 5 and 6).

## Risks

- The hero and card pieces are large (hero 2,167 lines); adapting them to plain inputs may need trimming of features that depend on Mochy services (canvas playback, daily-discover recommendations). Trimmed features are listed in the plan, not dropped silently.
- A new install has no history: the screen must still look sensible with only the YouTube rows.
- Removing the mood grid removes a way to browse by mood from Explore (Home keeps its "Find your mood" row for now).
