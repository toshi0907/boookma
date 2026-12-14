package com.toshi0907.boookma.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * スキーマを変更するときは[version]を上げ、対応するMigrationを必ず追加すること
 * (追加しないと既存の端末内データが失われる)。
 */
@Database(
    entities = [Bookmark::class, Folder::class, Tag::class, BookmarkTag::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun folderDao(): FolderDao
    abstract fun tagDao(): TagDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "boookma.db",
                ).build().also { instance = it }
            }
    }
}
