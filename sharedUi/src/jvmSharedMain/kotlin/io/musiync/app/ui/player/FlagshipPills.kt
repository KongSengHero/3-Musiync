// After Mochy Music (GPLv3): ui/player/flagship/FlagshipBottomBar.kt and PagesPill.kt
package io.musiync.app.ui.player

import io.musiync.app.ui.theme.AppCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.musiync.app.sharedui.resources.*
import io.musiync.app.ui.icons.BitChordIcons
import org.jetbrains.compose.resources.stringResource

// barely there, so the picture behind shows through
private val PillFill = Color.White.copy(alpha = 0.1f)
private val PillLit = Color.White.copy(alpha = 0.28f)
private val PillTouchHeight = 41.dp
private val PillHeight = 30.dp

/**
 * Mochy's flagship bottom bar: where the music plays on the left, the lyrics
 * and queue pages on the right. In a Listen Together party the left pill is
 * the jam and opens its members.
 */
@Composable
internal fun FlagshipPills(
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    accountName: String?,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenMembers: () -> Unit,
    /** Starts or joins a Listen Together party; in one, the left pill is the way in instead. */
    onListenTogether: () -> Unit,
) {
    val badge = rememberPartyBadge()
    val outputName = rememberAudioOutputName(accountName)
    val jamName = badge.hostFirstName
        ?.let { stringResource(Res.string.listen_together_jam, it) }
        ?: stringResource(Res.string.listen_together_jam_unnamed)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .height(PillTouchHeight),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(AppCornerShape(50))
                .background(PillFill)
                .clickable(onClick = if (badge.inParty) onOpenMembers else onOpenOutput)
                .height(PillHeight)
                .padding(horizontal = 12.dp),
        ) {
            Icon(
                imageVector = if (badge.inParty) Icons.Rounded.Groups else Icons.Rounded.Headphones,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = if (badge.inParty) jamName else outputName,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.02).em,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Row(
            modifier = Modifier
                .clip(AppCornerShape(50))
                .background(PillFill)
                .height(PillHeight),
        ) {
            PageHalf(
                icon = BitChordIcons.LyricsQuote,
                description = stringResource(if (lyricsOpen) Res.string.close_lyrics else Res.string.open_lyrics),
                lit = lyricsOpen,
                onClick = onToggleLyrics,
            )
            PageHalf(
                icon = BitChordIcons.Queue,
                description = stringResource(Res.string.queue),
                lit = queueOpen,
                onClick = onToggleQueue,
            )
            if (!badge.inParty) {
                PageHalf(
                    icon = Icons.Rounded.Groups,
                    description = "Listen Together",
                    lit = false,
                    onClick = onListenTogether,
                )
            }
        }
    }
}

@Composable
private fun PageHalf(icon: ImageVector, description: String, lit: Boolean, onClick: () -> Unit) {
    val fill by animateColorAsState(if (lit) PillLit else Color.Transparent, label = "flagshipPageLit")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxHeight()
            .width(50.dp)
            .clip(AppCornerShape(50))
            .background(fill)
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}
