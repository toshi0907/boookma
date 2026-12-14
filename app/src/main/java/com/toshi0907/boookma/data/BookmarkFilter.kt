package com.toshi0907.boookma.data

/** 一覧のフォルダ切り替え。 */
sealed interface FolderFilter {
    data object All : FolderFilter
    data object Unfiled : FolderFilter
    data class InFolder(val folderId: Long) : FolderFilter
}

object BookmarkFilter {
    /** フォルダの条件と、選んだタグを「すべて」持つ(AND)という条件で絞り込む。 */
    fun apply(
        items: List<BookmarkWithTags>,
        folder: FolderFilter,
        tagIds: Set<Long>,
    ): List<BookmarkWithTags> = items.filter { item ->
        val folderOk = when (folder) {
            FolderFilter.All -> true
            FolderFilter.Unfiled -> item.bookmark.folderId == null
            is FolderFilter.InFolder -> item.bookmark.folderId == folder.folderId
        }
        folderOk && item.tags.map { it.id }.containsAll(tagIds)
    }
}
