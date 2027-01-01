package com.personal.workbench.feature.memo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.workbench.data.MemoEntity
import com.personal.workbench.domain.TimeText
import com.personal.workbench.ui.EmptyState
import com.personal.workbench.ui.FormSheet
import com.personal.workbench.ui.LiquidButton
import com.personal.workbench.ui.SwipeDeleteContainer
import com.personal.workbench.ui.pressScale
import com.personal.workbench.ui.rememberPressInteraction

@Composable
fun MemoScreen(
    viewModel: MemoViewModel,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.snackbar) {
        val message = state.snackbar ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = if (state.undoAvailable) "撤销" else null,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete() else viewModel.consumeSnackbar()
    }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("快速备忘", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = state.draft,
                    onValueChange = { viewModel.setDraft(it) },
                    placeholder = { Text("写点什么，不用选分类、不用填时间") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                val addInteraction = rememberPressInteraction()
                LiquidButton(
                    onClick = { viewModel.addFromDraft() },
                    enabled = state.draft.isNotBlank(),
                    interactionSource = addInteraction,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("记下") }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.query,
            onValueChange = { viewModel.setQuery(it) },
            placeholder = { Text("搜索备忘内容") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))

        if (state.memos.isEmpty()) {
            EmptyState(
                text = if (state.query.isBlank()) "还没有备忘，在上面随手记一条" else "没有匹配的备忘",
                actionLabel = if (state.query.isBlank()) "开始记录" else "清空搜索",
                onAction = {
                    if (state.query.isBlank()) viewModel.setDraft(" ") else viewModel.setQuery("")
                }
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(state.memos, key = { it.id }) { memo ->
                    SwipeDeleteContainer(
                        onDelete = { viewModel.delete(memo) },
                        modifier = Modifier.animateItem()
                    ) {
                        MemoCard(
                            memo = memo,
                            onTogglePin = { viewModel.setPinned(memo, !memo.pinned) },
                            onEdit = { viewModel.openEditor(memo) },
                            onDelete = { viewModel.delete(memo) }
                        )
                    }
                }
            }
        }
    }

    if (state.editor.visible) {
        FormSheet(title = "编辑备忘", onDismiss = { viewModel.closeEditor() }) {
            OutlinedTextField(
                value = state.editor.text,
                onValueChange = { viewModel.updateEditor { e -> e.copy(text = it, error = null) } },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )
            state.editor.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(12.dp))
            val saveInteraction = rememberPressInteraction()
            LiquidButton(
                onClick = { viewModel.saveEditor() },
                interactionSource = saveInteraction,
                modifier = Modifier.fillMaxWidth()
            ) { Text("保存") }
        }
    }
}

@Composable
private fun MemoCard(
    memo: MemoEntity,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row {
                if (memo.pinned) {
                    Text("置顶", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                }
            }
            Text(memo.text, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Row {
                Text(
                    TimeText.relative(memo.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onTogglePin) { Text(if (memo.pinned) "取消置顶" else "置顶") }
                TextButton(onClick = onEdit) { Text("编辑") }
                TextButton(onClick = onDelete) { Text("删除") }
            }
        }
    }
}
