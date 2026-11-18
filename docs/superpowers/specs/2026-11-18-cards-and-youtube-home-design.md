# Project-Musiync cards and the YouTube Home feed

Approved by the user 2026-11-18.

## 1. Cards, one style per type (port of Project-Musiync `HomeCard`)

New file `sharedUi/.../ui/components/MusiyncCards.kt`, replacing `YouTubeResultCard`. Sizes from the Tailwind classes (1 unit = 4dp, text-sm 14sp, text-xs 12sp, text-xxs 10.4sp, text-xxs50 8sp).

- `VideoCard` (variant 1): thumbnail full width, 16:9, 4dp corners; optional 2dp red progress bar on a 50% slate track; duration chip bottom-right (slate-900, 6dp corners, 4dp padding and margin, 10.4sp, 70%), red LIVE badge for live. Row with 16dp side padding, 8dp gap: 48dp round avatar, column (4dp gap) title 14sp max 2 lines, channel 12sp 70%, meta 12sp 70% joined with " ~ "; 40dp ⋮. 24dp below each card, 8dp between thumbnail and row.
- `SongCard` (variant 2): 80dp row, 8dp side padding, 12dp gap; 112dp 16:9 thumbnail, 6dp corners, play icon shown while pressed; title 14sp, subtitle 12sp 70%, ♪ duration 10.4sp 50%; ⋮.
- `CollectionTile` (variant 5, albums and playlists) and `ArtistTile` (variant 6): square, 12dp corners, 1dp white 10% border, image at 75% brightness under a bottom gradient slate-900 → slate-900 20% → transparent; title 12sp, subtitle 8sp 70%; collection has a 40dp round play button (slate-900 70%), artist a playlist icon. Shown two per row, 8dp gap, 8dp side margin.

Inputs are plain values (title, subtitle, image, duration, flags, callbacks), so search and Home both use them.

Search mapping: video tracks → `VideoCard`, songs → `SongCard`, albums/playlists → `CollectionTile` grid, artists → `ArtistTile` grid, other → existing `BrowseRow`. The mixed "All" page keeps its sections and top result.

## 2. Mona Sans font option

Add Mona Sans (SIL OFL, from Project-Musiync's assets) to Appearance > Font, not forced on cards.

## 3. Home feed: YouTube first, music as backup

- `Innertube.postYoutube(endpoint)`: WEB client against `www.youtube.com/youtubei/v1`, same cookie and SAPISIDHASH (YouTube origin). `youtubeHome()` browses `FEwhat_to_watch`; `youtubeContinuation(token)` for more and for chips.
- `YouTubeFeedParser` (pure, unit tested): tolerant. Walks the whole JSON and takes any object holding a `videoId`, a title and a thumbnail, from `videoRenderer` or `lockupViewModel` shapes; skips Shorts (`reelShelfRenderer`, `shortsLockupViewModel`), ads and posts; reads chips from `chipCloudChipRenderer` with their continuation; returns the last continuation token. Dedupes by video id.
- Home tab: chips row (`PillSegmentedControl`), `VideoCard` list, infinite scroll, pull to refresh. Tap plays the video as a video (kept as video so "prefer music only" does not swap it); audio through the player's existing switch; ⋮ and long press open the song menu.
- Fallback: signed out, request failure, or an empty parse shows the existing YouTube Music Home screen with a one-line note.

## Out of scope

Shorts, posts, "not interested", channel pages, auto-updating the app.

## Testing

Unit tests for the parser (both card shapes, chips, continuation, Shorts/ads skipped, garbage input gives an empty page). Visual and playback checks on the user's phone.
