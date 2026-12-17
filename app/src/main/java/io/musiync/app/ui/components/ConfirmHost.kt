package io.musiync.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Asks before anything that can't be undone (deleting files, playlists).
 * The action runs in the app-level host's scope, so it still runs after the
 * menu that asked has closed.
 */
object ConfirmAsk {
    class Request(val title: String, val description: String, val confirmLabel: String, val action: suspend () -> Unit)

    val request = MutableStateFlow<Request?>(null)

    fun ask(title: String, description: String, confirmLabel: String = "Delete", action: suspend () -> Unit) {
        request.value = Request(title, description, confirmLabel, action)
    }
}

@Composable
fun ConfirmHost(hazeState: HazeState) {
    val asked by ConfirmAsk.request.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val request = asked ?: return
    ConfirmationAlert(
        hazeState = hazeState,
        title = request.title,
        description = request.description,
        confirmLabel = request.confirmLabel,
        onConfirm = {
            ConfirmAsk.request.value = null
            scope.launch { request.action() }
        },
        onDismiss = { ConfirmAsk.request.value = null },
    )
}
