package com.personal.workbench.feature.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.workbench.data.PlanEntity
import com.personal.workbench.domain.PlanLogic
import com.personal.workbench.ui.EmptyState
import com.personal.workbench.ui.FormSheet
import com.personal.workbench.ui.LiquidButton
import com.personal.workbench.ui.LiquidPill
import com.personal.workbench.ui.SwipeDeleteContainer
import com.personal.workbench.ui.TimePickerDialog
import com.personal.workbench.ui.pressScale
import com.personal.workbench.ui.rememberPressInteraction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    viewModel: PlanViewModel,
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("今日计划", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            Text("剩 ${state.undone.size} 件", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = state.date == state.today,
                onClick = { viewModel.selectDate(state.today) },
                shape = MaterialTheme.shapes.medium
            ) { Text("今天 ${state.today.substring(5)}") }
            SegmentedButton(
                selected = state.date != state.today,
                onClick = { viewModel.selectDate(PlanLogic.plusDays(state.today, 1)) },
                shape = MaterialTheme.shapes.medium
            ) { Text("明天") }
        }
        Spacer(Modifier.height(8.dp))

        if (state.undone.isEmpty() && state.done.isEmpty()) {
            EmptyState(
                text = "这一天还没有计划，从一件小事开始",
                actionLabel = "添加计划",
                onAction = { viewModel.openEditor(null) }
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(state.undone, key = { it.id }) { plan ->
                    SwipeDeleteContainer(
                        onDelete = { viewModel.delete(plan) },
                        modifier = Modifier.animateItem()
                    ) {
                        PlanRow(plan = plan, onToggle = { viewModel.setDone(plan, it) }, onClick = { viewModel.openEditor(plan) })
                    }
                }
                if (state.done.isNotEmpty()) {
                    item(key = "done_header") {
                        TextButton(
                            onClick = { viewModel.toggleDoneCollapsed() },
                            modifier = Modifier.animateItem()
                        ) {
                            Text(if (state.doneCollapsed) "已完成 ${state.done.size} 条（展开）" else "已完成 ${state.done.size} 条（收起）")
                        }
                    }
                    if (!state.doneCollapsed) {
                        items(state.done, key = { it.id }) { plan ->
                            SwipeDeleteContainer(
                                onDelete = { viewModel.delete(plan) },
                                modifier = Modifier.animateItem()
                            ) {
                                PlanRow(plan = plan, onToggle = { viewModel.setDone(plan, it) }, onClick = { viewModel.openEditor(plan) })
                            }
                        }
                    }
                }
            }
        }

        val addInteraction = rememberPressInteraction()
        LiquidButton(
            onClick = { viewModel.openEditor(null) },
            interactionSource = addInteraction,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("+ 添加计划")
        }
        if (state.date == state.today && state.undone.isNotEmpty()) {
            TextButton(onClick = { viewModel.postponeUnfinished() }, modifier = Modifier.fillMaxWidth()) {
                Text("未完成顺延到明天")
            }
        }
    }

    if (state.editor.visible) {
        PlanEditorSheet(viewModel = viewModel)
    }
}

@Composable
private fun PlanRow(plan: PlanEntity, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = plan.done, onCheckedChange = onToggle)
        Column(Modifier.weight(1f)) {
            Text(
                plan.title,
                textDecoration = if (plan.done) TextDecoration.LineThrough else null,
                color = if (plan.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
            val time = PlanLogic.formatRange(plan.startMinutes, plan.endMinutes)
            val meta = listOfNotNull(
                time.takeIf { it.isNotEmpty() },
                if (plan.priority == 1) "高优先" else null
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    HorizontalDivider()
}

@Composable
private fun PlanEditorSheet(viewModel: PlanViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editor = state.editor
    var showStart by remember { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }

    FormSheet(title = "计划", onDismiss = { viewModel.closeEditor() }) {
        OutlinedTextField(
            value = editor.title,
            onValueChange = { viewModel.updateEditor { e -> e.copy(title = it, error = null) } },
            label = { Text("要做什么") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { showStart = true }) {
                Text(if (editor.start == null) "设开始时间" else PlanLogic.formatMinutes(editor.start))
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { showEnd = true }) {
                Text(if (editor.end == null) "设结束时间" else PlanLogic.formatMinutes(editor.end))
            }
            if (editor.start != null || editor.end != null) {
                TextButton(onClick = { viewModel.updateEditor { e -> e.copy(start = null, end = null) } }) {
                    Text("清除")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiquidPill(
                text = "普通",
                selected = editor.priority == 0,
                onClick = { viewModel.updateEditor { e -> e.copy(priority = 0) } }
            )
            LiquidPill(
                text = "高优先",
                selected = editor.priority == 1,
                onClick = { viewModel.updateEditor { e -> e.copy(priority = 1) } }
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = editor.note,
            onValueChange = { viewModel.updateEditor { e -> e.copy(note = it) } },
            label = { Text("备注（可选）") },
            modifier = Modifier.fillMaxWidth()
        )
        editor.error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(16.dp))
        val saveInteraction = rememberPressInteraction()
        LiquidButton(
            onClick = { viewModel.saveEditor() },
            interactionSource = saveInteraction,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("保存")
        }
    }

    if (showStart) {
        TimePickerDialog(
            initialMinutes = editor.start,
            onConfirm = { value ->
                viewModel.updateEditor { e -> e.copy(start = value, error = null) }
                showStart = false
            },
            onDismiss = { showStart = false }
        )
    }
    if (showEnd) {
        TimePickerDialog(
            initialMinutes = editor.end,
            onConfirm = { value ->
                viewModel.updateEditor { e -> e.copy(end = value, error = null) }
                showEnd = false
            },
            onDismiss = { showEnd = false }
        )
    }
}
