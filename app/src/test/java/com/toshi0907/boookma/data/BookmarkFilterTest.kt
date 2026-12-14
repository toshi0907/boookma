package com.toshi0907.boookma.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BookmarkFilterTest {
    private val kotlin = Tag(1, "kotlin")
    private val android = Tag(2, "android")

    private fun item(id: Long, folderId: Long?, vararg tags: Tag) =
        BookmarkWithTags(Bookmark(id, "https://$id", "$id", folderId, 0, 0), tags.toList())

    private val items = listOf(
        item(1, null, kotlin),
        item(2, 10, kotlin, android),
        item(3, 10),
        item(4, 20, android),
    )

    private fun ids(folder: FolderFilter, tags: Set<Long> = emptySet()) =
        BookmarkFilter.apply(items, folder, tags).map { it.bookmark.id }

    @Test
    fun folders() {
        assertEquals(listOf(1L, 2L, 3L, 4L), ids(FolderFilter.All))
        assertEquals(listOf(1L), ids(FolderFilter.Unfiled))
        assertEquals(listOf(2L, 3L), ids(FolderFilter.InFolder(10)))
    }

    @Test
    fun tagsAreCombinedWithAnd() {
        assertEquals(listOf(1L, 2L), ids(FolderFilter.All, setOf(1)))
        assertEquals(listOf(2L), ids(FolderFilter.All, setOf(1, 2)))
        assertEquals(listOf(2L), ids(FolderFilter.InFolder(10), setOf(2)))
    }
}
