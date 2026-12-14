package com.toshi0907.boookma.share

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.toshi0907.boookma.ui.BookmarkViewModel
import com.toshi0907.boookma.ui.BoookmaTheme
import com.toshi0907.boookma.ui.EditScreen
import com.toshi0907.boookma.ui.EditTarget

/** 他アプリの共有メニューから開く保存画面。保存したら閉じて共有元のアプリへ戻る。 */
class ShareActivity : ComponentActivity() {
    private val viewModel: BookmarkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val parsed = intent.takeIf { it.action == Intent.ACTION_SEND }?.let {
            SharedText.parse(it.getStringExtra(Intent.EXTRA_TEXT), it.getStringExtra(Intent.EXTRA_SUBJECT))
        }
        if (parsed == null) {
            Toast.makeText(this, "共有された内容にURLが見つかりませんでした", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        enableEdgeToEdge()
        setContent {
            BoookmaTheme {
                EditScreen(
                    viewModel = viewModel,
                    initialTarget = EditTarget.New(url = parsed.url, titleHint = parsed.titleHint, fromShare = true),
                    onFinished = { finish() },
                )
            }
        }
    }
}
