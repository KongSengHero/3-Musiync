package io.musiync.app.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.musiync.app.ui.components.SearchField

/** The top bar's search entry on every tab: looks like the search field, but a tap opens the search page. */
@Composable
fun SearchPill(placeholder: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        SearchField(query = "", onQueryChange = {}, onSubmit = {}, placeholder = placeholder)
        // matchParentSize, not fillMaxSize: the overlay must not grow the pill past the field.
        Box(Modifier.matchParentSize().clickable(onClick = onClick))
    }
}
