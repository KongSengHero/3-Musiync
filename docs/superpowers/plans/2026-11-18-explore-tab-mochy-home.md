# Explore Tab: Mochy's Home Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the Explore tab's mood and genre grid with Mochy's Home design (hero carousel, then card rows and track grids), fed from BitChord's own data.

**Architecture:** New package `ui/explore/` in the app module. A pure `ExploreRows` builder turns BitChord data into an ordered list of rows (unit tested). Mochy's visual pieces are copied from a pinned Mochy checkout and adapted to plain inputs. `ExploreScreen` draws hero then rows and reuses the click handlers Home already has in `MainActivity`.

**Tech Stack:** Kotlin, Jetpack Compose, Coil 3.0.4, Haze 1.3.1, JUnit4.

Spec: `docs/superpowers/specs/2026-11-18-explore-tab-mochy-home-design.md`

## Global Constraints

- Layout: Mochy's "Mochyy" hero-carousel layout only. No Home style setting, no "Listen now" or "Hop in" layouts, no top glow (`HomeTopGlow` belongs only to those two layouts).
- Rows: every Mochy row BitChord has a data source for. Not built: community playlists, all-time hits, music videos / live shows.
- The mood and genre grid on Explore is removed. `AppRoute.Moods`, `MoodGridPage`, `playMood` stay (BitChord's Home still uses them).
- Copy Mochy's visuals; do NOT import Mochy's Room entities, Hilt view model, `HomeScreen.kt` as a whole, or any `com.mochyy` package name. Both repos are GPLv3: keep a header comment in every copied file naming the source file and commit.
- Not ported from `HeroCarousel.kt` (listed here so nothing is dropped silently): the gacha roller and everything after `GachaMinPool` (about lines 1409 to 2167), TV layout (`Tv*`, `isTvLayout`), landscape layout variants, canvas video artwork (`CanvasArtwork*`), daily-discover reasons and related-pick items, starter and playlist-pick items. The hero shows static covers.
- Package `io.musiync.app`; no new Gradle dependency; no change to `NavTab`, `NavConfig`, `AppSettings`.
- Gradle: tasks use the `Dev` flavor (`:app:compileDevDebugKotlin`, `:app:assembleDevDebug`, `:app:testDevDebugUnitTest`). In EVERY bash call that runs Gradle first run `export PATH="${PATH//\"/}"` (the user's Windows PATH has a stray quote that breaks the test JVM). Gradle runs are long: run in the background with a log file and poll for `EXIT=`. No device exists: UI behavior stays UNVERIFIED and must be reported as such. Never claim a build or tests pass without seeing the output.
- Test baseline before this plan: 1270 tests, 1 skipped, 17 failures, all `io.musiync.app.LocaleStringsTest.strings_containsAllBaseKeys[*]`. New strings must be added to EVERY `app/src/main/res/values*/strings.xml` (that test requires it), in English.
- Mochy reference checkout: repo `https://github.com/realidkroo/Mochy-Music.git`, commit `7e590802345329bb108d74f337af1ea9fe407d2a`, cloned read-only to a scratch directory (never committed into this repo). Referred to below as `$MOCHY`; Mochy source root `$MOCHY/app/src/main/kotlin/com/mochyy/mochymusic/`.

## File Structure

- Create `app/src/main/java/io/musiync/app/ui/explore/ExploreRows.kt`: row models and the pure builder.
- Create `app/src/test/java/io/musiync/app/ExploreRowsTest.kt`.
- Create `ui/explore/ExploreTokens.kt`, `ExploreCards.kt`, `RoundedHighlight.kt`, `RevealOnAppear.kt`: ported small pieces (sizes, text styles, section title, cover card, track row, press highlight, reveal and skeleton).
- Create `ui/explore/ExploreHero.kt`: ported hero carousel with a plain slide model.
- Create `ui/explore/ExploreScreen.kt`: the screen (replaces `sharedUi/.../ui/screens/ExploreScreen.kt`).
- Modify `app/.../ui/MainViewModel.kt`, `app/.../MainActivity.kt`, `app/src/main/res/values*/strings.xml`.
- Delete from `sharedUi/.../ui/screens/ExploreScreen.kt` the mood grid code (Task 5).

---

### Task 1: `ExploreRows` model and builder (TDD)

**Files:**
- Create: `app/src/main/java/io/musiync/app/ui/explore/ExploreRows.kt`
- Test: `app/src/test/java/io/musiync/app/ExploreRowsTest.kt`

**Interfaces:**
- Produces:
  - `enum class ExploreKind { SPEED_DIAL, RECENTLY_PLAYED, MOST_PLAYED, HISTORY, ARTISTS, YOUTUBE, YOUR_PLAYLISTS, FORGOTTEN_FAVORITES }`
  - `sealed interface ExploreRow { val id: String; val kind: ExploreKind }` with `data class Cards(override val id: String, override val kind: ExploreKind, val title: String?, val items: List<ShelfItem>, val circular: Boolean = false)` (`title` is non-null only for `YOUTUBE` rows) and `data class Tracks(override val id: String, override val kind: ExploreKind, val songs: List<Song>)`
  - `data class ExploreInput(val topPicks: List<TopPick>?, val homeShelves: List<HomeShelf>, val history: List<Song>, val likedSongs: List<Song>, val playlists: List<ShelfItem>, val artists: List<ShelfItem>, val speedDial: List<Song>, val mostPlayed: List<Song>)`
  - `object ExploreRows { const val MAX_ITEMS = 12; const val MAX_HERO = 5; const val MAX_YOUTUBE_ROWS = 6; fun hero(topPicks: List<TopPick>?): List<TopPick>; fun build(input: ExploreInput): List<ExploreRow> }`
  - `fun Song.toShelfItem(): ShelfItem`
- Row order: speed dial, recently played, most played, history, artists, YouTube shelves (at most `MAX_YOUTUBE_ROWS`, music-video shelves skipped), your playlists, forgotten favorites. Empty rows are dropped. Every row holds at most `MAX_ITEMS` items.
- Sources: speed dial = `speedDial.take(9)` as cards (what you play this month); recently played = `history.take(MAX_ITEMS)` as cards; most played = `mostPlayed` as a track grid; history = `history.drop(MAX_ITEMS)` as a track grid; forgotten favorites = `likedSongs` whose `videoId` is not in `history.take(50)`, as a track grid.

- [ ] **Step 1: Write the failing test.** Create `ExploreRowsTest.kt`:

```kotlin
package io.musiync.app

import io.musiync.app.data.model.HomeShelf
import io.musiync.app.data.model.ShelfItem
import io.musiync.app.data.model.ShelfLayout
import io.musiync.app.data.model.Song
import io.musiync.app.data.model.TopPick
import io.musiync.app.data.model.TopPickKind
import io.musiync.app.ui.explore.ExploreInput
import io.musiync.app.ui.explore.ExploreKind
import io.musiync.app.ui.explore.ExploreRow
import io.musiync.app.ui.explore.ExploreRows
import io.musiync.app.ui.explore.toShelfItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreRowsTest {
    private fun song(n: Int) = Song(videoId = "v$n", title = "t$n", artist = "a$n", thumbnailUrl = "u$n")
    private fun songs(range: IntRange) = range.map(::song)
    private fun item(n: Int) = ShelfItem(title = "i$n", subtitle = "s$n", thumbnailUrl = null, videoId = null, browseId = "b$n")
    private fun items(range: IntRange) = range.map(::item)
    private fun pick(n: Int) = TopPick(kind = TopPickKind.PERSONAL_STATION, title = "p$n")
    private fun input(
        topPicks: List<TopPick>? = null,
        homeShelves: List<HomeShelf> = emptyList(),
        history: List<Song> = emptyList(),
        likedSongs: List<Song> = emptyList(),
        playlists: List<ShelfItem> = emptyList(),
        artists: List<ShelfItem> = emptyList(),
        speedDial: List<Song> = emptyList(),
        mostPlayed: List<Song> = emptyList(),
    ) = ExploreInput(topPicks, homeShelves, history, likedSongs, playlists, artists, speedDial, mostPlayed)

    @Test
    fun noDataGivesNoRows() {
        assertTrue(ExploreRows.build(input()).isEmpty())
    }

    @Test
    fun heroIsEmptyWithoutTopPicksAndCapped() {
        assertTrue(ExploreRows.hero(null).isEmpty())
        assertTrue(ExploreRows.hero(emptyList()).isEmpty())
        assertEquals(ExploreRows.MAX_HERO, ExploreRows.hero((1..9).map(::pick)).size)
    }

    @Test
    fun rowsComeInMochyOrder() {
        val rows = ExploreRows.build(
            input(
                homeShelves = listOf(HomeShelf("Mixes", items(1..3))),
                history = songs(1..30),
                likedSongs = songs(100..105),
                playlists = items(1..3),
                artists = items(4..6),
                speedDial = songs(40..60),
                mostPlayed = songs(70..90),
            ),
        )
        assertEquals(
            listOf(
                ExploreKind.SPEED_DIAL, ExploreKind.RECENTLY_PLAYED, ExploreKind.MOST_PLAYED, ExploreKind.HISTORY,
                ExploreKind.ARTISTS, ExploreKind.YOUTUBE, ExploreKind.YOUR_PLAYLISTS, ExploreKind.FORGOTTEN_FAVORITES,
            ),
            rows.map { it.kind },
        )
    }

    @Test
    fun speedDialIsNineCardsAndOtherRowsAreCapped() {
        val rows = ExploreRows.build(input(speedDial = songs(1..30), mostPlayed = songs(1..30), playlists = items(1..30)))
        assertEquals(9, (rows.first { it.kind == ExploreKind.SPEED_DIAL } as ExploreRow.Cards).items.size)
        assertEquals(ExploreRows.MAX_ITEMS, (rows.first { it.kind == ExploreKind.MOST_PLAYED } as ExploreRow.Tracks).songs.size)
        assertEquals(ExploreRows.MAX_ITEMS, (rows.first { it.kind == ExploreKind.YOUR_PLAYLISTS } as ExploreRow.Cards).items.size)
    }

    @Test
    fun recentlyPlayedAndHistorySplitTheSameList() {
        val rows = ExploreRows.build(input(history = songs(1..20)))
        val recent = rows.first { it.kind == ExploreKind.RECENTLY_PLAYED } as ExploreRow.Cards
        val older = rows.first { it.kind == ExploreKind.HISTORY } as ExploreRow.Tracks
        assertEquals(songs(1..12).map { it.toShelfItem() }, recent.items)
        assertEquals(songs(13..20), older.songs)
    }

    @Test
    fun shortHistoryHasNoOlderHistoryRow() {
        val rows = ExploreRows.build(input(history = songs(1..5)))
        assertTrue(rows.none { it.kind == ExploreKind.HISTORY })
        assertTrue(rows.any { it.kind == ExploreKind.RECENTLY_PLAYED })
    }

    @Test
    fun newInstallWithOnlyYouTubeDataGetsOnlyYouTubeRows() {
        val rows = ExploreRows.build(input(homeShelves = listOf(HomeShelf("A", items(1..2)), HomeShelf("B", items(3..4)))))
        assertEquals(listOf(ExploreKind.YOUTUBE, ExploreKind.YOUTUBE), rows.map { it.kind })
        assertEquals(listOf("A", "B"), rows.map { (it as ExploreRow.Cards).title })
    }

    @Test
    fun youTubeRowsSkipVideoShelvesEmptyShelvesAndCapAtSix() {
        val shelves = listOf(
            HomeShelf("Videos", items(1..3), layout = ShelfLayout.VIDEO),
            HomeShelf("Empty", emptyList()),
        ) + (1..9).map { HomeShelf("S$it", items(1..2)) }
        val rows = ExploreRows.build(input(homeShelves = shelves))
        assertEquals(ExploreRows.MAX_YOUTUBE_ROWS, rows.size)
        assertEquals("S1", (rows.first() as ExploreRow.Cards).title)
    }

    @Test
    fun forgottenFavoritesAreLikedSongsNotInRecentHistory() {
        val rows = ExploreRows.build(input(history = songs(1..3), likedSongs = songs(1..6)))
        val forgotten = rows.first { it.kind == ExploreKind.FORGOTTEN_FAVORITES } as ExploreRow.Tracks
        assertEquals(songs(4..6), forgotten.songs)
    }

    @Test
    fun artistsAreCircularCards() {
        val rows = ExploreRows.build(input(artists = items(1..3)))
        assertTrue((rows.single() as ExploreRow.Cards).circular)
    }

    @Test
    fun rowIdsAreUnique() {
        val rows = ExploreRows.build(
            input(homeShelves = listOf(HomeShelf("A", items(1..2)), HomeShelf("A", items(3..4))), history = songs(1..20)),
        )
        assertEquals(rows.size, rows.map { it.id }.toSet().size)
    }
}
```

- [ ] **Step 2: Run it, expect a compile failure.**

```bash
export PATH="${PATH//\"/}"
./gradlew :app:testDevDebugUnitTest --tests 'io.musiync.app.ExploreRowsTest' 2>&1 | tail -15
```
Expected: FAIL, unresolved reference `ExploreRows` (save this output as RED evidence).

- [ ] **Step 3: Implement.** Create `ExploreRows.kt`:

```kotlin
package io.musiync.app.ui.explore

import io.musiync.app.data.model.HomeShelf
import io.musiync.app.data.model.ShelfItem
import io.musiync.app.data.model.ShelfLayout
import io.musiync.app.data.model.Song
import io.musiync.app.data.model.TopPick

enum class ExploreKind {
    SPEED_DIAL, RECENTLY_PLAYED, MOST_PLAYED, HISTORY, ARTISTS, YOUTUBE, YOUR_PLAYLISTS, FORGOTTEN_FAVORITES,
}

sealed interface ExploreRow {
    val id: String
    val kind: ExploreKind

    /** A row of cover cards. [title] is set only for YouTube rows, which carry their own heading. */
    data class Cards(
        override val id: String,
        override val kind: ExploreKind,
        val title: String?,
        val items: List<ShelfItem>,
        val circular: Boolean = false,
    ) : ExploreRow

    /** A grid of track rows. */
    data class Tracks(override val id: String, override val kind: ExploreKind, val songs: List<Song>) : ExploreRow
}

/** Everything the Explore tab is built from; all of it BitChord already loads. */
data class ExploreInput(
    val topPicks: List<TopPick>?,
    val homeShelves: List<HomeShelf>,
    /** Account history, newest first. */
    val history: List<Song>,
    val likedSongs: List<Song>,
    val playlists: List<ShelfItem>,
    val artists: List<ShelfItem>,
    /** Most played this month. */
    val speedDial: List<Song>,
    /** Most played of all time. */
    val mostPlayed: List<Song>,
)

fun Song.toShelfItem(): ShelfItem =
    ShelfItem(title = title, subtitle = artist, thumbnailUrl = thumbnailUrl, videoId = videoId, browseId = null)

/** Turns BitChord's data into Mochy's Home rows, in Mochy's order. Pure. */
object ExploreRows {
    const val MAX_ITEMS = 12
    const val MAX_HERO = 5
    const val MAX_YOUTUBE_ROWS = 6
    private const val SPEED_DIAL_ITEMS = 9
    private const val RECENT_WINDOW = 50

    fun hero(topPicks: List<TopPick>?): List<TopPick> = topPicks.orEmpty().take(MAX_HERO)

    fun build(input: ExploreInput): List<ExploreRow> = buildList {
        fun cards(id: String, kind: ExploreKind, items: List<ShelfItem>, title: String? = null, circular: Boolean = false) {
            if (items.isNotEmpty()) add(ExploreRow.Cards(id, kind, title, items.take(MAX_ITEMS), circular))
        }
        fun tracks(id: String, kind: ExploreKind, songs: List<Song>) {
            if (songs.isNotEmpty()) add(ExploreRow.Tracks(id, kind, songs.take(MAX_ITEMS)))
        }

        cards("speed_dial", ExploreKind.SPEED_DIAL, input.speedDial.take(SPEED_DIAL_ITEMS).map { it.toShelfItem() })
        cards("recently_played", ExploreKind.RECENTLY_PLAYED, input.history.take(MAX_ITEMS).map { it.toShelfItem() })
        tracks("most_played", ExploreKind.MOST_PLAYED, input.mostPlayed)
        tracks("history", ExploreKind.HISTORY, input.history.drop(MAX_ITEMS))
        cards("artists", ExploreKind.ARTISTS, input.artists, circular = true)
        input.homeShelves
            .filter { it.layout != ShelfLayout.VIDEO && it.items.isNotEmpty() }
            .take(MAX_YOUTUBE_ROWS)
            .forEachIndexed { index, shelf -> cards("youtube_$index", ExploreKind.YOUTUBE, shelf.items, title = shelf.title) }
        cards("your_playlists", ExploreKind.YOUR_PLAYLISTS, input.playlists)
        val recent = input.history.take(RECENT_WINDOW).mapTo(HashSet()) { it.videoId }
        tracks("forgotten_favorites", ExploreKind.FORGOTTEN_FAVORITES, input.likedSongs.filter { it.videoId !in recent })
    }
}
```

- [ ] **Step 4: Run, expect PASS.**

```bash
export PATH="${PATH//\"/}"
./gradlew :app:testDevDebugUnitTest --tests 'io.musiync.app.ExploreRowsTest' 2>&1 | tail -15
```
Expected: BUILD SUCCESSFUL; 10 tests pass (count them from `app/build/test-results/testDevDebugUnitTest/TEST-io.musiync.app.ExploreRowsTest.xml`). If `Song`, `ShelfItem`, `HomeShelf` or `TopPick` constructors differ from what the test uses, fix the TEST's constructors (not the behavior), and report it.

- [ ] **Step 5: Commit.**

```bash
git add app/src/main/java/io/musiync/app/ui/explore/ExploreRows.kt app/src/test/java/io/musiync/app/ExploreRowsTest.kt
git commit -m "feat: add ExploreRows, the Explore tab's row builder"
```
End the message with a blank line and `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

---

### Task 2: Port Mochy's small visual pieces

**Files:**
- Create: `app/src/main/java/io/musiync/app/ui/explore/ExploreTokens.kt`, `ExploreCards.kt`, `RoundedHighlight.kt`, `RevealOnAppear.kt`

**Interfaces:**
- Produces (all in package `io.musiync.app.ui.explore`, all `internal` or public as noted):
  - `val ExploreContentInset: Dp = 36.dp`, `val ExploreCardSpacing: Dp = 15.dp`, `val ExploreCardSize: Dp = 137.dp`, `val ExploreRowHeight: Dp = 54.dp`, `val ExploreCardCornerRadius: Dp` (Mochy's default value, see Step 2)
  - `@Composable fun ExploreSectionTitle(title: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null)`
  - `@Composable fun ExploreCoverCard(title: String, subtitle: String?, thumbnailUrl: String?, modifier: Modifier = Modifier, circular: Boolean = false)` (the caller adds `clickable`/`combinedClickable` through `modifier`)
  - `@Composable fun ExploreTrackRow(thumbnailUrl: String?, title: String, subtitle: String?, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier)`
  - `class RoundedHighlight(cornerRadius: Dp, spillX: Dp = 0.dp, spillY: Dp = 0.dp, color: Color = HighlightColor) : IndicationNodeFactory`
  - `val BoneColor`, `class RevealSeenState`, `@Composable fun rememberRevealSeenState()`, `fun Modifier.revealOnAppear(...)`, `@Composable fun ExploreSectionBones(modifier: Modifier = Modifier)`

- [ ] **Step 1: Get the Mochy reference.**

```bash
SCRATCH="C:/Users/ASUS/AppData/Local/Temp/claude/e68a67c793fcb9b1/3e8fc14c-97c5-4583-8551-998dbfbf4efc/scratchpad/ref"
mkdir -p "$SCRATCH" && cd "$SCRATCH"
[ -d mochy ] || git clone -q https://github.com/realidkroo/Mochy-Music.git mochy
git -C mochy checkout -q 7e590802345329bb108d74f337af1ea9fe407d2a
echo "MOCHY=$SCRATCH/mochy"
```
If that scratchpad path no longer exists, use any scratch directory outside the repo. Never commit it.

- [ ] **Step 2: Port, file by file.** Read each Mochy source file, copy the named declarations, and apply the substitutions below. Put this header comment at the top of every new file: `// Adapted from Mochy-Music (GPLv3): ui/component/<SourceFile>.kt @ 7e59080`.

| New file | Copy from Mochy file | Declarations |
|---|---|---|
| `RoundedHighlight.kt` | `ui/component/TouchFeedback.kt` | `HighlightColor`, `RoundedHighlight`, `RoundedHighlightNode` (the whole indication) |
| `RevealOnAppear.kt` | `ui/component/RevealOnAppear.kt` (220 lines) | `BoneColor`, `RevealSeenState`, `rememberRevealSeenState`, `Modifier.revealOnAppear`, `BonesHost` and what they need; skip anything that reads `LaunchRise`/`ui.launch` |
| `ExploreTokens.kt` | `ui/component/HomeCards.kt` lines 56-100 | `HomeContentInset`→`ExploreContentInset` (36.dp), `HomeCardSpacing`→`ExploreCardSpacing` (15.dp), `HomeRowHeight`→`ExploreRowHeight` (54.dp), text styles `HomeCardTitleStyle`, `HomeCardSubtitleStyle`, `HomeTracking`, section-title style (the `TextStyle(...)` blocks at lines 70-99, 24 sp bold section title), `ExploreCardSize = 137.dp`, `ExploreCardCornerRadius` = the default of Mochy's `var HomeCardCornerRadius` (find it with `grep -rn "var HomeCardCornerRadius" $MOCHY/app/src/main/kotlin`, copy its initial value) |
| `ExploreCards.kt` | `ui/component/HomeCards.kt` | `HomeSectionTitle` (134-200), `HomeCoverCard` (the `isPlaying: () -> Boolean` overload, 223-310), `HomeTrackRow` (the `isPlaying: () -> Boolean` overload, 415-510), `HomeSectionBones` (513-546) |

Substitutions to apply everywhere in the copied code:

| Mochy | BitChord |
|---|---|
| `package com.mochyy.mochymusic.ui.component` | `package io.musiync.app.ui.explore` |
| any `com.mochyy.mochymusic.*` import | delete it; if the symbol is one of the above table's declarations, it is now in the same package |
| `InterFontFamily` in a `TextStyle` | delete the `fontFamily = ...` line (the app theme's font applies) |
| `LocalGridItemSize` / `GridItemSize` / `homeCardSize()` | the constant `ExploreCardSize` |
| `ItemThumbnail(...)` | `coil3.compose.AsyncImage(model = thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())` on top of the `BoneColor` background the card already draws |
| `Modifier.homeSharedElement(...)`, `sharedElementKey`, `coverModifier`, `songId` badge, `rank`, `badges`, `cover` slot, `isActive`, `isPlaying` | delete the parameter and its uses (the plan's component interfaces above are the final signatures) |
| `onMoreClick` button in the track row | delete (long press opens the menu, as in BitChord) |
| `HomeCardCornerRadius` | `ExploreCardCornerRadius` |
| `RoundedHighlight` / `HomeCardHighlight` etc. | the ported `RoundedHighlight` in this package |
| `R.string.*` / `stringResource` for content descriptions | delete or use `null` |
| `HomeSectionTitle` parameters `label`, `thumbnail` | delete; keep `title` and `onClick` and the chevron if the original draws one |

- [ ] **Step 3: Compile.**

```bash
export PATH="${PATH//\"/}"
./gradlew :app:compileDevDebugKotlin 2>&1 | tail -25
```
Expected: BUILD SUCCESSFUL. Fix unresolved references by deleting the Mochy-specific usage (never by adding a Mochy dependency). The visuals cannot be viewed here: UNVERIFIED on screen.

- [ ] **Step 4: Commit.**

```bash
git add app/src/main/java/io/musiync/app/ui/explore
git commit -m "feat: port Mochy's Home cards, section title, track row and reveal"
```
End the message with a blank line and `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

---

### Task 3: Port Mochy's hero carousel

**Files:**
- Create: `app/src/main/java/io/musiync/app/ui/explore/ExploreHero.kt`

**Interfaces:**
- Consumes: `RoundedHighlight`, `BoneColor` (Task 2).
- Produces:
  - `data class HeroSlide(val key: String, val title: String, val subtitle: String, val imageUrl: String?, val actionLabel: String)`
  - `@Composable fun ExploreHero(slides: List<HeroSlide>, loading: Boolean, onSlideClick: (index: Int) -> Unit, onSlideLongClick: (index: Int) -> Unit, scrollProgress: () -> Float, modifier: Modifier = Modifier)`
  - `@Composable fun ExploreHeroBones(modifier: Modifier = Modifier)`
  - `@Composable fun exploreHeroHeight(): Dp`

- [ ] **Step 1: Read the source.** In `$MOCHY/app/src/main/kotlin/com/mochyy/mochymusic/ui/component/HeroCarousel.kt` read: constants and `heroHeight()` (lines 161-215), `HeroLabel` and `HeroCarouselItem` (220-246), `HeroCarousel` (578-643), `HeroPager` (645-872), `HeroPage` (877-928), `HeroMedia` (929-1030), `HeroBlurBand` (1072-1112), `HeroScrims` (1113-1136), `heroScrimBlack`, `HeroText` (1170-1202), `HeroLabelLine` (1203-1236), `HeroPill` (1245-1319), `heroGlyphSwap`/`heroLabelSwap` (1320-1330), `heroTuck` (1331-1340), `HeroCarouselBones` (1341-1357), `QuietHero` (1358-1382), `HeroBones` (1383-1408), and `ScrollAwayCover` from `ui/component/ScrollAwayCover.kt` (159 lines).

- [ ] **Step 2: Write `ExploreHero.kt`** from those pieces with the same header comment as Task 2 (source files `HeroCarousel.kt` and `ScrollAwayCover.kt` @ 7e59080), keeping Mochy's constants and drawing code (height fraction `HeroHeightFraction = 0.6f`, peek pages, 5.5 s auto-advance, slide easing, scrims, blur band, text, pill) and these changes:

| In Mochy | In `ExploreHero.kt` |
|---|---|
| `HeroCarouselItem` sealed interface and all item classes (`KeepListeningItem`, `DiscoverItem`, `RelatedPickItem`, `ListeningPickItem`, `GachaItem`, `PlaylistPickItem`, `StarterItem`, `StarterSongItem`) | one `HeroSlide` data class (above); `HeroPage` reads `title`, `subtitle`, `imageUrl`, `actionLabel` |
| `HeroCarousel(keepListening, lastPlayedSong, dailyDiscover, playerConnection, navController, ...)` | `ExploreHero(slides, loading, onSlideClick, onSlideLongClick, scrollProgress)`; `heroCarouselItems(...)`, `extraHeroPicks`, `interleave`, `discoverReasons`, `sharedArtist`, `playOrOpen` are deleted |
| `PlayerConnection` play/pause state in `HeroPill` | the pill is a plain button showing `actionLabel`; tapping it calls `onSlideClick(index)`; a long press on the page calls `onSlideLongClick(index)` |
| `HeroMedia` canvas video (`CanvasArtworkPlayer`, `CanvasArtworkPlaybackCache`, `normalizeCanvas*`), `LocalHeroPeek` TV logic | static cover only: `coil3.compose.AsyncImage` of `imageUrl` with `BoneColor` background |
| `TvHeroArt`, `TvHeroScrims`, `Tv*` constants, `isTvLayout`, `isWideLayout`, `isLandscapeWindow`, `LandscapeHero*` | deleted; portrait layout only |
| gacha (`GachaItem`, `GachaPage`, `Gacha*`, `GachaSounds`, AGSL mesh, `UnitShader`, `createAgslShader`, `HeroPillKind.Roll/Rolling`) | deleted entirely |
| `rememberPreference(DisableBlurKey ...)`, `LocalBlurQuality`, `rememberElementBlurAvailable` in `ScrollAwayCover` and the blur band | use BitChord's `AppSettings.reduceDynamicBlur` (read it as `val reduceBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()`); when true, skip the blur and keep the scrim gradients |
| `RevealWhenLoaded(data, bones) { ... }` | `if (loading && slides.isEmpty()) HeroBones() else if (slides.isEmpty()) QuietHero() else HeroPager(...)`; no reveal animation helper needed here |
| string resources used by `QuietHero` | none: draw the quiet state with no text |

- [ ] **Step 3: Compile.**

```bash
export PATH="${PATH//\"/}"
./gradlew :app:compileDevDebugKotlin 2>&1 | tail -25
```
Expected: BUILD SUCCESSFUL. As in Task 2, remove Mochy-specific usages instead of adding dependencies. Report the line count of `ExploreHero.kt` and the list of anything else you removed. Hero behavior (swipe, auto-advance, scroll-away) is UNVERIFIED on screen.

- [ ] **Step 4: Commit.**

```bash
git add app/src/main/java/io/musiync/app/ui/explore/ExploreHero.kt
git commit -m "feat: port Mochy's hero carousel with static covers"
```
End the message with a blank line and `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

---

### Task 4: The Explore screen and its wiring

**Files:**
- Create: `app/src/main/java/io/musiync/app/ui/explore/ExploreScreen.kt`
- Modify: `app/src/main/java/io/musiync/app/ui/MainViewModel.kt`, `app/src/main/java/io/musiync/app/MainActivity.kt`, `app/src/main/res/values/strings.xml` and every `app/src/main/res/values-*/strings.xml`

**Interfaces:**
- Consumes: `ExploreRows`, `ExploreInput`, `ExploreRow`, `ExploreKind`, `HeroSlide`, `ExploreHero`, `ExploreSectionTitle`, `ExploreCoverCard`, `ExploreTrackRow`, `ExploreSectionBones`, `rememberRevealSeenState`, `Modifier.revealOnAppear`, `ExploreContentInset`, `ExploreCardSpacing`.
- Produces: `@Composable fun ExploreScreen(rows: List<ExploreRow>, hero: List<TopPick>, loading: Boolean, listState: LazyListState, refreshing: Boolean, onRefresh: () -> Unit, pullState: PullToRefreshState, contentPadding: PaddingValues, onItemClick: (ShelfItem, String) -> Unit, onItemLongPress: (ShelfItem) -> Unit, onSongClick: (List<Song>, Int, String) -> Unit, onSongLongPress: (Song) -> Unit, onTopPickClick: (TopPick, String) -> Unit, onTopPickLongPress: (TopPick) -> Unit, modifier: Modifier = Modifier)`.

- [ ] **Step 1: Read the existing pieces you must reuse.** Read `sharedUi/src/jvmSharedMain/kotlin/io/musiync/app/ui/screens/HomeScreen.kt` (parameters at the top, how it draws a `PullToRefreshBox` or the refresh indicator with `refreshing`/`onRefresh`/`pullState`, and how `onTopPickClick`/`onTopPickLongPress` are shaped), and in `MainActivity.kt` the `TAB_HOME -> HomeScreen(` call (handlers `onItemClick`, `onItemLongPress`, `openTopPick`, the `onTopPickLongPress` lambda) and the `TAB_EXPLORE -> ...` branch you replace. Reuse exactly these handlers; do not write new play/open code.

- [ ] **Step 2: Strings.** Check which of these exist: `grep -n 'name="history"\|name="library"' app/src/main/res/values/strings.xml`. Add to `values/strings.xml` the keys that do not exist (English): `explore_speed_dial` "Speed dial", `explore_recently_played` "Recently played", `explore_most_played` "Most played", `explore_history` "History" (skip if `history` is reused), `explore_artists` "Artists", `explore_your_playlists` "Your playlists", `explore_forgotten_favorites` "Don't forget these songs", `explore_hero_listen` "Listen". Then append the same lines to EVERY `values-*/strings.xml` before `</resources>` with a loop like:

```bash
for f in app/src/main/res/values-*/strings.xml; do
  sed -i 's#</resources>#    <string name="explore_speed_dial">Speed dial</string>\n    <string name="explore_recently_played">Recently played</string>\n    <string name="explore_most_played">Most played</string>\n    <string name="explore_history">History</string>\n    <string name="explore_artists">Artists</string>\n    <string name="explore_your_playlists">Your playlists</string>\n    <string name="explore_forgotten_favorites">Don'"'"'t forget these songs</string>\n    <string name="explore_hero_listen">Listen</string>\n</resources>#' "$f"
done
```
(adjust the list to exactly the keys you added to the base file). In XML, an apostrophe must be written `\'`: use `Don\'t` in all files.

- [ ] **Step 3: View model state.** In `MainViewModel.kt` keep `Feed.EXPLORE` and `onExploreShown`/`loadExplore` as the trigger, but make the feed what Explore shows now. Expose:

```kotlin
private val listeningSummaries =
    MutableStateFlow<Pair<ReplaySummary?, ReplaySummary?>>(null to null)

private suspend fun reloadListeningSummaries() {
    listeningSummaries.value =
        ListeningStats.summary(ReplayPeriod.THIS_MONTH) to ListeningStats.summary(ReplayPeriod.ALL_TIME)
}

val exploreInput: StateFlow<ExploreInput> = combine(
    topPicks, home, history, library, listeningSummaries,
) { picks, homeState, historyState, libraryState, summaries ->
    val libraryData = (libraryState as? UiState.Success)?.data
    ExploreInput(
        topPicks = picks,
        homeShelves = (homeState as? UiState.Success)?.data.orEmpty(),
        history = (historyState as? UiState.Success)?.data.orEmpty(),
        likedSongs = libraryData?.likedSongs.orEmpty(),
        playlists = libraryData?.shelves?.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }?.items.orEmpty(),
        // "Artists" is the title YtMusicRepository gives the library's artists feed (LIBRARY_FEEDS).
        artists = libraryData?.shelves?.firstOrNull { it.title == "Artists" }?.items.orEmpty(),
        speedDial = summaries.first?.songs.orEmpty().map { it.song },
        mostPlayed = summaries.second?.songs.orEmpty().map { it.song },
    )
}.stateIn(
    viewModelScope,
    SharingStarted.WhileSubscribed(5_000),
    ExploreInput(null, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
)
```
Call `viewModelScope.launch { reloadListeningSummaries() }` from `onExploreShown()` and from the Explore branch of `refresh(Feed)`. `loadExplore()` must also load history (`loadHistory()`), the library and top picks if they are not loaded yet (use the existing `refresh(Feed.X)` / `loadHistory()` calls, not new network code). Add the imports `ListeningStats`, `ReplayPeriod`, `ReplaySummary` (package `io.musiync.app.data.stats`), `ExploreInput`, and `combine`/`stateIn`/`SharingStarted` if missing. Remove nothing yet from the mood flow (Task 5).

- [ ] **Step 4: Write `ExploreScreen.kt`.** A `LazyColumn` with `state = listState`, `contentPadding = contentPadding`, pull-to-refresh as Home does, and:
  1. First item: `ExploreHero(slides = hero.map { it.toSlide() }, loading = loading, onSlideClick = { onTopPickClick(hero[it], hero[it].title) }, onSlideLongClick = { onTopPickLongPress(hero[it]) }, scrollProgress = { if (listState.firstVisibleItemIndex == 0) (listState.firstVisibleItemScrollOffset / heroHeightPx).coerceIn(0f, 1f) else 1f })` with `val heroHeightPx = with(LocalDensity.current) { exploreHeroHeight().toPx() }` declared above the `LazyColumn`, where `TopPick.toSlide()` = `HeroSlide(key = title + kind.name, title = title.ifBlank { subtitle }, subtitle = if (title.isBlank()) "" else subtitle, imageUrl = images.firstOrNull(), actionLabel = stringResource(R.string.explore_hero_listen))`.
  2. For each `ExploreRow`: a title item (`ExploreSectionTitle(title)`, with `title` from the `ExploreKind` string resources above, or `row.title` for YOUTUBE) and a content item: for `Cards`, a `LazyRow` with `horizontalArrangement = Arrangement.spacedBy(ExploreCardSpacing)` and `contentPadding = PaddingValues(horizontal = ExploreContentInset)` of `ExploreCoverCard(...)` wrapped in `Modifier.combinedClickable(onClick = { onItemClick(item, title) }, onLongClick = { onItemLongPress(item) })` and `.revealOnAppear(...)`; for `Tracks`, two-column grid of `ExploreTrackRow` (chunk the songs into pairs inside a `Row` with `Modifier.weight(1f)`), `onClick = { onSongClick(row.songs, index, title) }`, `onLongClick = { onSongLongPress(song) }`.
  3. Loading with no rows yet: `ExploreSectionBones()` twice. No rows and not loading: a centered `Text(stringResource(R.string.nothing_to_explore))` (this string exists).
  Use `key = row.id` for row items.

- [ ] **Step 5: Wire it in `MainActivity.kt`.** Replace the whole `TAB_EXPLORE -> selectedMoodGenre?.let { ... } ?: ExploreScreen(...)` branch with `TAB_EXPLORE -> ExploreScreen(...)` passing: `rows = ExploreRows.build(exploreInput)` (via `remember(exploreInput)`), `hero = ExploreRows.hero(exploreInput.topPicks)`, `loading` = true while the home, history or library states are `UiState.Loading` and rows are empty, `listState = exploreListState`, `refreshing = MainViewModel.Feed.EXPLORE in refreshing`, `onRefresh = { viewModel.refresh(MainViewModel.Feed.EXPLORE) }`, `pullState = explorePull`, `contentPadding = listPadding`, and the click handlers copied from the Home call: `onItemClick`, `onItemLongPress`, `onTopPickClick = openTopPick`, `onTopPickLongPress`, `onSongClick = { songs, index, title -> playFrom(songs, index, QueueSource(title, PlaybackSourceType.EXPLORE)) }`, `onSongLongPress = { openSongMenu(it) }`. Add the import for `io.musiync.app.ui.explore.ExploreScreen` and `ExploreRows`; remove the now-unused import of the sharedUi `ExploreScreen`. Keep `exploreListState` and `explorePull`. `currentListState` and `currentFeed` already map the Explore tab.

- [ ] **Step 6: Build and test.**

```bash
export PATH="${PATH//\"/}"
./gradlew :app:compileDevDebugKotlin 2>&1 | tail -20
./gradlew :app:assembleDevDebug 2>&1 | tail -10
./gradlew :app:testDevDebugUnitTest 2>&1 | tail -15
```
Expected: compile and assemble succeed; tests: 1280 total (1270 + 10 `ExploreRowsTest`), 1 skipped, 17 failures all `LocaleStringsTest`, none of whose messages list a new `explore_*` key as missing. Sum counts from `app/build/test-results/testDevDebugUnitTest/*.xml`.

- [ ] **Step 7: Commit.**

```bash
git add app/src/main/java/io/musiync/app app/src/main/res
git commit -m "feat: Explore tab shows Mochy's Home, fed from BitChord data"
```
End the message with a blank line and `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

---

### Task 5: Remove the mood and genre grid from Explore

**Files:**
- Modify: `sharedUi/src/jvmSharedMain/kotlin/io/musiync/app/ui/screens/ExploreScreen.kt`, `app/src/main/java/io/musiync/app/ui/MainViewModel.kt`, `app/src/main/java/io/musiync/app/MainActivity.kt`

- [ ] **Step 1: Find every use.** Run:

```bash
git grep -n "selectedMoodGenre\|openMoodGenre\|closeMoodGenre\|moodGenreShelves\|MoodGenrePlaylistsScreen\|MoodGenreRow\|MoodGenreCard\|MoodGenreSleeve\|moodGenreListState\|loadMoodGenreArtwork\|\.explore\b\|_explore\|MoodGenreSection" -- app sharedUi shared
```
Decide per symbol: used only by the old Explore grid (delete) or also by Home or elsewhere (keep). `AppRoute.Moods`, `MoodGridPage`, `playMood` and `onMoodsShowAll` stay. `MoodGenreSleeve` may be used by the Moods page: keep it if so.

- [ ] **Step 2: Delete** the old `ExploreScreen`, `MoodGenreRow`, `MoodGenreCard`, `ExploreSkeletonRows`, `MoodGenrePlaylistsScreen` and helpers that only they use from `ui/screens/ExploreScreen.kt` (delete the file if nothing remains); in `MainViewModel` delete `_explore`/`explore`, `_selectedMoodGenre`/`selectedMoodGenre`, `_moodGenreShelves`/`moodGenreShelves`, `openMoodGenre`, `closeMoodGenre`, `loadMoodGenreArtwork` and the explore loading in `loadExplore` if unused; in `MainActivity` remove the `selectedMoodGenre` collection, `moodGenreListState`, the mood branch of the title `when`, and the `viewModel.closeMoodGenre()` calls in tab and back handlers (including `selectTab`/`onTabSelected`/`goBack` and the `LaunchedEffect` that closes it when a tab is switched off), plus `selectedMoodGenre != null` in `canGoBack`, `onBack`, `scrolled` and `accessory` conditions. Simplify each expression to what is left; do not leave dead branches.

- [ ] **Step 3: Build and test** as in Task 4 Step 6. Expected: BUILD SUCCESSFUL, 1280 tests / 1 skipped / 17 failures (same 17), and `git grep -n "selectedMoodGenre\|openMoodGenre\|closeMoodGenre\|MoodGenrePlaylistsScreen" -- app sharedUi shared` prints nothing.

- [ ] **Step 4: Commit.**

```bash
git add -A -- app sharedUi shared
git commit -m "refactor: remove the Explore mood and genre grid"
```
End the message with a blank line and `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

---

### Task 6: Final verification

- [ ] **Step 1: Full checks.**

```bash
export PATH="${PATH//\"/}"
./gradlew :app:assembleDevDebug 2>&1 | tail -5
./gradlew :app:testDevDebugUnitTest 2>&1 | tail -5
git grep -nI "com\.mochyy" -- . ':!docs/superpowers'
```
Expected: assemble succeeds; 1280 tests / 1 skipped / 17 failures (same `LocaleStringsTest` 17, none naming the `explore_*` keys); the grep prints only header comments naming the Mochy source path (these are fine) and no import or package line.

- [ ] **Step 2: Report** what passed, what was not run, and every Mochy feature trimmed (gacha, TV, canvas video, landscape layouts, starter and playlist-pick hero items, daily-discover reasons), the three rows not built, and that all layout and animation behavior is unverified without a device.
