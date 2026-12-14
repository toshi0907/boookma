package com.toshi0907.boookma.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.toshi0907.boookma.update.AppUpdateChecker
import com.toshi0907.boookma.update.AppUpdateInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun openInBrowser(context: Context, url: String) {
    val uri = Uri.parse(url.trim())
    // file:などをほかのアプリに渡すと例外で落ちることがあるため、http/httpsだけを開く
    if (uri.scheme?.lowercase() !in setOf("http", "https")) {
        Toast.makeText(context, "http/https以外のURLは開けません", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "このURLを開けるアプリがありません", Toast.LENGTH_SHORT).show()
    }
}

/** 新しいAPKをダウンロードしてインストーラーを開く。必要なら「不明なアプリ」の許可画面へ誘導する。 */
@Composable
fun UpdateBanner(update: AppUpdateChecker.Result.UpdateAvailable, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("新しいバージョン(ビルド ${update.buildNumber})があります", modifier = Modifier.weight(1f))
            Button(
                enabled = !downloading,
                onClick = { startUpdate(context, scope, update.downloadUrl, onBusy = { downloading = it }) },
            ) { Text(if (downloading) "取得中…" else "更新") }
        }
    }
}

private fun startUpdate(
    context: Context,
    scope: CoroutineScope,
    downloadUrl: String,
    onBusy: (Boolean) -> Unit,
) {
    if (!AppUpdateInstaller.hasInstallPermission(context)) {
        Toast.makeText(context, "このアプリからのインストールを許可してから、もう一度「更新」を押してください", Toast.LENGTH_LONG).show()
        context.startActivity(AppUpdateInstaller.unknownSourcesSettingsIntent(context))
        return
    }
    scope.launch {
        onBusy(true)
        try {
            val file = withContext(Dispatchers.IO) { AppUpdateInstaller.download(context, downloadUrl) }
            context.startActivity(AppUpdateInstaller.installIntent(context, file))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Toast.makeText(context, "ダウンロードに失敗しました", Toast.LENGTH_SHORT).show()
        } finally {
            onBusy(false)
        }
    }
}

/** 名前を1つ入力してもらうダイアログ(フォルダ・タグの追加と名前変更に使う)。 */
@Composable
fun NameInputDialog(
    title: String,
    initial: String = "",
    confirmLabel: String = "保存",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("名前") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name.trim()) }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}
