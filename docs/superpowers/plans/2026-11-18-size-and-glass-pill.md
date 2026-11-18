# Smaller APK and Liquid-Glass Search Pill Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Draw the top-bar search pill as liquid glass when Liquid Glass is on, and measure a minified APK so the user sees the real size.

**Architecture:** One composable (`AccessoryPill`) reuses the surface helper the bar's buttons already use. The size item changes no source: it builds the project's existing `benchmark` build type.

**Tech Stack:** Kotlin, Jetpack Compose, Haze, Gradle.

Spec: `docs/superpowers/specs/2026-11-18-size-and-glass-pill-design.md`

## Global Constraints

- With Liquid Glass off, the pill is exactly as before (solid `surfaceVariant` squircle).
- Text and hint colours of the field are not changed.
- No new string resources. No change to `NavTab`, `NavConfig`, `AppSettings`.
- Gradle task names use the `Dev` flavor. In every bash call that runs Gradle first run `export PATH="${PATH//\"/}"` (the user's Windows PATH has a stray quote that breaks the test JVM). No device exists: UI behavior stays UNVERIFIED and must be reported as such.
- Test baseline: 1270 tests, 1 skipped, 17 failures, all `io.musiync.app.LocaleStringsTest`.

---

### Task 1: Glass surface for `AccessoryPill`

**Files:**
- Modify: `app/src/main/java/io/musiync/app/ui/components/FrostedTopBar.kt` (`AccessoryPill`, its call site, its KDoc)

**Interfaces:**
- Consumes: `artworkPageSurface(shape: Shape, hazeState: HazeState?): Modifier` (private, same file), `LocalLiquidGlassEnabled`, `isGlassSupported()`, `backButtonHazeState: HazeState?` (the `FrostedTopBar` parameter).
- Produces: `private fun AccessoryPill(hazeState: HazeState?, content: @Composable () -> Unit)`.

- [ ] **Step 1: Change `AccessoryPill`.** Replace the KDoc and function (find it with `grep -n "fun AccessoryPill" FrostedTopBar.kt`) with:

```kotlin
/**
 * The bar's accessory — the search field or the search pill — as a squircle pill
 * at the height of the controls beside it.
 *
 * With Liquid Glass off it is the field's own solid fill. With it on it takes
 * the same glass surface as the controls beside it ([artworkPageSurface]); the
 * field's hint and text keep their normal theme colours rather than the glass's
 * content colour, which read poorly over whatever page was scrolling under it.
 */
@Composable
private fun AccessoryPill(hazeState: HazeState?, content: @Composable () -> Unit) {
    val shape = remember { SquirclePillShape() }
    val useLiquidGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TOP_CONTROL_SIZE)
            .then(
                if (useLiquidGlass) {
                    artworkPageSurface(shape = shape, hazeState = hazeState)
                } else {
                    Modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
                },
            ),
    ) {
        CompositionLocalProvider(LocalSearchFieldOnSurface provides true, content = content)
    }
}
```

- [ ] **Step 2: Pass the haze state at the call site.** In `FrostedTopBar`, `AccessoryPill(content = accessory)` becomes:

```kotlin
                        AccessoryPill(hazeState = backButtonHazeState, content = accessory)
```

- [ ] **Step 3: Build.**

```bash
export PATH="${PATH//\"/}"
./gradlew :app:compileDevDebugKotlin 2>&1 | tail -15
```
Expected: `BUILD SUCCESSFUL`. If `artworkPageSurface` has a different signature than above (read it with `grep -n "fun artworkPageSurface" -A6 FrostedTopBar.kt`), adapt the call minimally and report it.

- [ ] **Step 4: Commit.**

```bash
git add app/src/main/java/io/musiync/app/ui/components/FrostedTopBar.kt
git commit -m "feat: liquid glass search pill when Liquid Glass is on"
```
End the commit message with a blank line and `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

---

### Task 2: Measure the minified APK

**Files:** none changed.

- [ ] **Step 1: Build the benchmark variant** (long: R8 over the whole app; run in the background with a log and poll for `EXIT=`).

```bash
export PATH="${PATH//\"/}"
./gradlew :app:assembleDevBenchmark > .superpowers/sdd/2026-11-18-musiync-fork-nav-shell/size-build.log 2>&1; echo EXIT=$? >> .superpowers/sdd/2026-11-18-musiync-fork-nav-shell/size-build.log
```
Expected: `BUILD SUCCESSFUL`. If R8 fails, report the exact error line and stop; do not change shrinker rules without asking.

- [ ] **Step 2: Report sizes.**

```bash
find app/build/outputs/apk -name "*.apk" -exec ls -l {} \; | awk '{printf "%.1f MB  %s\n", $5/1048576, $9}'
```
Report the `dev/benchmark` arm64-v8a size next to the debug arm64-v8a size (136.1 MB at baseline).

- [ ] **Step 3: Run the unit tests once** (`./gradlew :app:testDevDebugUnitTest`) and confirm 1270 / 1 skipped / 17 failures, all `LocaleStringsTest`.
