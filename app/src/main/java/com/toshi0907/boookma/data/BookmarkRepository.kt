package com.toshi0907.boookma.data

import androidx.room.withTransaction
import com.toshi0907.boookma.backup.BackupBookmark
import com.toshi0907.boookma.backup.BackupData

class BookmarkRepository(private val db: AppDatabase) {
    private val bookmarks = db.bookmarkDao()
    private val folders = db.folderDao()
    private val tags = db.tagDao()

    val allBookmarks = bookmarks.observeAll()
    val allFolders = folders.observeAll()
    val allTags = tags.observeAll()

    suspend fun get(id: Long): BookmarkWithTags? = bookmarks.getById(id)

    suspend fun findByUrl(url: String): Bookmark? = bookmarks.findByUrl(url.trim())

    sealed interface SaveResult {
        data class Saved(val id: Long) : SaveResult
        /** 同じURLが別のブックマークとして保存済み。 */
        data class Duplicate(val existingId: Long) : SaveResult
    }

    /**
     * [id]がnullなら新規作成、そうでなければ更新する。
     * [tagNames]に未登録のタグ名があれば作成する。
     */
    suspend fun save(
        id: Long?,
        url: String,
        title: String,
        folderId: Long?,
        tagNames: Collection<String>,
    ): SaveResult = db.withTransaction {
        val trimmedUrl = url.trim()
        val existing = bookmarks.findByUrl(trimmedUrl)
        if (existing != null && existing.id != id) {
            return@withTransaction SaveResult.Duplicate(existing.id)
        }
        // 画面を開いている間に選んだフォルダが削除されていたら未分類にする
        val validFolderId = folderId?.takeIf { fid -> folders.getAll().any { it.id == fid } }
        val now = System.currentTimeMillis()
        val savedId = if (id == null) {
            bookmarks.insert(
                Bookmark(url = trimmedUrl, title = title.trim(), folderId = validFolderId, createdAt = now, updatedAt = now),
            )
        } else {
            val current = bookmarks.getById(id)?.bookmark ?: error("ブックマークが見つかりません")
            bookmarks.update(current.copy(url = trimmedUrl, title = title.trim(), folderId = validFolderId, updatedAt = now))
            id
        }
        bookmarks.clearTags(savedId)
        val tagIds = tagNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { obtainTagId(it) }
        bookmarks.insertTags(tagIds.map { BookmarkTag(savedId, it) })
        SaveResult.Saved(savedId)
    }

    suspend fun delete(id: Long) = bookmarks.delete(id)

    /** 同名のフォルダがあればそのIDを返す。 */
    suspend fun addFolder(name: String): Long = db.withTransaction {
        folders.findByName(name.trim())?.id ?: folders.insert(Folder(name = name.trim()))
    }

    /** 同名のフォルダが他にあればfalse。 */
    suspend fun renameFolder(id: Long, name: String): Boolean = db.withTransaction {
        val other = folders.findByName(name.trim())
        if (other != null && other.id != id) return@withTransaction false
        folders.rename(id, name.trim())
        true
    }

    suspend fun deleteFolder(id: Long) = folders.delete(id)

    suspend fun addTag(name: String): Long = db.withTransaction { obtainTagId(name.trim()) }

    suspend fun renameTag(id: Long, name: String): Boolean = db.withTransaction {
        val other = tags.findByName(name.trim())
        if (other != null && other.id != id) return@withTransaction false
        tags.rename(id, name.trim())
        true
    }

    suspend fun deleteTag(id: Long) = tags.delete(id)

    private suspend fun obtainTagId(name: String): Long =
        tags.findByName(name)?.id ?: tags.insert(Tag(name = name))

    /** フォルダとブックマークを同じ時点の内容で読むため、1つのトランザクションで読む。 */
    suspend fun exportData(): BackupData = db.withTransaction {
        val folderList = folders.getAll()
        val folderNames = folderList.associate { it.id to it.name }
        BackupData(
            exportedAt = System.currentTimeMillis(),
            folders = folderList.map { it.name },
            tags = tags.getAll().map { it.name },
            bookmarks = bookmarks.getAll().map { item ->
                BackupBookmark(
                    url = item.bookmark.url,
                    title = item.bookmark.title,
                    folder = item.bookmark.folderId?.let { folderNames[it] },
                    tags = item.tags.map { it.name }.sorted(),
                    createdAt = item.bookmark.createdAt,
                    updatedAt = item.bookmark.updatedAt,
                )
            },
        )
    }

    /** 今のデータをすべて削除し、[data]の内容に置き換える。読み込んだブックマークの件数を返す。 */
    suspend fun replaceAll(data: BackupData): Int = db.withTransaction {
        bookmarks.deleteAll()
        folders.deleteAll()
        tags.deleteAll()
        val folderIds = mutableMapOf<String, Long>()
        val tagIds = mutableMapOf<String, Long>()
        suspend fun folderId(name: String) = folderIds.getOrPut(name) { folders.insert(Folder(name = name)) }
        suspend fun tagId(name: String) = tagIds.getOrPut(name) { tags.insert(Tag(name = name)) }
        data.folders.map { it.trim() }.filter { it.isNotEmpty() }.forEach { folderId(it) }
        data.tags.map { it.trim() }.filter { it.isNotEmpty() }.forEach { tagId(it) }
        val seenUrls = mutableSetOf<String>()
        data.bookmarks.forEach { b ->
            val url = b.url.trim()
            if (url.isEmpty() || !seenUrls.add(url)) return@forEach
            val id = bookmarks.insert(
                Bookmark(
                    url = url,
                    title = b.title.trim().ifEmpty { url },
                    folderId = b.folder?.trim()?.takeIf { it.isNotEmpty() }?.let { folderId(it) },
                    createdAt = b.createdAt,
                    updatedAt = b.updatedAt,
                ),
            )
            val ids = b.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { tagId(it) }
            bookmarks.insertTags(ids.map { BookmarkTag(id, it) })
        }
        seenUrls.size
    }
}
