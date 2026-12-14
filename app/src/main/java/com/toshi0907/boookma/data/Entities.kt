package com.toshi0907.boookma.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "folders", indices = [Index(value = ["name"], unique = true)])
data class Folder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class Tag(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

/** [folderId]がnullのものは「未分類」。フォルダを削除すると所属していたブックマークは未分類になる。 */
@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = Folder::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["url"], unique = true), Index(value = ["folder_id"])],
)
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    @ColumnInfo(name = "folder_id") val folderId: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "bookmark_tags",
    primaryKeys = ["bookmark_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = Bookmark::class,
            parentColumns = ["id"],
            childColumns = ["bookmark_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Tag::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["tag_id"])],
)
data class BookmarkTag(
    @ColumnInfo(name = "bookmark_id") val bookmarkId: Long,
    @ColumnInfo(name = "tag_id") val tagId: Long,
)

data class BookmarkWithTags(
    @Embedded val bookmark: Bookmark,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = BookmarkTag::class,
            parentColumn = "bookmark_id",
            entityColumn = "tag_id",
        ),
    )
    val tags: List<Tag>,
)
