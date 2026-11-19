// Adapted from Mochy-Music (GPLv3): ui/component/HomeCards.kt @ 7e59080

package io.musiync.app.ui.explore

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// spacing and type straight from the Figma home frames (13:11 / 14:212)
val ExploreContentInset: Dp = 36.dp
val ExploreCardSpacing: Dp = 15.dp
val ExploreCardSize: Dp = 137.dp
val ExploreRowHeight: Dp = 54.dp

/** Mochy's default for its HomeCardCornerRadius (a user setting there, fixed here). */
val ExploreCardCornerRadius: Dp = 25.dp

private val ExploreTracking = (-0.06).em

val ExploreLabelStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 16.sp,
    lineHeight = 19.sp,
    letterSpacing = ExploreTracking,
)

val ExploreTitleStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 28.sp,
    letterSpacing = ExploreTracking,
)

internal val ExploreCardTitleStyle = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 17.sp,
    letterSpacing = (-0.03).em,
)

internal val ExploreCardSubtitleStyle = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 15.sp,
    letterSpacing = (-0.02).em,
)

internal val ExploreRankStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 22.sp,
    letterSpacing = ExploreTracking,
)

private val ExploreRowTitleLineHeight = 17.sp

/**
 * A song row's height: [ExploreRowHeight], or taller when a big system font size makes the title and
 * artist lines need more room. A fixed 54dp cut both lines off at the top and bottom.
 */
@Composable
internal fun exploreRowHeight(): Dp {
    val linesHeight = with(LocalDensity.current) {
        (ExploreRowTitleLineHeight.value + ExploreCardSubtitleStyle.lineHeight.value).sp.toDp()
    }
    return maxOf(ExploreRowHeight, linesHeight + 14.dp)
}
