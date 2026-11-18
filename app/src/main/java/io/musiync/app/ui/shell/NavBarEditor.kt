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
