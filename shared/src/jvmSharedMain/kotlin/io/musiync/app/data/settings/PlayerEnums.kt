package io.musiync.app.data.settings

/**
 * Stream bitrate ceiling on the YouTube fallback path — MEDIUM, HIGH and
 * LOSSLESS all mean "whatever the best available Opus format is" there; what
 * actually tells them apart is which other sources are allowed to answer
 * *before* YouTube gets asked. That part is [permits], and the rungs read:
 *
 * - [LOSSLESS] — the user's own addons and JioSaavn both asked.
 * - [HIGH] — the addons skipped, JioSaavn asked.
 * - [MEDIUM] and [LOW] — both skipped; YouTube's own Opus ladder is all there
 *   is, capped at [maxKbps].
 *
 * [hourly] is what the ceiling costs in data over an hour of listening, which
 * is the only part of this a user actually cares about on a metered plan.
 */
enum class AudioQuality(
    val maxKbps: Int,
    val label: String,
    val detail: String,
    val hourly: String,
) {
    LOW(64, "Low", "~64 kbps · smallest download", "29 MB/hr"),
    MEDIUM(Int.MAX_VALUE, "Medium", "Best available · ~171 kbps Opus", "77 MB/hr"),
    HIGH(Int.MAX_VALUE, "High", "JioSaavn up to 320kbps, YouTube fallback", "144 MB/hr"),
    LOSSLESS(Int.MAX_VALUE, "Lossless", "Your addons + JioSaavn, bit-exact where available", "300+ MB/hr"),
    ;
}

/** What the phone's main player stands on, below the artwork. */
enum class PlayerTheme {
    /** Mochy's flagship: the cover's colours drifting under its blurred copy. */
    AMBIENT,

    /** The artwork's own colours hung off its bottom edge, as a mesh. */
    DEFAULT,

    /** v1.5's four quantised blobs, drifting behind the whole screen. */
    LEGACY,

    /** The cover blurred across the whole screen, as the lyrics and queue are. */
    SIMPLE,

    /** Mochy: the cover's two bottom-edge colours as a soft gradient. */
    COVER_GRADIENT,

    /** Mochy: the cover's deep colour fading to black. */
    DARK_GRADIENT,

    /** Mochy: one flat colour taken from the cover. */
    SOLID,
    ;

    /** Mochy's backdrops: drawn from the cover's ambient tones, over its blur. */
    val mochy: Boolean get() = this == AMBIENT || this == COVER_GRADIENT || this == DARK_GRADIENT || this == SOLID
}

/** The whole player's design, from Mochy's player selector. */
enum class PlayerStyle {
    /** Mochy's flagship: its transport, pills and frosted cover. */
    FLAGSHIP,

    /** Musiync's own player, as it was before the Mochy port. */
    CLASSIC,

    /** Mochy's poster: a big title under the cover, like a gig poster. */
    POSTER,

    /** Mochy's timeline: a round cover riding a big time line. */
    TIMELINE,

    /** Mochy's lyrics stage: the words fill the screen. */
    LYRICS,
    ;

    /** Drawn by the regular player (cover, lyrics, queue), not a design of its own. */
    val flagshipFamily: Boolean get() = this == FLAGSHIP || this == CLASSIC
}

/** How the flagship shows the cover, from Mochy's cover styles. */
enum class PlayerCoverStyle {
    EDGE_TO_EDGE,
    SQUARED,
    DISC_SMALL_FULL,
    DISC_SMALL_LABEL,
    DISC_BIG_FULL,
    DISC_BIG_LABEL,
    DISC_ALBUM,
    TURNTABLE,
    ;

    val isDisc: Boolean get() = this != EDGE_TO_EDGE && this != SQUARED
}

/** The surface that was last open inside the expanded player. */
enum class LastPlayerScreen {
    MAIN,
    LYRICS,
    QUEUE,
}
