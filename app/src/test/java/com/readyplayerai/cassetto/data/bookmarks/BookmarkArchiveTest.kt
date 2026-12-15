package com.readyplayerai.cassetto.data.bookmarks

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class BookmarkArchiveTest {

    @Test
    fun `excludingArchived keeps active bookmarks in order`() {
        val bookmarks = listOf(
            bookmark("a"),
            bookmark("b", archived = true),
            bookmark("c"),
        )

        assertEquals(listOf("a", "c"), bookmarks.excludingArchived().map { it.id })
    }

    @Test
    fun `withoutBookmark drops only the matching id`() {
        val bookmarks = listOf(
            bookmark("a"),
            bookmark("b"),
            bookmark("c"),
        )

        assertEquals(listOf("a", "c"), bookmarks.withoutBookmark("b").map { it.id })
    }

    @Test
    fun `withoutBookmark is a no-op for an unknown id`() {
        val bookmarks = listOf(
            bookmark("a"),
            bookmark("b"),
        )

        assertEquals(bookmarks, bookmarks.withoutBookmark("missing"))
    }

    private fun bookmark(id: String, archived: Boolean = false) = Bookmark(
        id = id,
        title = id,
        sourceLabel = "example.com",
        url = "https://example.com/$id",
        note = null,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        favourited = false,
        archived = archived,
        kind = BookmarkKind.LINK,
        tags = emptyList(),
        summary = null,
    )
}
