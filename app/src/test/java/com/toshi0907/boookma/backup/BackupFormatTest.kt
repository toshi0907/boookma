package com.toshi0907.boookma.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupFormatTest {
    private val sample = BackupData(
        exportedAt = 1_700_000_000_000,
        folders = listOf("仕事", "趣味"),
        tags = listOf("kotlin", "あとで読む"),
        bookmarks = listOf(
            BackupBookmark("https://a.example", "A", "仕事", listOf("kotlin"), 1, 2),
            BackupBookmark("https://b.example", "B", null, emptyList(), 3, 4),
        ),
    )

    @Test
    fun roundTrip() {
        assertEquals(sample, BackupFormat.decode(BackupFormat.encode(sample)))
    }

    @Test
    fun unknownKeysAreIgnored() {
        val json = """{"version":1,"exportedAt":0,"folders":[],"tags":[],"bookmarks":[
            {"url":"https://a","title":"A","createdAt":1,"updatedAt":2,"extra":true}],"future":1}"""
        val data = BackupFormat.decode(json)
        assertEquals(null, data.bookmarks.single().folder)
        assertEquals(emptyList<String>(), data.bookmarks.single().tags)
    }

    @Test
    fun invalidContent() {
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.decode("not json") }
    }

    @Test
    fun newerVersionIsRejected() {
        val json = """{"version":99,"exportedAt":0,"folders":[],"tags":[],"bookmarks":[]}"""
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.decode(json) }
    }
}
