package com.toshi0907.boookma

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.toshi0907.boookma.ui.BookmarkViewModel
import com.toshi0907.boookma.ui.BoookmaTheme
import com.toshi0907.boookma.ui.EditScreen
import com.toshi0907.boookma.ui.EditTarget
import com.toshi0907.boookma.ui.ListScreen
import com.toshi0907.boookma.ui.ManageScreen

private enum class Route { List, Edit, Manage }

private const val NEW_BOOKMARK = -1L

class MainActivity : ComponentActivity() {
    private val viewModel: BookmarkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BoookmaTheme {
                var route by rememberSaveable { mutableStateOf(Route.List) }
                // 編集画面で開くブックマークのID。NEW_BOOKMARKなら新規追加
                var editId by rememberSaveable { mutableLongStateOf(NEW_BOOKMARK) }
                // 同じIDを続けて開いたときも編集画面の状態を作り直すためのカウンタ
                var editSession by rememberSaveable { mutableLongStateOf(0L) }

                BackHandler(enabled = route != Route.List) { route = Route.List }

                when (route) {
                    Route.List -> ListScreen(
                        viewModel = viewModel,
                        onAdd = {
                            editId = NEW_BOOKMARK
                            editSession++
                            route = Route.Edit
                        },
                        onEdit = { id ->
                            editId = id
                            editSession++
                            route = Route.Edit
                        },
                        onManage = { route = Route.Manage },
                    )
                    Route.Edit -> androidx.compose.runtime.key(editSession) {
                        EditScreen(
                            viewModel = viewModel,
                            initialTarget = if (editId == NEW_BOOKMARK) EditTarget.New() else EditTarget.Existing(editId),
                            onFinished = { route = Route.List },
                        )
                    }
                    Route.Manage -> ManageScreen(viewModel = viewModel, onBack = { route = Route.List })
                }
            }
        }
    }
}
