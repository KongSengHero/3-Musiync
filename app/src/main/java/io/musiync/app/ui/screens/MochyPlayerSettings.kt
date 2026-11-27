package io.musiync.app.ui.screens

import io.musiync.app.ui.theme.AppCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.musiync.app.R
import io.musiync.app.data.settings.PlayerCoverStyle
import io.musiync.app.data.settings.PlayerStyle

/** A sideways row of choices, for lists too long for a segmented control. */
@Composable
internal fun ChipChoices(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .clip(AppCornerShape(50))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
internal fun PlayerStyle.localizedLabel(): String = stringResource(
    when (this) {
        PlayerStyle.FLAGSHIP -> R.string.player_style_flagship
        PlayerStyle.CLASSIC -> R.string.player_style_classic
        PlayerStyle.POSTER -> R.string.player_style_poster
        PlayerStyle.TIMELINE -> R.string.player_style_timeline
        PlayerStyle.LYRICS -> R.string.player_style_lyrics
    },
)

@Composable
internal fun PlayerCoverStyle.localizedLabel(): String = stringResource(
    when (this) {
        PlayerCoverStyle.EDGE_TO_EDGE -> R.string.player_cover_edge_to_edge
        PlayerCoverStyle.SQUARED -> R.string.player_cover_squared
        PlayerCoverStyle.DISC_SMALL_FULL -> R.string.player_cover_disc_small_full
        PlayerCoverStyle.DISC_SMALL_LABEL -> R.string.player_cover_disc_small_label
        PlayerCoverStyle.DISC_BIG_FULL -> R.string.player_cover_disc_big_full
        PlayerCoverStyle.DISC_BIG_LABEL -> R.string.player_cover_disc_big_label
        PlayerCoverStyle.DISC_ALBUM -> R.string.player_cover_disc_album
        PlayerCoverStyle.TURNTABLE -> R.string.player_cover_turntable
    },
)
