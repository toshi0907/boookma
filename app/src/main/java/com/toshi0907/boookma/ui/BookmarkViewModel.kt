package com.toshi0907.boookma.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.toshi0907.boookma.backup.BackupFormat
import com.toshi0907.boookma.data.AppDatabase
import com.toshi0907.boookma.data.BookmarkFilter
import com.toshi0907.boookma.data.BookmarkRepository
import com.toshi0907.boookma.data.BookmarkWithTags
import com.toshi0907.boookma.data.Folder
import com.toshi0907.boookma.data.FolderFilter
import com.toshi0907.boookma.data.Tag
import com.toshi0907.boookma.title.TitleFetcher
import com.toshi0907.boookma.update.AppUpdateChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BookmarkViewModel(application: Application) : AndroidViewModel(application) {
    val repository = BookmarkRepository(AppDatabase.get(application))

    val folders: StateFlow<List<Folder>> =
        repository.allFolders.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val tags: StateFlow<List<Tag>> =
        repository.allTags.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _folderFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)
    val folderFilter = _folderFilter.asStateFlow()
    private val _tagFilter = MutableStateFlow<Set<Long>>(emptySet())
    val tagFilter = _tagFilter.asStateFlow()

    val visibleBookmarks: StateFlow<List<BookmarkWithTags>> =
        combine(repository.allBookmarks, _folderFilter, _tagFilter, tags) { items, folder, tagIds, allTags ->
            // 読み込み直後などで、存在しないタグが選択されたまま残らないようにする
            val validTagIds = tagIds.intersect(allTags.map { it.id }.toSet())
            BookmarkFilter.apply(items, folder, validTagIds)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** 何も絞り込んでいないときの件数(空表示の文言の切り替えに使う)。 */
    val totalCount: StateFlow<Int> =
        repository.allBookmarks.map { it.size }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    fun selectFolder(filter: FolderFilter) {
        _folderFilter.value = filter
    }

    fun toggleTag(tagId: Long) {
        _tagFilter.value = _tagFilter.value.let { if (tagId in it) it - tagId else it + tagId }
    }

    fun clearTagFilter() {
        _tagFilter.value = emptySet()
    }

    fun deleteFolder(id: Long) {
        viewModelScope.launch {
            repository.deleteFolder(id)
            // 削除したフォルダを表示中なら「すべて」に戻す
            if (_folderFilter.value == FolderFilter.InFolder(id)) _folderFilter.value = FolderFilter.All
        }
    }

    fun deleteTag(id: Long) {
        viewModelScope.launch {
            repository.deleteTag(id)
            _tagFilter.value = _tagFilter.value - id
        }
    }

    suspend fun fetchTitle(url: String): String? = withContext(Dispatchers.IO) { TitleFetcher.fetch(url) }

    // ---- 書き出し・読み込み ----

    /** [runCatching]と同じだが、コルーチンのキャンセルは失敗として扱わずにそのまま伝える。 */
    private inline fun <T> catchingFailure(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun exportTo(uri: Uri): Result<Int> = catchingFailure {
        val data = repository.exportData()
        val text = BackupFormat.encode(data)
        withContext(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            // 切り詰めモード"wt"に対応しない保存先もあるため、その場合は"w"で開き直す
            val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
                ?: resolver.openOutputStream(uri, "w")
                ?: error("ファイルを開けませんでした")
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        }
        data.bookmarks.size
    }

    suspend fun importFrom(uri: Uri): Result<Int> = catchingFailure {
        val text = withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: error("ファイルを開けませんでした")
        }
        val data = BackupFormat.decode(text)
        val count = repository.replaceAll(data)
        _folderFilter.value = FolderFilter.All
        _tagFilter.value = emptySet()
        count
    }

    // ---- アプリ内アップデート ----

    private val _update = MutableStateFlow<AppUpdateChecker.Result?>(null)
    val update = _update.asStateFlow()

    private var checkedOnLaunch = false

    fun checkUpdateOnLaunch() {
        if (checkedOnLaunch) return
        checkedOnLaunch = true
        checkUpdate()
    }

    fun checkUpdate() {
        viewModelScope.launch {
            _update.value = withContext(Dispatchers.IO) { AppUpdateChecker.check() }
        }
    }
}
