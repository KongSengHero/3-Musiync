package io.musiync.app.ui.shell

/**
 * A destination the bottom bar can show. [id] is what the shell stores as the
 * selected tab and must never change: it is the old BitChord tab number
 * (Home 0, Explore 1, Library 2), with Star taking the slot Search left.
 * [key] is what is persisted.
 */
enum class NavTab(val id: Int, val key: String) {
    HomeFeed(0, "home_feed"),
    Explore(1, "explore"),
    Library(2, "library"),
    Star(3, "star"),
    ;

    companion object {
        fun fromKey(key: String): NavTab? = entries.firstOrNull { it.key == key }
    }
}
