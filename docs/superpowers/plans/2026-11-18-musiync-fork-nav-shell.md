# Musiync Fork + Navigation Shell Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fork BitChord into an Android-phone-only app named Musiync (`io.musiync.app`) with a user-customizable bottom bar and a search pill in the top bar that opens a Musiync-style search flow.

**Architecture:** Refactor BitChord in place. Bottom bar keeps taking a `List<BottomTab>`; it is now built from a persisted, validated ordered list of `NavTab`. Search stops being a tab and becomes an `AppRoute.Search(query)` page on the existing `AppNavigator` stack. New code lives in `ui/shell/`.

**Tech Stack:** Kotlin, Jetpack Compose, Gradle (JDK 21, Android SDK via `ANDROID_HOME`), JUnit4.

Spec: `docs/superpowers/specs/2026-11-18-musiync-fork-nav-shell-design.md`

## Global Constraints

- Android phone only: Gradle includes `:shared`, `:sharedUi`, `:app`.
- Package and `applicationId` and `namespace`: `io.musiync.app` (debug flavor `io.musiync.app.dev`). App name: `Musiync`.
- Tabs: `NavTab` = `HomeFeed`, `Explore`, `Library`, `Star`. Default bar order `[HomeFeed, Explore, Star, Library]`. Min 2 tabs, max = number of `NavTab` entries (4), no duplicates; bad stored value falls back to default.
- Search is not a tab. Pill on every tab; tap opens search page; every submitted search pushes a new results page; Back returns.
- Search history: last 50, de-duplicated, newest first.
- GPLv3 stays. Do not copy Namida or Grayjay code.
- Never claim build or tests pass unless the command was run and its output seen.
- Commands use Git Bash from the repo root `D:\ZenzenLife\AI_Projects\Musyinc`. After Task 3 the source root is `app/src/main/java/io/musiync/app/` (before it, `.../com/music/bitchord/`).

## Plan-time deviations from the spec (confirmed by reading the code)

1. `app/build.gradle.kts` adds `wearos/protocol` as a source dir. Keep `wearos/protocol/`; delete the rest of `wearos/`. Gradle no longer includes `:wearos`; the app's APK bundling for it is guarded by `findProject(":wearos") != null` and goes inert.
2. Reorder UI is up/down buttons, not drag. Max tabs is 4 (pool size), not 5.
3. Existing search history cap is 20; Task 6 raises it to 50.

## File Structure

- Create `app/src/main/java/io/musiync/app/ui/shell/NavTab.kt`: the tab enum.
- Create `app/src/main/java/io/musiync/app/ui/shell/NavConfig.kt`: validation, encode/decode, toggle, move.
- Create `app/src/main/java/io/musiync/app/ui/shell/NavBarEditor.kt`: settings page body for picking and ordering tabs.
- Create `app/src/main/java/io/musiync/app/ui/shell/SearchPill.kt`: tappable pill for the top bar.
- Create `app/src/main/java/io/musiync/app/ui/shell/StarPlaceholder.kt`: "Coming soon" page.
- Create `app/src/test/java/io/musiync/app/NavConfigTest.kt`.
- Modify `AppSettings.kt`, `AppNavigator.kt`, `SearchHistory.kt`, `MainActivity.kt`, `SettingsSheet.kt`, `app/src/main/res/values/strings.xml`, `settings.gradle.kts`.

---

### Task 1: Bootstrap the repo and get a baseline

**Files:** none changed except git metadata.

- [ ] **Step 1: Init git and fetch BitChord**

```bash
cd /d/ZenzenLife/AI_Projects/Musyinc
git init -b main
git remote add upstream https://github.com/kushagrasinghx/BitChord.git
git fetch upstream main
git checkout -B main upstream/main
git status --short
```
Expected: `docs/superpowers/` shows as untracked, nothing else. If checkout refuses because of untracked-file collisions, stop and report.

- [ ] **Step 2: Baseline build (may take 10+ minutes; run in background)**

```bash
./gradlew :app:assembleDevDebug 2>&1 | tail -30
```
Expected: `BUILD SUCCESSFUL`. If it fails on NDK/CMake, install the missing SDK component named in the error only after asking the user, then rerun. Record the outcome; later tasks assume this passes.

- [ ] **Step 3: Baseline unit tests**

```bash
./gradlew :app:testDevDebugUnitTest 2>&1 | tail -30
```
Record how many tests pass and any that already fail. Pre-existing failures are not ours to fix; list them in the task report.

- [ ] **Step 4: Commit the docs**

