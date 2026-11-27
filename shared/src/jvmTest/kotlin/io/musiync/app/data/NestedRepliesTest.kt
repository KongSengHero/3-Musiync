package io.musiync.app.data

import io.musiync.app.data.innertube.Comment
import io.musiync.app.data.innertube.replyDepths
import io.musiync.app.data.innertube.replyParents
import kotlin.test.Test
import kotlin.test.assertEquals

class NestedRepliesTest {
    private fun c(author: String, text: String) =
        Comment(author, author, null, false, false, null, text, null, null, null, null)

    @Test
    fun eachReplyToAReplyGoesOneLevelFurtherIn() {
        val replies = listOf(
            c("@bob", "nice point"),                 // 0: to the top comment
            c("@carol", "@bob I disagree"),          // 1: to 0
            c("@dave", "@carol same"),               // 2: to 1
            c("@bob", "@dave really?"),              // 3: to 2
            c("@erin", "@alice thanks for posting"), // 4: to the top comment's author
            c("@frank", "@bobby who?"),              // 5: no earlier "@bobby"
            c("@gina", "@Bob agreed"),               // 6: to bob's latest reply (3), any case
        )
        val parents = replyParents(replies, "@alice")
        assertEquals(listOf(-1, 0, 1, 2, -1, -1, 3), parents.toList())
        assertEquals(listOf(1, 2, 3, 4, 1, 1, 5), replyDepths(parents).toList())
    }
}
