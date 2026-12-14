package com.toshi0907.boookma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.toshi0907.boookma.data.BookmarkRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 保存・編集画面で何を開くか。 */
sealed interface EditTarget {
    /** 新規作成。[fromShare]がtrueなら、開いた時点で重複チェックとタイトルの自動取得を行う。 */
    data class New(val url: String = "", val titleHint: String? = null, val fromShare: Boolean = false) : EditTarget
    data class Existing(val id: Long, val notice: String? = null) : EditTarget
}

private const val DUPLICATE_NOTICE = "保存済みのURLです。既存のブックマークを開きました"

/**
 * 保存・編集画面。アプリ内の追加・編集と、共有メニューから開く画面の両方で使う。
 * [onFinished]は保存・削除・閉じる操作のあとに呼ばれる。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditScreen(
    viewModel: BookmarkViewModel,
    initialTarget: EditTarget,
    onFinished: () -> Unit,
) {
    val repository = viewModel.repository
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val folders by viewModel.folders.collectAsState()
    val allTags by viewModel.tags.collectAsState()

    // 画面回転などで作り直されても入力内容と開いている対象を保つため、rememberSaveableで持つ
    var editingId by rememberSaveable { mutableStateOf((initialTarget as? EditTarget.Existing)?.id) }
    var notice by remember { mutableStateOf((initialTarget as? EditTarget.Existing)?.notice) }
    var loaded by rememberSaveable { mutableStateOf(false) }
    var url by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var folderId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedTags = rememberSaveable(
        saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() }),
    ) { mutableStateListOf<String>() }
    var fetchingTitle by remember { mutableStateOf(false) }
    var duplicateOfId by remember { mutableStateOf<Long?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var folderMenuOpen by remember { mutableStateOf(false) }
    var newTag by rememberSaveable { mutableStateOf("") }

    // 開いている対象が変わった回数。タイトル取得の結果が古い対象のものか判定するのに使う
    var targetGeneration by remember { mutableIntStateOf(0) }

    /**
     * [overwriteEdited]がfalseなら、取得中にユーザーがタイトルを書き換えた場合は上書きしない。
     * 取得中にURLや開いているブックマークが変わった場合は、結果を捨てる。
     */
    suspend fun fetchTitleInto(overwriteEdited: Boolean) {
        val requestUrl = url.trim()
        if (requestUrl.isEmpty()) return
        val requestGeneration = targetGeneration
        val before = title
        fetchingTitle = true
        val fetched = try {
            viewModel.fetchTitle(requestUrl)
        } finally {
            fetchingTitle = false
        }
        if (url.trim() != requestUrl || targetGeneration != requestGeneration) return
        when {
            fetched == null -> snackbar.showSnackbar("タイトルを取得できませんでした。手入力してください")
            overwriteEdited || title == before -> title = fetched
        }
    }

    // 開く対象が決まったら内容を読み込む(作り直しで復元された場合は読み込み済みなので何もしない)
    LaunchedEffect(editingId) {
        // 対象が変わるたびに世代を進め、それまでに始めたタイトル取得の結果を無効にする(A→B→Aと戻った場合も)
        targetGeneration++
        if (loaded) return@LaunchedEffect
        val id = editingId
        if (id != null) {
            val item = repository.get(id)
            if (item == null) {
                onFinished()
                return@LaunchedEffect
            }
            url = item.bookmark.url
            title = item.bookmark.title
            folderId = item.bookmark.folderId
            selectedTags.clear()
            selectedTags.addAll(item.tags.map { it.name })
            loaded = true
            notice?.let {
                notice = null
                snackbar.showSnackbar(it)
            }
            return@LaunchedEffect
        }
        val newTarget = initialTarget as? EditTarget.New ?: EditTarget.New()
        if (newTarget.fromShare) {
            val existing = repository.findByUrl(newTarget.url)
            if (existing != null) {
                notice = DUPLICATE_NOTICE
                editingId = existing.id
                return@LaunchedEffect
            }
        }
        url = newTarget.url
        title = newTarget.titleHint.orEmpty()
        loaded = true
        if (newTarget.fromShare) fetchTitleInto(overwriteEdited = false)
    }

    fun save() {
        scope.launch {
            val trimmedUrl = url.trim()
            if (trimmedUrl.isEmpty()) {
                snackbar.showSnackbar("URLを入力してください")
                return@launch
            }
            val finalTitle = title.trim().ifEmpty { trimmedUrl }
            val result = try {
                repository.save(editingId, trimmedUrl, finalTitle, folderId, selectedTags.toList())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 編集中のブックマークが別の画面で削除された場合など
                snackbar.showSnackbar("保存できませんでした: ${e.message}")
                return@launch
            }
            when (result) {
                is BookmarkRepository.SaveResult.Saved -> onFinished()
                is BookmarkRepository.SaveResult.Duplicate -> duplicateOfId = result.existingId
            }
        }
    }

    fun addTagFromInput() {
        val name = newTag.trim()
        if (name.isNotEmpty() && name !in selectedTags) selectedTags.add(name)
        newTag = ""
    }

    val isExisting = editingId != null
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isExisting) "ブックマークを編集" else "ブックマークを保存") },
                navigationIcon = {
                    IconButton(onClick = onFinished) { Icon(Icons.Filled.Close, contentDescription = "閉じる") }
                },
                actions = {
                    if (isExisting) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "削除")
                        }
                    }
                    TextButton(enabled = loaded, onClick = { save() }) { Text("保存") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!loaded) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("URL") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("タイトル") },
                placeholder = { Text("空欄ならURLを使います") },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    if (fetchingTitle) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        IconButton(
                            enabled = url.isNotBlank(),
                            onClick = { scope.launch { fetchTitleInto(overwriteEdited = true) } },
                        ) { Icon(Icons.Filled.Refresh, contentDescription = "ページからタイトルを取得") }
                    }
                },
            )

            Text("フォルダ", style = MaterialTheme.typography.titleSmall)
            Box {
                OutlinedButton(onClick = { folderMenuOpen = true }) {
                    Text(folders.firstOrNull { it.id == folderId }?.name ?: "未分類")
                }
                DropdownMenu(expanded = folderMenuOpen, onDismissRequest = { folderMenuOpen = false }) {
                    DropdownMenuItem(text = { Text("未分類") }, onClick = {
                        folderId = null
                        folderMenuOpen = false
                    })
                    folders.forEach { folder ->
                        DropdownMenuItem(text = { Text(folder.name) }, onClick = {
                            folderId = folder.id
                            folderMenuOpen = false
                        })
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("+ 新しいフォルダ") }, onClick = {
                        folderMenuOpen = false
                        showNewFolder = true
                    })
                }
            }

            Text("タグ", style = MaterialTheme.typography.titleSmall)
            val tagNames = (allTags.map { it.name } + selectedTags.filter { n -> allTags.none { it.name == n } })
            if (tagNames.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tagNames.forEach { name ->
                        FilterChip(
                            selected = name in selectedTags,
                            onClick = { if (name in selectedTags) selectedTags.remove(name) else selectedTags.add(name) },
                            label = { Text(name) },
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newTag,
                    onValueChange = { newTag = it },
                    label = { Text("新しいタグ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addTagFromInput() }),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(enabled = newTag.isNotBlank(), onClick = { addTagFromInput() }) { Text("追加") }
            }
        }
    }

    if (showNewFolder) {
        NameInputDialog(
            title = "新しいフォルダ",
            confirmLabel = "作成",
            onConfirm = { name ->
                showNewFolder = false
                scope.launch { folderId = repository.addFolder(name) }
            },
            onDismiss = { showNewFolder = false },
        )
    }

    duplicateOfId?.let { existingId ->
        AlertDialog(
            onDismissRequest = { duplicateOfId = null },
            title = { Text("保存済みのURLです") },
            text = { Text("このURLは別のブックマークとして保存されています。既存のブックマークを開きますか？") },
            confirmButton = {
                TextButton(onClick = {
                    duplicateOfId = null
                    loaded = false
                    editingId = existingId
                }) { Text("既存を開く") }
            },
            dismissButton = { TextButton(onClick = { duplicateOfId = null }) { Text("キャンセル") } },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "ブックマークを削除",
            message = "「${title.ifBlank { url }}」を削除しますか？",
            confirmLabel = "削除",
            onConfirm = {
                confirmDelete = false
                val id = editingId ?: return@ConfirmDialog
                scope.launch {
                    repository.delete(id)
                    onFinished()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