```bash
git add docs/superpowers
git commit -m "docs: add Musiync nav shell spec and plan"
```

---

### Task 2: Phone-only trim

**Files:**
- Modify: `settings.gradle.kts`
- Delete: `tv/`, `web/`, `wearos/` except `wearos/protocol/`

- [ ] **Step 1: Remove the modules from Gradle**

In `settings.gradle.kts`, inside `if (androidSdk != null && file(androidSdk).isDirectory) {`, the block must become:

```kotlin
if (androidSdk != null && file(androidSdk).isDirectory) {
    include(":app")
```
(delete `include(":tv")` and `include(":wearos")`; leave the `else` branch as is).

- [ ] **Step 2: Delete the folders**

```bash
git rm -rq tv web
git ls-files wearos | grep -v '^wearos/protocol/' | xargs git rm -q
ls wearos
```
Expected: `ls wearos` prints only `protocol`.

- [ ] **Step 3: Verify**

```bash
./gradlew :app:assembleDevDebug 2>&1 | tail -15
```
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add -A
git commit -m "chore: drop tv, wearos and web targets, keep wearos/protocol"
```

---

### Task 3: Rename to Musiync (`io.musiync.app`)

**Files:** every tracked file containing the old id; source folders; `app_name` strings.

- [ ] **Step 1: Move package folders**

```bash
for d in $(find app shared sharedUi wearos -type d -path '*/com/music/bitchord' 2>/dev/null); do
  parent="${d%/com/music/bitchord}"
  mkdir -p "$parent/io/musiync"
  git mv "$d" "$parent/io/musiync/app"
done
find app shared sharedUi wearos -type d -path '*/com/music' -empty -delete 2>/dev/null
git status --short | head -5
```
Expected: renames only.

- [ ] **Step 2: Replace the id in file contents (dev id first, then JNI and slash forms)**

```bash
FILES=$(git grep -lI -e 'com\.music\.bitchord' -e 'com/music/bitchord' -e 'com_music_bitchord' -e 'com\.dev\.bitchord' -- . ':!docs/superpowers')
echo "$FILES" | xargs sed -i \
  -e 's/com\.dev\.bitchord/io.musiync.app.dev/g' \
  -e 's/com\.music\.bitchord/io.musiync.app/g' \
  -e 's#com/music/bitchord#io/musiync/app#g' \
  -e 's/com_music_bitchord/io_musiync_app/g'
git grep -nI -e 'com\.music\.bitchord' -e 'com/music/bitchord' -e 'com_music_bitchord' -e 'com\.dev\.bitchord' -- . ':!docs/superpowers' | head
```
Expected: no output from the last command.

- [ ] **Step 3: Rename the app label in every locale**

```bash
git grep -lI 'name="app_name"' -- 'app/src/main/res' | xargs sed -i 's#\(<string name="app_name"[^>]*>\)[^<]*#\1Musiync#'
git grep -n 'name="app_name"' -- app/src/main/res | head -5
```
Expected: lines now read `Musiync`.

- [ ] **Step 4: Verify identifiers**

```bash
grep -n 'applicationId\|namespace' app/build.gradle.kts
```
Expected: `namespace = "io.musiync.app"`, `applicationId = "io.musiync.app"`, dev flavor `io.musiync.app.dev`.

- [ ] **Step 5: Build and test**

```bash
./gradlew :app:assembleDevDebug :app:testDevDebugUnitTest 2>&1 | tail -30
```
Expected: build succeeds; test result equals the Task 1 baseline.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "refactor: rename package and app to Musiync (io.musiync.app)"
```

---

### Task 4: `NavTab` and `NavConfig` (TDD)

**Files:**
- Create: `app/src/main/java/io/musiync/app/ui/shell/NavTab.kt`
- Create: `app/src/main/java/io/musiync/app/ui/shell/NavConfig.kt`
- Test: `app/src/test/java/io/musiync/app/NavConfigTest.kt`

**Interfaces:**
- Produces: `enum class NavTab(val id: Int, val key: String)` with `companion fun fromKey(key: String): NavTab?`. `object NavConfig { val DEFAULT: List<NavTab>; const val MIN_TABS: Int; val MAX_TABS: Int; fun isValid(List<NavTab>): Boolean; fun encode(List<NavTab>): String; fun decode(String?): List<NavTab>; fun toggle(List<NavTab>, NavTab): List<NavTab>; fun move(List<NavTab>, from: Int, to: Int): List<NavTab> }`.
- `NavTab.id` equals BitChord's old tab ints: HomeFeed 0, Explore 1, Library 2, Star 3.

- [ ] **Step 1: Write the failing test**

