package io.musiync.app.data

import io.musiync.app.data.innertube.Comment
import io.musiync.app.data.innertube.nestedReplies
import kotlin.test.Test
import kotlin.test.assertEquals

class NestedRepliesTest {
    private fun c(author: String, text: String) =
        Comment(author, author, null, false, false, null, text, null, null, null, null)

    @Test
    fun aReplyToAReplyGoesOneLevelInAndNoFurther() {
        val replies = listOf(
            c("@bob", "nice point"),                 // B: to the top comment
            c("@carol", "@bob I disagree"),          // C: to B -> nested
            c("@dave", "@carol same"),               // D: to C -> stays nested
            c("@erin", "@alice thanks for posting"), // to the top comment's author -> not nested
            c("@frank", "@bobby who?"),              // no earlier "@bobby" -> not nested
        )
        assertEquals(setOf(1, 2), nestedReplies(replies, "@alice"))
    }
}
