package io.musiync.app.ui.shell

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
            key(tab) {
                val index = shown.indexOf(tab)
                val label = stringResource(tab.labelRes())
                // Handlers read the live list: two taps before a recomposition must not share a stale one.
                val canSwitch = !(index >= 0 && shown.size <= NavConfig.MIN_TABS)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Switch and label are one control, so TalkBack reads the tab's name with the state.
                    // The arrows stay outside it: merging them in would hide them as separate actions.
                    Row(
                        Modifier
                            .weight(1f)
                            .toggleable(
                                value = index >= 0,
                                enabled = canSwitch,
                                role = Role.Switch,
                                onValueChange = {
                                    AppSettings.setNavTabs(NavConfig.toggle(AppSettings.navTabs.value, tab))
                                },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Switch(checked = index >= 0, onCheckedChange = null, enabled = canSwitch)
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    if (index >= 0) {
                        IconButton(
                            enabled = index > 0,
                            onClick = {
                                val live = AppSettings.navTabs.value
                                val i = live.indexOf(tab)
                                AppSettings.setNavTabs(NavConfig.move(live, i, i - 1))
                            },
                        ) { Icon(Icons.Rounded.ArrowUpward, "${stringResource(R.string.move_up)}: $label") }
                        IconButton(
                            enabled = index < shown.lastIndex,
                            onClick = {
                                val live = AppSettings.navTabs.value
                                val i = live.indexOf(tab)
                                AppSettings.setNavTabs(NavConfig.move(live, i, i + 1))
                            },
                        ) { Icon(Icons.Rounded.ArrowDownward, "${stringResource(R.string.move_down)}: $label") }
                    }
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
