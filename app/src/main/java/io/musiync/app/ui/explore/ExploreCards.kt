// Adapted from Mochy-Music (GPLv3): ui/component/HomeCards.kt @ 7e59080

package io.musiync.app.ui.explore

import io.musiync.app.ui.theme.AppCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.musiync.app.ui.icons.SfIcons

// Mochy draws white text on black; BitChord has a light theme too, so text and highlights follow onBackground
@Composable
private fun onBackground(alpha: Float): Color = MaterialTheme.colorScheme.onBackground.copy(alpha = alpha)

// pressing anything on Home shows a soft rounded box behind it instead of a square ripple
private val SectionTapMargin = 12.dp

@Composable
private fun themedHighlight(cornerRadius: Dp, spillX: Dp = 0.dp, spillY: Dp = 0.dp) =
    RoundedHighlight(cornerRadius, spillX, spillY, onBackground(HighlightColor.alpha))

/** for the cover cards: a little bigger than the card all round, cornered to match */
@Composable
fun exploreCardHighlight(): RoundedHighlight = themedHighlight(
    cornerRadius = ExploreCardCornerRadius + 6.dp,
    spillX = 7.dp,
    spillY = 7.dp,
)

/**
 * "Recently Played >" style header. the whole line is the tap target, so pressing it lights a
 * pill from one side of the screen to the other.
 */
@Composable
fun ExploreSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    /** YouTube's small line over the heading ("Similar to"), as Mochy's category rows show it. */
    label: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = SectionTapMargin, end = SectionTapMargin, bottom = 6.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = null,
                        indication = themedHighlight(cornerRadius = 100.dp),
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            // the text still starts on the 36dp inset, inside the wider tap area
            .padding(
                start = ExploreContentInset - SectionTapMargin,
                end = ExploreContentInset - SectionTapMargin,
                top = 4.dp,
                bottom = 4.dp,
            ),
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            if (label != null) {
                Text(
                    text = label,
                    style = ExploreCardSubtitleStyle,
                    color = onBackground(0.45f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = title,
                style = ExploreLabelStyle,
                color = onBackground(0.69f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = SfIcons.ChevronRight,
                contentDescription = null,
                tint = onBackground(0.55f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** square (or round, for artists) cover with two lines under it. no outline, on purpose. */
@Composable
fun ExploreCoverCard(
    title: String,
    subtitle: String?,
    thumbnailUrl: String?,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    size: Dp = ExploreCardSize,
) {
    val shape = if (circular) CircleShape else AppCornerShape(ExploreCardCornerRadius)

    Column(modifier = modifier.width(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(boneColor()),
        ) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = ExploreCardTitleStyle,
            color = onBackground(0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (circular) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!subtitle.isNullOrEmpty()) {
            Text(
                text = subtitle,
                style = ExploreCardSubtitleStyle,
                color = onBackground(0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExploreTrackRow(
    thumbnailUrl: String?,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** a chart's place, drawn big before the cover as Mochy's Most played does */
    rank: Int? = null,
) {
    val coverShape = AppCornerShape((ExploreCardCornerRadius * 0.56f).coerceIn(0.dp, 20.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(exploreRowHeight())
            .combinedClickable(
                interactionSource = null,
                indication = themedHighlight(cornerRadius = 22.dp, spillX = 8.dp),
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        if (rank != null) {
            Text(
                text = rank.toString(),
                style = ExploreRankStyle,
                color = onBackground(0.92f),
                maxLines = 1,
                modifier = Modifier.width(37.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(ExploreRowHeight)
                .clip(coverShape)
                .background(boneColor()),
        ) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 13.dp),
        ) {
            Text(
                text = title,
                style = ExploreCardTitleStyle.copy(fontSize = 15.sp),
                color = onBackground(0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = ExploreCardSubtitleStyle,
                    color = onBackground(0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** a section that hasn't arrived yet: header bar plus a row of cards, all bones */
@Composable
fun ExploreSectionBones(modifier: Modifier = Modifier) {
    val size = ExploreCardSize
    Column(modifier = modifier.fillMaxWidth()) {
        Bone(
            width = 128.dp,
            height = 15.dp,
            modifier = Modifier.padding(start = ExploreContentInset),
        )
        Spacer(Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(ExploreCardSpacing),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .padding(start = ExploreContentInset),
        ) {
            repeat(3) {
                Column {
                    Bone(width = size, height = size, shape = AppCornerShape(ExploreCardCornerRadius))
                    Spacer(Modifier.height(8.dp))
                    Bone(width = size * 0.62f, height = 15.dp)
                    Spacer(Modifier.height(3.dp))
                    Bone(width = size * 0.28f, height = 11.dp)
                }
            }
        }
    }
}
