package com.toshi0907.boookma.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toshi0907.boookma.data.BookmarkWithTags
import com.toshi0907.boookma.data.FolderFilter
import com.toshi0907.boookma.update.AppUpdateChecker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    viewModel: BookmarkViewModel,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onManage: () -> Unit,
) {
    val context = LocalContext.current
    val bookmarks by viewModel.visibleBookmarks.collectAsState()
    val totalCount by viewModel.totalCount.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val folderFilter by viewModel.folderFilter.collectAsState()
    val tagFilter by viewModel.tagFilter.collectAsState()
    val update by viewModel.update.collectAsState()

    LaunchedEffect(Unit) { viewModel.checkUpdateOnLaunch() }

    val folderNames = folders.associate { it.id to it.name }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Boookma") },
                actions = {
                    IconButton(onClick = onManage) {
                        Icon(Icons.Filled.Settings, contentDescription = "フォルダ・タグ管理")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = "追加") }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            (update as? AppUpdateChecker.Result.UpdateAvailable)?.let {
                UpdateBanner(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }

            // フォルダの切り替え
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = folderFilter == FolderFilter.All,
                    onClick = { viewModel.selectFolder(FolderFilter.All) },
                    label = { Text("すべて") },
                )
                FilterChip(
                    selected = folderFilter == FolderFilter.Unfiled,
                    onClick = { viewModel.selectFolder(FolderFilter.Unfiled) },
                    label = { Text("未分類") },
                )
                folders.forEach { folder ->
                    val filter = FolderFilter.InFolder(folder.id)
                    FilterChip(
                        selected = folderFilter == filter,
                        onClick = { viewModel.selectFolder(filter) },
                        label = { Text(folder.name) },
                    )
                }
            }

            // タグの絞り込み(選んだタグをすべて持つものを表示)
            if (tags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tags.forEach { tag ->
                        FilterChip(
                            selected = tag.id in tagFilter,
                            onClick = { viewModel.toggleTag(tag.id) },
                            label = { Text("#${tag.name}") },
                        )
                    }
                    if (tagFilter.isNotEmpty()) {
                        TextButton(onClick = { viewModel.clearTagFilter() }) { Text("解除") }
                    }
                }
            }

            HorizontalDivider()

            if (bookmarks.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (totalCount == 0) {
                            "まだブックマークがありません。\n他のアプリの共有メニューから「Boookmaに保存」を選ぶか、右下の＋から追加できます。"
                        } else {
                            "条件に合うブックマークがありません"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                // 最後の行の編集ボタンが右下の追加ボタンに隠れないよう、下に余白を空ける
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(bookmarks, key = { it.bookmark.id }) { item ->
                        BookmarkRow(
                            item = item,
                            folderName = item.bookmark.folderId?.let { folderNames[it] },
                            onOpen = { openInBrowser(context, item.bookmark.url) },
                            onEdit = { onEdit(item.bookmark.id) },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarkRow(
    item: BookmarkWithTags,
    folderName: String?,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
) {
    val meta = buildList {
        add(folderName ?: "未分類")
        item.tags.sortedBy { it.name }.forEach { add("#${it.name}") }
    }.joinToString("  ")
    ListItem(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        headlineContent = { Text(item.bookmark.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column {
                Text(item.bookmark.url, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        },
        trailingContent = {
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "編集") }
        },
    )
}
