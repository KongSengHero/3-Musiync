package io.musiync.app.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.musiync.app.ui.components.SearchField

/** The top bar's search entry on every tab: looks like the search field, but a tap opens the search page. */
@Composable
fun SearchPill(placeholder: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        // Only a picture of the field: out of focus order and the accessibility tree,
        // so nothing can type into it; the overlay below is the one control.
        SearchField(
            query = "",
            onQueryChange = {},
            onSubmit = {},
            placeholder = placeholder,
            modifier = Modifier.focusProperties { canFocus = false }.clearAndSetSemantics {},
        )
        // matchParentSize, not fillMaxSize: the overlay must not grow the pill past the field.
        Box(
            Modifier
                .matchParentSize()
                .semantics { contentDescription = placeholder }
                .clickable(role = Role.Button, onClickLabel = placeholder, onClick = onClick),
        )
    }
}
