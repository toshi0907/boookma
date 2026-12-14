package com.toshi0907.boookma.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 書き出し・読み込み用のJSON形式。フォルダとタグは端末ごとに変わるIDではなく名前で参照する。
 * 形式を変える場合は[version]を上げ、古い形式も読み込めるようにすること。
 */
@Serializable
data class BackupData(
    val version: Int = CURRENT_VERSION,
    val exportedAt: Long,
    val folders: List<String>,
    val tags: List<String>,
    val bookmarks: List<BackupBookmark>,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

@Serializable
data class BackupBookmark(
    val url: String,
    val title: String,
    val folder: String? = null,
    val tags: List<String> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long,
)

object BackupFormat {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(data: BackupData): String = json.encodeToString(BackupData.serializer(), data)

    /** 不正な内容や新しすぎる形式の場合はIllegalArgumentExceptionを投げる。 */
    fun decode(text: String): BackupData {
        val data = try {
            json.decodeFromString(BackupData.serializer(), text)
        } catch (e: Exception) {
            throw IllegalArgumentException("ファイルの形式が正しくありません", e)
        }
        require(data.version <= BackupData.CURRENT_VERSION) { "このアプリより新しい形式のファイルです" }
        return data
    }
}
