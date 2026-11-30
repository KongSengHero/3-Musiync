package io.musiync.app.ui.screens

import io.musiync.app.data.innertube.ChannelItem
import io.musiync.app.data.innertube.FeedVideo
import kotlin.test.Test
import kotlin.test.assertEquals

class SubscriptionsFilterTest {
    private fun video(id: String, published: String?, live: Boolean = false) = ChannelItem.Video(
        FeedVideo(id, id, "c", null, null, null, null, published, live),
    )

    private val upload = video("up", "3 hours ago")
    private val old = video("old", "2 days ago")
    private val stream = video("live", "Streamed 1 hour ago")
    private val post = ChannelItem.Post(text = "hi", publishedText = "5 minutes ago", likesText = null, imageUrl = null)
    private val all = listOf(upload, old, stream, post)

    @Test
    fun eachChipKeepsItsRows() {
        assertEquals(all, subscriptionsFilter("All", all))
        assertEquals(listOf(upload, stream, post), subscriptionsFilter("Today", all))
        assertEquals(listOf(upload, old), subscriptionsFilter("Videos", all))
        assertEquals(listOf(stream), subscriptionsFilter("Live", all))
        assertEquals(listOf<ChannelItem>(post), subscriptionsFilter("Posts", all))
    }
}
