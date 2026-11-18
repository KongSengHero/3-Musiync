package io.musiync.app.ui.shell

/** The user's bottom bar: which [NavTab]s, in what order. Pure, so it is unit tested. */
object NavConfig {
    val DEFAULT: List<NavTab> = listOf(NavTab.HomeFeed, NavTab.Explore, NavTab.Star, NavTab.Library)
    const val MIN_TABS = 2
    val MAX_TABS: Int = NavTab.entries.size

    fun isValid(tabs: List<NavTab>): Boolean =
        tabs.size in MIN_TABS..MAX_TABS && tabs.toSet().size == tabs.size

    fun encode(tabs: List<NavTab>): String = tabs.joinToString(",") { it.key }

    /** Reads a stored value; anything unknown, duplicated or out of bounds gives [DEFAULT]. */
    fun decode(raw: String?): List<NavTab> {
        val parsed = raw?.split(',')?.map { NavTab.fromKey(it.trim()) } ?: return DEFAULT
        val tabs = parsed.filterNotNull()
        return if (tabs.size == parsed.size && isValid(tabs)) tabs else DEFAULT
    }

    /** Removes [tab] if shown (never below [MIN_TABS]); otherwise appends it (never above [MAX_TABS]). */
    fun toggle(tabs: List<NavTab>, tab: NavTab): List<NavTab> = when {
        tab in tabs -> if (tabs.size > MIN_TABS) tabs - tab else tabs
        tabs.size < MAX_TABS -> tabs + tab
        else -> tabs
    }

    /** Moves the tab at [from] to [to]; an out-of-range index changes nothing. */
    fun move(tabs: List<NavTab>, from: Int, to: Int): List<NavTab> {
        if (from !in tabs.indices || to !in tabs.indices) return tabs
        return tabs.toMutableList().apply { add(to, removeAt(from)) }
    }
}