```kotlin
package io.musiync.app

import io.musiync.app.ui.shell.NavConfig
import io.musiync.app.ui.shell.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavConfigTest {
    @Test
    fun defaultIsHomeExploreStarLibrary() {
        assertEquals(listOf(NavTab.HomeFeed, NavTab.Explore, NavTab.Star, NavTab.Library), NavConfig.DEFAULT)
        assertTrue(NavConfig.isValid(NavConfig.DEFAULT))
    }

    @Test
    fun idsKeepTheOldTabNumbers() {
        assertEquals(0, NavTab.HomeFeed.id)
        assertEquals(1, NavTab.Explore.id)
        assertEquals(2, NavTab.Library.id)
        assertEquals(3, NavTab.Star.id)
    }

    @Test
    fun decodeNullOrBlankFallsBack() {
        assertEquals(NavConfig.DEFAULT, NavConfig.decode(null))
        assertEquals(NavConfig.DEFAULT, NavConfig.decode(""))
    }

    @Test
    fun decodeReadsAValidOrderedList() {
        assertEquals(listOf(NavTab.Library, NavTab.Explore), NavConfig.decode("library,explore"))
    }

    @Test
    fun decodeRejectsUnknownDuplicateAndTooShort() {
        assertEquals(NavConfig.DEFAULT, NavConfig.decode("library,bogus"))
        assertEquals(NavConfig.DEFAULT, NavConfig.decode("library,library"))
        assertEquals(NavConfig.DEFAULT, NavConfig.decode("library"))
    }

    @Test
    fun encodeRoundTrips() {
        val tabs = listOf(NavTab.Star, NavTab.HomeFeed, NavTab.Library)
        assertEquals(tabs, NavConfig.decode(NavConfig.encode(tabs)))
    }

    @Test
    fun toggleOffKeepsTheMinimum() {
        val two = listOf(NavTab.HomeFeed, NavTab.Explore)
        assertEquals(two, NavConfig.toggle(two, NavTab.Explore))
        assertEquals(
            listOf(NavTab.HomeFeed, NavTab.Explore, NavTab.Library),
            NavConfig.toggle(NavConfig.DEFAULT, NavTab.Star),
        )
    }

    @Test
    fun toggleOnAppendsAndRespectsTheMaximum() {
        val three = listOf(NavTab.HomeFeed, NavTab.Explore, NavTab.Library)
        assertEquals(three + NavTab.Star, NavConfig.toggle(three, NavTab.Star))
        // A full bar has no tab left to add, so toggling a shown tab only removes it.
        assertTrue(NavConfig.isValid(NavConfig.DEFAULT))
        assertFalse(NavConfig.isValid(NavConfig.DEFAULT + NavTab.Star))
    }

    @Test
    fun moveReorders() {
        assertEquals(
            listOf(NavTab.Explore, NavTab.HomeFeed, NavTab.Star, NavTab.Library),
            NavConfig.move(NavConfig.DEFAULT, 0, 1),
        )
        assertEquals(NavConfig.DEFAULT, NavConfig.move(NavConfig.DEFAULT, 0, -1))
        assertEquals(NavConfig.DEFAULT, NavConfig.move(NavConfig.DEFAULT, 3, 4))
    }
}
```

- [ ] **Step 2: Run to verify it fails**

```bash
./gradlew :app:testDevDebugUnitTest --tests 'io.musiync.app.NavConfigTest' 2>&1 | tail -15
```
Expected: FAIL, unresolved reference `NavConfig`.

- [ ] **Step 3: Implement**

`NavTab.kt`:

```kotlin
package io.musiync.app.ui.shell

/**
 * A destination the bottom bar can show. [id] is what the shell stores as the
 * selected tab and must never change: it is the old BitChord tab number
 * (Home 0, Explore 1, Library 2), with Star taking the slot Search left.
 * [key] is what is persisted.
 */
enum class NavTab(val id: Int, val key: String) {
    HomeFeed(0, "home_feed"),
    Explore(1, "explore"),
    Library(2, "library"),
    Star(3, "star"),
    ;

    companion object {
        fun fromKey(key: String): NavTab? = entries.firstOrNull { it.key == key }
    }
}
```

`NavConfig.kt`:

