package com.toshi0907.boookma.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.toshi0907.boookma.BuildConfig
import com.toshi0907.boookma.update.AppUpdateChecker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/** 名前の追加・変更・削除の対象。 */
private sealed interface NameEdit {
    data object AddFolder : NameEdit
    data object AddTag : NameEdit
    data class RenameFolder(val id: Long, val name: String) : NameEdit
    data class RenameTag(val id: Long, val name: String) : NameEdit
}

private sealed interface PendingDelete {
    data class Folder(val id: Long, val name: String) : PendingDelete
    data class Tag(val id: Long, val name: String) : PendingDelete
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageScreen(viewModel: BookmarkViewModel, onBack: () -> Unit) {
    val repository = viewModel.repository
    val folders by viewModel.folders.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val update by viewModel.update.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var nameEdit by remember { mutableStateOf<NameEdit?>(null) }
    var pendingDelete by remember { mutableStateOf<PendingDelete?>(null) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = viewModel.exportTo(uri)
            snackbar.showSnackbar(
                result.fold(
                    onSuccess = { "${it}件のブックマークを書き出しました" },
                    onFailure = { "書き出しに失敗しました: ${it.message}" },
                ),
            )
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImport = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("フォルダ・タグ管理") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item { SectionHeader("フォルダ") }
            items(folders, key = { "f${it.id}" }) { folder ->
                NameRow(
                    name = folder.name,
                    onRename = { nameEdit = NameEdit.RenameFolder(folder.id, folder.name) },
                    onDelete = { pendingDelete = PendingDelete.Folder(folder.id, folder.name) },
                )
            }
            item {
                OutlinedButton(
                    onClick = { nameEdit = NameEdit.AddFolder },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Text("フォルダを追加") }
                HorizontalDivider()
            }

            item { SectionHeader("タグ") }
            items(tags, key = { "t${it.id}" }) { tag ->
                NameRow(
                    name = "#${tag.name}",
                    onRename = { nameEdit = NameEdit.RenameTag(tag.id, tag.name) },
                    onDelete = { pendingDelete = PendingDelete.Tag(tag.id, tag.name) },
                )
            }
            item {
                OutlinedButton(
                    onClick = { nameEdit = NameEdit.AddTag },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Text("タグを追加") }
                HorizontalDivider()
            }

            item {
                SectionHeader("書き出し・読み込み")
                Text(
                    "すべてのブックマーク・フォルダ・タグをJSONファイルに保存します。読み込むと、今のデータはファイルの内容に置き換わります。",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                        exportLauncher.launch("boookma-$stamp.json")
                    }) { Text("書き出し") }
                    OutlinedButton(onClick = {
                        // JSONのMIMEタイプはファイルアプリによって異なるため、すべてのファイルから選べるようにする
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
                    }) { Text("読み込み") }
                }
                HorizontalDivider()
            }

            item {
                SectionHeader("アプリ情報")
                Text(
                    "ビルド番号: ${BuildConfig.BUILD_NUMBER.takeIf { it > 0 } ?: "不明(ローカルビルド)"}\n" +
                        "コミット: ${BuildConfig.GIT_COMMIT_SHA.take(7)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                when (val u = update) {
                    is AppUpdateChecker.Result.UpdateAvailable ->
                        UpdateBanner(u, Modifier.padding(16.dp))
                    AppUpdateChecker.Result.UpToDate ->
                        Text("最新のバージョンです", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    AppUpdateChecker.Result.CheckFailed ->
                        Text("アップデートを確認できませんでした", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    null -> Unit
                }
                OutlinedButton(
                    onClick = { viewModel.checkUpdate() },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Text("アップデートを確認") }
            }
        }
    }

    nameEdit?.let { edit ->
        val (title, initial) = when (edit) {
            NameEdit.AddFolder -> "フォルダを追加" to ""
            NameEdit.AddTag -> "タグを追加" to ""
            is NameEdit.RenameFolder -> "フォルダ名を変更" to edit.name
            is NameEdit.RenameTag -> "タグ名を変更" to edit.name
        }
        NameInputDialog(
            title = title,
            initial = initial,
            onConfirm = { name ->
                nameEdit = null
                scope.launch {
                    val ok = when (edit) {
                        NameEdit.AddFolder -> repository.addFolder(name).let { true }
                        NameEdit.AddTag -> repository.addTag(name).let { true }
                        is NameEdit.RenameFolder -> repository.renameFolder(edit.id, name)
                        is NameEdit.RenameTag -> repository.renameTag(edit.id, name)
                    }
                    if (!ok) snackbar.showSnackbar("「$name」は既にあります")
                }
            },
            onDismiss = { nameEdit = null },
        )
    }

    pendingDelete?.let { target ->
        val (title, message) = when (target) {
            is PendingDelete.Folder ->
                "フォルダを削除" to "「${target.name}」を削除しますか？\nこのフォルダのブックマークは「未分類」になります。"
            is PendingDelete.Tag ->
                "タグを削除" to "「#${target.name}」を削除しますか？\nブックマークからこのタグが外れます。"
        }
        ConfirmDialog(
            title = title,
            message = message,
            confirmLabel = "削除",
            onConfirm = {
                pendingDelete = null
                when (target) {
                    is PendingDelete.Folder -> viewModel.deleteFolder(target.id)
                    is PendingDelete.Tag -> viewModel.deleteTag(target.id)
                }
            },
            onDismiss = { pendingDelete = null },
        )
    }

    pendingImport?.let { uri ->
        ConfirmDialog(
            title = "読み込み",
            message = "今のブックマーク・フォルダ・タグはすべて削除され、ファイルの内容に置き換わります。よろしいですか？",
            confirmLabel = "読み込む",
            onConfirm = {
                pendingImport = null
                scope.launch {
                    val result = viewModel.importFrom(uri)
                    snackbar.showSnackbar(
                        result.fold(
                            onSuccess = { "${it}件のブックマークを読み込みました" },
                            onFailure = { "読み込みに失敗しました: ${it.message}" },
                        ),
                    )
                }
            },
            onDismiss = { pendingImport = null },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun NameRow(name: String, onRename: () -> Unit, onDelete: () -> Unit) {
    ListItem(
        headlineContent = { Text(name) },
        trailingContent = {
            Row {
                IconButton(onClick = onRename) { Icon(Icons.Filled.Edit, contentDescription = "名前を変更") }
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "削除") }
            }
        },
    )
}
