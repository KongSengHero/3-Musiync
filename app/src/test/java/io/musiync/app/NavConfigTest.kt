package io.musiync.app

import io.musiync.app.ui.shell.NavConfig
import io.musiync.app.ui.shell.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavConfigTest {
    @Test
    fun defaultIsHomeExploreStarLibrary() {
        assertEquals(listOf(NavTab.HomeFeed, NavTab.Explore, NavTab.Star, NavTab.Library), NavConfig.DEFAULT)
        assertTrue(NavConfig.isValid(NavConfig.DEFAULT))
    }

    @Test
    fun idsKeepTheOldTabNumbers() {
        assertEquals(0, NavTab.HomeFeed.id)
        assertEquals(1, NavTab.Explore.id)
        assertEquals(2, NavTab.Library.id)
        assertEquals(3, NavTab.Star.id)
    }

    @Test
    fun decodeNullOrBlankFallsBack() {
        assertEquals(NavConfig.DEFAULT, NavConfig.decode(null))
        assertEquals(NavConfig.DEFAULT, NavConfig.decode(""))
    }

    @Test
    fun decodeReadsAValidOrderedList() {
        assertEquals(listOf(NavTab.Library, NavTab.Explore), NavConfig.decode("library,explore"))
    }

    @Test
    fun decodeRejectsUnknownDuplicateAndTooShort() {
        assertEquals(NavConfig.DEFAULT, NavConfig.decode("library,bogus"))
        assertEquals(NavConfig.DEFAULT, NavConfig.decode("library,library"))
        assertEquals(NavConfig.DEFAULT, NavConfig.decode("library"))
    }

    @Test
    fun encodeRoundTrips() {
        val tabs = listOf(NavTab.Star, NavTab.HomeFeed, NavTab.Library)
        assertEquals(tabs, NavConfig.decode(NavConfig.encode(tabs)))
    }

    @Test
    fun toggleOffKeepsTheMinimum() {
        val two = listOf(NavTab.HomeFeed, NavTab.Explore)
        assertEquals(two, NavConfig.toggle(two, NavTab.Explore))
        assertEquals(
            listOf(NavTab.HomeFeed, NavTab.Explore, NavTab.Library),
            NavConfig.toggle(NavConfig.DEFAULT, NavTab.Star),
        )
    }

    @Test
    fun toggleOnAppendsAndRespectsTheMaximum() {
        val three = listOf(NavTab.HomeFeed, NavTab.Explore, NavTab.Library)
        assertEquals(three + NavTab.Star, NavConfig.toggle(three, NavTab.Star))
        // A full bar has no tab left to add, so toggling a shown tab only removes it.
        assertTrue(NavConfig.isValid(NavConfig.DEFAULT))
        assertFalse(NavConfig.isValid(NavConfig.DEFAULT + NavTab.Star))
    }

    @Test
    fun moveReorders() {
        assertEquals(
            listOf(NavTab.Explore, NavTab.HomeFeed, NavTab.Star, NavTab.Library),
            NavConfig.move(NavConfig.DEFAULT, 0, 1),
        )
        assertEquals(NavConfig.DEFAULT, NavConfig.move(NavConfig.DEFAULT, 0, -1))
        assertEquals(NavConfig.DEFAULT, NavConfig.move(NavConfig.DEFAULT, 3, 4))
    }
}