```kotlin
package io.musiync.app.ui.shell

/** The user's bottom bar: which [NavTab]s, in what order. Pure, so it is unit tested. */
object NavConfig {
    val DEFAULT: List<NavTab> = listOf(NavTab.HomeFeed, NavTab.Explore, NavTab.Star, NavTab.Library)
    const val MIN_TABS = 2
    val MAX_TABS: Int = NavTab.entries.size

    fun isValid(tabs: List<NavTab>): Boolean =
        tabs.size in MIN_TABS..MAX_TABS && tabs.toSet().size == tabs.size

    fun encode(tabs: List<NavTab>): String = tabs.joinToString(",") { it.key }

    /** Reads a stored value; anything unknown, duplicated or out of bounds gives [DEFAULT]. */
    fun decode(raw: String?): List<NavTab> {
        val parsed = raw?.split(',')?.map { NavTab.fromKey(it.trim()) } ?: return DEFAULT
        val tabs = parsed.filterNotNull()
        return if (tabs.size == parsed.size && isValid(tabs)) tabs else DEFAULT
    }

    /** Removes [tab] if shown (never below [MIN_TABS]); otherwise appends it (never above [MAX_TABS]). */
    fun toggle(tabs: List<NavTab>, tab: NavTab): List<NavTab> = when {
        tab in tabs -> if (tabs.size > MIN_TABS) tabs - tab else tabs
        tabs.size < MAX_TABS -> tabs + tab
        else -> tabs
    }

    /** Moves the tab at [from] to [to]; an out-of-range index changes nothing. */
    fun move(tabs: List<NavTab>, from: Int, to: Int): List<NavTab> {
        if (from !in tabs.indices || to !in tabs.indices) return tabs
        return tabs.toMutableList().apply { add(to, removeAt(from)) }
    }
}
```

- [ ] **Step 4: Run to verify it passes**

```bash
./gradlew :app:testDevDebugUnitTest --tests 'io.musiync.app.NavConfigTest' 2>&1 | tail -15
```
Expected: all tests pass.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/io/musiync/app/ui/shell app/src/test/java/io/musiync/app/NavConfigTest.kt
git commit -m "feat: add NavTab and NavConfig with validation"
```

---

### Task 5: Persist the nav config

**Files:**
- Modify: `app/src/main/java/io/musiync/app/data/settings/AppSettings.kt`

**Interfaces:**
- Consumes: `NavConfig.decode/encode/isValid`, `NavConfig.DEFAULT`.
- Produces: `AppSettings.navTabs: MutableStateFlow<List<NavTab>>`, `AppSettings.setNavTabs(List<NavTab>)` (ignores invalid lists).

- [ ] **Step 1: Add the state next to `hideHomeVideos`** (the `val hideHomeVideos = MutableStateFlow(false)` line):

```kotlin
    val navTabs = MutableStateFlow(io.musiync.app.ui.shell.NavConfig.DEFAULT)
```

- [ ] **Step 2: Load it in `readAll()`**, directly after `hideHomeVideos.value = prefs.getBoolean(KEY_HIDE_HOME_VIDEOS, false)`:

```kotlin
        navTabs.value = io.musiync.app.ui.shell.NavConfig.decode(prefs.getString(KEY_NAV_TABS, null))
```

- [ ] **Step 3: Add the setter** after `setHideHomeVideos`:

```kotlin
    fun setNavTabs(value: List<io.musiync.app.ui.shell.NavTab>) {
        if (!io.musiync.app.ui.shell.NavConfig.isValid(value)) return
        navTabs.value = value
        prefs.edit().putString(KEY_NAV_TABS, io.musiync.app.ui.shell.NavConfig.encode(value)).apply()
    }
```

- [ ] **Step 4: Add the key** after `private const val KEY_HIDE_HOME_VIDEOS = "hide_home_videos"`:

```kotlin
    private const val KEY_NAV_TABS = "nav_tabs"
```

- [ ] **Step 5: Verify and commit**

```bash
./gradlew :app:compileDevDebugKotlin 2>&1 | tail -10
git add -A && git commit -m "feat: persist the bottom bar tab list"
```
Expected: `BUILD SUCCESSFUL`.

---

### Task 6: Search becomes a route, with a pill on every tab

Search stays in the bottom bar until Task 7, so the app compiles and runs after this task.

**Files:**
- Modify: `ui/navigation/AppNavigator.kt`, `data/settings/SearchHistory.kt`, `MainActivity.kt`
- Create: `ui/shell/SearchPill.kt`
- Test: `AppNavigatorTest.kt` (add cases)

**Interfaces:**
- Produces: `AppRoute.Search(val query: String)`; `@Composable fun SearchPill(placeholder: String, onClick: () -> Unit, modifier: Modifier = Modifier)`.

- [ ] **Step 1: Failing test.** Add to `AppNavigatorTest.kt` (imports exist):

```kotlin
    @Test
    fun eachSearchOpensANewPageAndBackReturnsInOrder() {
        navigator.push(AppRoute.Search(""))
        navigator.pop()
        navigator.push(AppRoute.Search("daft punk"))
        navigator.push(AppRoute.Search("justice"))
        assertEquals(AppRoute.Search("justice"), navigator.visibleRoute())
        assertTrue(navigator.pop())
        assertEquals(AppRoute.Search("daft punk"), navigator.visibleRoute())
        assertTrue(navigator.pop())
        assertNull(navigator.visibleRoute())
        assertFalse(navigator.pop())
    }

    @Test
    fun theSameSearchOnScreenIsNotPushedTwice() {
        navigator.push(AppRoute.Search("a"))
        navigator.push(AppRoute.Search("a"))
        assertEquals(1, navigator.entries.size)
    }
