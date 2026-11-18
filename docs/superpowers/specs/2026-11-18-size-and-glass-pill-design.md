# Smaller APK and liquid-glass search pill (sub-project A)

Date: 2026-11-18. Follows `2026-11-18-musiync-fork-nav-shell-design.md`.

## Context: the second wave of requests

The user's second message has six items. They are split into sub-projects, each with its own spec, plan and build:

| Order | Piece | Status |
|---|---|---|
| A | Item 1 (APK too big, 130 MB+) and item 2 (search pill liquid glass) | this spec |
| B | Item 5: Mochy-style gesture player (swipe up lyrics, swipe up again Now Playing / queue, swipe left next track); remove the volume slider under previous/pause/next | not started |
| C | Item 6: bottom-sheet menus instead of popup containers; behavior to copy from a Blossom screen the user has not named yet | blocked on the user |
| D | Item 4: Explore tab = Mochy's Home design | not started |
| E | Item 3: Home tab as a YouTube-style feed with recommendations (needs Google sign-in) | not started |

Findings that shape B and C: Mochy's player and sheet code is about 19,500 lines (`BottomSheetPlayer.kt` 2,269, `MorphingCover.kt` 2,125, `LyricsGlowLine.kt` 2,462, `BottomSheet.kt` 1,204, `PopupSheet.kt` 835); `1-Blossom` is AnkiLock, an Anki flashcard lock-screen app, and only `ui/study/ForgeStoryScreen.kt` mentions a sheet.

## Item 1: smaller APK

Measured on the debug build: arm64 APK 136 MB (dex 58 MB packed, native libs 34 MB of which `libonnxruntime.so` 27 MB, assets 22 MB for two ONNX models, resources 14 MB). The universal APK is 237 MB. The user chose: release build only, keep every feature (the ONNX models and library stay).

- BitChord's `release` build type already enables R8 minify and resource shrinking. It signs only when `keystore.properties` points at a keystore; otherwise it produces an unsigned APK that cannot be installed.
- No keystore exists, and creating the user's signing key is theirs to do. Use the existing `benchmark` build type: same R8 and shrinking as release, signed with the debug key, application id suffix `.benchmark` (installs next to the dev app as `io.musiync.app.dev.benchmark`). Build `./gradlew :app:assembleDevBenchmark`, take the `arm64-v8a` APK, and report its real size next to the debug one. No size is promised beforehand.
- No source change for this item. If the user wants a properly signed release under the real application id, they create a keystore and a `keystore.properties`; that is a separate step.

## Item 2: liquid glass on the search pill

- The pill is drawn by `AccessoryPill` in `ui/components/FrostedTopBar.kt`, always as a solid `surfaceVariant` squircle. Its comment says it is deliberately the same with Liquid Glass on or off, because on glass the hint and text took the glass content colour over whatever scrolled under it.
- Change: when Liquid Glass is on (`LocalLiquidGlassEnabled.current && isGlassSupported()`), draw the pill with the same surface the top-bar buttons use (`artworkPageSurface(shape, hazeState)`: `liquidGlass`, or haze when the reduce-blur setting asks for it, plus the hairline edge). Keep the field's text and hint in their normal theme colours. With glass off the solid fill stays exactly as is.
- `AccessoryPill` gets the bar's existing `backButtonHazeState` (already passed to the other bar surfaces).
- Applies to the search pill on every tab and to the real search field on the search page, since both are drawn by `AccessoryPill`.
- Risk, not verifiable without a device: legibility of the hint and typed text over scrolling content on glass.

## Testing

- Item 2 is visual: compile, assemble, and a clear statement that it is unverified on screen.
- Item 1: the measured APK sizes are the evidence.
- Unit test baseline must stay 1270 tests, 1 skipped, 17 failures (all `LocaleStringsTest`).