```

Run: `./gradlew :app:testDevDebugUnitTest --tests 'io.musiync.app.AppNavigatorTest' 2>&1 | tail -15`. Expected: FAIL, unresolved `Search`.

- [ ] **Step 2: Add the route** in `AppNavigator.kt`, inside `sealed interface AppRoute`, after `data object Moods : AppRoute`:

```kotlin
    /**
     * The search page. An empty [query] is the entry page (history and
     * suggestions); a non-empty one is a results page. Each submitted search
     * is its own entry, so Back steps through searches in order.
     */
    data class Search(val query: String) : AppRoute
```
Run the test again. Expected: PASS.

- [ ] **Step 3: Raise the history cap.** In `SearchHistory.kt`: `private const val MAX_ENTRIES = 20` becomes `= 50`.

- [ ] **Step 4: Create `ui/shell/SearchPill.kt`.** The real field is drawn read-only-by-overlay so it looks identical to the Search page's field:

```kotlin
package io.musiync.app.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.musiync.app.ui.components.SearchField

/** The top bar's search entry on every tab: looks like the search field, but a tap opens the search page. */
@Composable
fun SearchPill(placeholder: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        SearchField(query = "", onQueryChange = {}, onSubmit = {}, placeholder = placeholder)
        Box(Modifier.fillMaxSize().clickable(onClick = onClick))
    }
}
```

- [ ] **Step 5: MainActivity: move the search page into a reusable lambda.** Find `TAB_SEARCH -> SearchScreen(` (in the `when (... selectedTab)` page switch). Cut the whole `SearchScreen( ... )` call (down to its closing paren, just before the `}` that closes that `when`). Paste it into a new local declared immediately above `val pageContent: @Composable () -> Unit = {`:

```kotlin
                    val searchPage: @Composable () -> Unit = {
                        SearchScreen(
                            // ...the cut arguments, unchanged except Step 6...
                        )
                    }
```
Replace the cut branch with:

```kotlin
                            TAB_SEARCH -> searchPage()
```
Add a branch at the end of the route `if / else if` chain (before the `else when (` of the tab switch):

```kotlin
                        } else if (pageRoute is AppRoute.Search) {
                            // A fresh page starts clean; a results page runs its
                            // query again if the view model has moved on (Back
                            // from a later search to an earlier one).
                            LaunchedEffect(pageRoute) {
                                if (pageRoute.query.isBlank()) {
                                    viewModel.onQueryChange("")
                                } else if (viewModel.query.value.trim() != pageRoute.query) {
                                    viewModel.searchFor(pageRoute.query)
                                }
                            }
                            searchPage()
```

- [ ] **Step 6: MainActivity: submit pushes a page.** Declare near `val searchFieldFocus = remember { FocusRequester() }`:

```kotlin
    // Every submitted search is a page of its own. From the entry page the
    // entry page is replaced, so one Back leaves search instead of landing
    // on an empty field.
    val openSearchResults: (String) -> Unit = { term ->
        val q = term.trim()
        if (q.isNotEmpty() && searchSource != SearchSource.LIBRARY) {
            if ((navigator.visibleRoute() as? AppRoute.Search)?.query?.isBlank() == true) navigator.pop()
            navigator.push(AppRoute.Search(q))
        }
    }
    val submitSearchPage: () -> Unit = {
        viewModel.submitSearch()
        openSearchResults(viewModel.query.value)
    }
    val searchForPage: (String) -> Unit = { term ->
        viewModel.searchFor(term)
        openSearchResults(term)
    }
```
(`searchSource` and `navigator` are defined above this point in the same function; if the compiler says `searchSource` is declared later, move these three lambdas to just below its declaration.) Then, in the `searchPage` call and in the top bar field: `onSubmit = viewModel::submitSearch` becomes `onSubmit = submitSearchPage` (both places) and `onSuggestionClick = viewModel::searchFor` becomes `onSuggestionClick = searchForPage`.

- [ ] **Step 7: MainActivity: title and bar field.**
In the `FrostedTopBar(title = when (route) {` block add `is AppRoute.Search -> searchLabel` next to `AppRoute.Moods ->`. Replace the `accessory = if ( selectedTab == TAB_SEARCH && route == null && detail == null && selectedMoodGenre == null ) {` condition with:

```kotlin
                    accessory = if (
                        route is AppRoute.Search ||
                        (selectedTab == TAB_SEARCH && route == null && detail == null && selectedMoodGenre == null)
                    ) {
```
(its body, the focusing `SearchField`, stays as is). Replace the closing `} else null,` of that accessory with:

```kotlin
                    } else if (route == null && detail == null && selectedMoodGenre == null) {
                        {
                            SearchPill(
                                placeholder = org.jetbrains.compose.resources.stringResource(SharedRes.string.search_hint),
                                onClick = {
                                    viewModel.onQueryChange("")
                                    searchFocusRequested = true
                                    navigator.push(AppRoute.Search(""))
                                },
                            )
                        }
                    } else null,
```
Add `import io.musiync.app.ui.shell.SearchPill`.

- [ ] **Step 8: MainActivity: the two entry points that used the Search tab.**
`selectedTab = TAB_SEARCH` followed by `viewModel.searchFor(request.query)` (voice or link request) becomes:

```kotlin
                    navigator.push(AppRoute.Search(request.query.trim()))
                    viewModel.searchFor(request.query)
```
(delete the `selectedTab = TAB_SEARCH` line; `navigator.clear()` stays above it). In `PlaybackSourceType.SEARCH -> {` replace `selectedTab = TAB_SEARCH` with `navigator.push(AppRoute.Search(viewModel.query.value.trim()))`.

- [ ] **Step 9: Build, test, run**

```bash
./gradlew :app:testDevDebugUnitTest :app:assembleDevDebug 2>&1 | tail -20
```
Expected: success. A `when` the compiler reports as non-exhaustive over `AppRoute` gets an `is AppRoute.Search ->` branch. Then install on a device/emulator (`./gradlew :app:installDevDebug`) and check by hand: pill shows on Home, Explore, Library; tap opens Search with keyboard; type, Enter shows results; Back returns to the tab; two searches in a row then Back twice steps back through them.

- [ ] **Step 10: Commit**

```bash
git add -A && git commit -m "feat: search page as a route with a pill on every tab"
```

---

### Task 7: Drive the bottom bar from `NavConfig`; remove the Search tab

**Files:**
- Modify: `MainActivity.kt`, `app/src/main/res/values/strings.xml`
- Create: `ui/shell/StarPlaceholder.kt`

- [ ] **Step 1: Strings.** In `app/src/main/res/values/strings.xml` add:

```xml
    <string name="tab_star">Star</string>
    <string name="coming_soon">Coming soon</string>
    <string name="nav_bar">Navigation bar</string>
    <string name="nav_bar_footer">Choose which tabs appear and their order. At least 2 stay on.</string>
    <string name="nav_bar_reset">Reset to default</string>
    <string name="move_up">Move up</string>
    <string name="move_down">Move down</string>
```

`LocaleStringsTest` requires every `values-*/strings.xml` to contain every base key (17 locales already fail it at baseline for other keys). Do not add to the failures: append the same seven lines (English text) to each locale file before its closing tag:

```bash
for f in app/src/main/res/values-*/strings.xml; do
  sed -i 's#</resources>#    <string name="tab_star">Star</string>\n    <string name="coming_soon">Coming soon</string>\n    <string name="nav_bar">Navigation bar</string>\n    <string name="nav_bar_footer">Choose which tabs appear and their order. At least 2 stay on.</string>\n    <string name="nav_bar_reset">Reset to default</string>\n    <string name="move_up">Move up</string>\n    <string name="move_down">Move down</string>\n</resources>#' "$f"
done
```
Task 9 compares test failures to the baseline: 17 failures, all `LocaleStringsTest.strings_containsAllBaseKeys[*]`.

- [ ] **Step 2: Create `ui/shell/StarPlaceholder.kt`:**

```kotlin
package io.musiync.app.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.musiync.app.R

/** Stands in for the subscriptions tab until sub-project 5 builds it. */
@Composable
fun StarPlaceholder(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.coming_soon), style = MaterialTheme.typography.titleMedium)
    }
}
```

- [ ] **Step 3: Tab ids from `NavTab`.** At the bottom of `MainActivity.kt` replace the four `private const val TAB_*` lines with:

```kotlin
private val TAB_HOME = NavTab.HomeFeed.id
private val TAB_EXPLORE = NavTab.Explore.id
private val TAB_LIBRARY = NavTab.Library.id
private val TAB_STAR = NavTab.Star.id
```
Add `import io.musiync.app.ui.shell.NavTab`, `import io.musiync.app.ui.shell.StarPlaceholder`, `import androidx.compose.material.icons.rounded.Star`.

- [ ] **Step 4: Build the bar list from settings.** Replace the whole `val tabs = remember(homeLabel, exploreLabel, libraryLabel, searchLabel) { ... }` with:

```kotlin
    // `navTabs` is declared in Step 5, next to `selectedTab`.
    val starLabel = stringResource(R.string.tab_star)
    val tabs = remember(navTabs, homeLabel, exploreLabel, libraryLabel, starLabel) {
        navTabs.map { tab ->
            when (tab) {
                NavTab.HomeFeed -> BottomTab(homeLabel, BitChordIcons.Home)
                NavTab.Explore -> BottomTab(exploreLabel, BitChordIcons.TabExplore)
                NavTab.Library -> BottomTab(libraryLabel, BitChordIcons.TabLibrary)
                NavTab.Star -> BottomTab(starLabel, Icons.Rounded.Star)
            }
        }
    }
    val selectedBarIndex = navTabs.indexOfFirst { it.id == selectedTab }.coerceAtLeast(0)
```
(`selectedTab` and `navTabs` are declared earlier, in Step 5.)

- [ ] **Step 5: Initial and fallback selection.** Replace `var selectedTab by rememberSaveable { mutableIntStateOf(0) }` with:

```kotlin
    val navTabs by AppSettings.navTabs.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(navTabs.first().id) }
    // A tab the user just switched off can be the one on screen.
    LaunchedEffect(navTabs) {
        if (navTabs.none { it.id == selectedTab }) selectedTab = navTabs.first().id
    }
```
In `canGoBack` and `goBack` replace `TAB_HOME` with `navTabs.first().id`:

```kotlin
        selectedMoodGenre != null || selectedTab != navTabs.first().id
...
        if (!navigator.pop() && !viewModel.closeMoodGenre()) selectedTab = navTabs.first().id
```

- [ ] **Step 6: Bars and title.** In both `GlassNavBar(` and `FloatingBottomBar(` calls change `selectedIndex = selectedTab,` to `selectedIndex = selectedBarIndex,`. Replace `onTabSelected` with:

```kotlin
                val onTabSelected: (Int) -> Unit = { index ->
                    navigator.clear()
                    viewModel.closeMoodGenre()
                    navTabs.getOrNull(index)?.let { selectedTab = it.id }
                }
```
(the `if (index == TAB_SEARCH) { ... }` block is deleted). In the top bar `title`, replace `else -> tabs[selectedTab].let {` with `else -> tabs.getOrNull(selectedBarIndex)?.let {` and make that branch end `} ?: ""` instead of `}`.

- [ ] **Step 7: Remove the Search tab leftovers.**
- Delete the `TAB_SEARCH -> searchPage()` branch in the page `when` and add `TAB_STAR -> StarPlaceholder(contentPadding = listPadding)` in its place.
- In `scrolled`: `else -> scrolled || selectedTab == TAB_SEARCH` becomes `else -> scrolled`.
- In `accessory`: drop the `(selectedTab == TAB_SEARCH && ...)` clause so the condition is just `route is AppRoute.Search`.
- Delete `searchFocusRequested` handling that only the tab used, if the compiler marks it unused (the pill still sets it; keep it).
- `grep -n TAB_SEARCH app/src/main/java/io/musiync/app/MainActivity.kt` must print nothing.

- [ ] **Step 8: Build, test, run**

```bash
./gradlew :app:testDevDebugUnitTest :app:assembleDevDebug 2>&1 | tail -20
```
Then by hand on a device: bar shows Home, Explore, Star, Library; Star shows "Coming soon"; Back from Star/Explore/Library goes to the first tab; search pill still works from each tab.

- [ ] **Step 9: Commit**

```bash
git add -A && git commit -m "feat: bottom bar from NavConfig, remove Search tab, add Star placeholder"
```

---

### Task 8: Navigation bar settings page

**Files:**
- Create: `ui/shell/NavBarEditor.kt`
- Modify: `ui/screens/SettingsSheet.kt`

**Interfaces:**
- Consumes: `AppSettings.navTabs`, `AppSettings.setNavTabs`, `NavConfig.toggle/move`, `NavConfig.DEFAULT`.
- Produces: `@Composable fun NavBarEditor(modifier: Modifier = Modifier)`; `SettingsChoiceKind.NAV_BAR`.

- [ ] **Step 1: Create `ui/shell/NavBarEditor.kt`:**

```kotlin
package io.musiync.app.ui.shell

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.musiync.app.R
import io.musiync.app.data.settings.AppSettings

@StringRes
private fun NavTab.labelRes(): Int = when (this) {
    NavTab.HomeFeed -> R.string.home
    NavTab.Explore -> R.string.explore
    NavTab.Library -> R.string.library
    NavTab.Star -> R.string.tab_star
}

/** Shown tabs first, in bar order, then the hidden ones. A switch toggles; arrows reorder. */
@Composable
fun NavBarEditor(modifier: Modifier = Modifier) {
    val shown by AppSettings.navTabs.collectAsStateWithLifecycle()
    val hidden = NavTab.entries.filterNot { it in shown }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        (shown + hidden).forEach { tab ->
            val index = shown.indexOf(tab)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Switch(
                    checked = index >= 0,
                    onCheckedChange = { AppSettings.setNavTabs(NavConfig.toggle(shown, tab)) },
                )
                Text(
                    stringResource(tab.labelRes()),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                )
                if (index >= 0) {
                    IconButton(
                        enabled = index > 0,
                        onClick = { AppSettings.setNavTabs(NavConfig.move(shown, index, index - 1)) },
                    ) { Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.move_up)) }
                    IconButton(
                        enabled = index < shown.lastIndex,
                        onClick = { AppSettings.setNavTabs(NavConfig.move(shown, index, index + 1)) },
                    ) { Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.move_down)) }
                }
            }
        }
        Text(
            stringResource(R.string.nav_bar_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        TextButton(onClick = { AppSettings.setNavTabs(NavConfig.DEFAULT) }) {
            Text(stringResource(R.string.nav_bar_reset))
        }
    }
}
```

- [ ] **Step 2: Register the page.** In `SettingsSheet.kt`, `enum class SettingsChoiceKind` add `NAV_BAR(R.string.nav_bar),` before `FONT(R.string.font),`. In `SettingsChoicePage`'s `when (choice) {` add:

```kotlin
            SettingsChoiceKind.NAV_BAR -> io.musiync.app.ui.shell.NavBarEditor()
```
(`MainActivity`'s title already reads `route.choice.title`, so the page title needs nothing more.)

- [ ] **Step 3: Add the row.** In the `APPEARANCE` group, directly after the `row(fontTitle, ...) { SettingsRow(...) }` block, add:

```kotlin
            val navBarTitle = stringResource(R.string.nav_bar)
            row(navBarTitle, "tabs", "bottom bar", "navigation") {
                SettingsRow(
                    icon = Icons.Rounded.Menu,
                    title = navBarTitle,
                    onClick = { onOpenChoice(SettingsChoiceKind.NAV_BAR) },
                )
            }
```
Add `import androidx.compose.material.icons.rounded.Menu` if the file lacks it.

- [ ] **Step 4: Build, test, run**

```bash
./gradlew :app:testDevDebugUnitTest :app:assembleDevDebug 2>&1 | tail -20
```
Fix any non-exhaustive `when (SettingsChoiceKind)` the compiler reports with a `NAV_BAR` branch. By hand: Settings, Appearance, Navigation bar opens; switch a tab off, the bar loses it; at 2 tabs the remaining switches cannot turn the last two off; arrows reorder; relaunch keeps the order; Reset restores the default; switching off the tab currently shown moves to the first tab.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat: navigation bar settings page"
```

---

### Task 9: Final verification

- [ ] **Step 1: Full checks**

```bash
./gradlew :app:testDevDebugUnitTest :app:assembleDevDebug 2>&1 | tail -30
git grep -nI 'TAB_SEARCH\|com\.music\.bitchord' -- . ':!docs/superpowers' | head
```
Expected: success; test result equals Task 1 baseline plus the new tests; grep prints nothing.

- [ ] **Step 2: Manual checklist on a device or emulator** (report each as seen, not assumed): default bar order; hide/show/reorder persists across relaunch; pill on every tab; entry page shows history with clear; submit opens a results page; Back order; search from deep link still lands on results; app name and package show as Musiync / `io.musiync.app`.

- [ ] **Step 3: Report** what passed, what was not run, and the pre-existing failures from Task 1.
