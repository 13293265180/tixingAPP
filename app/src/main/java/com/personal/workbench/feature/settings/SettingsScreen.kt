package com.personal.workbench.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.workbench.ui.Glass
import com.personal.workbench.ui.LiquidToggle
import com.personal.workbench.ui.SectionCard
import com.personal.workbench.ui.pressScale
import com.personal.workbench.ui.rememberPressInteraction
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = viewModel.exportJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    ?: throw IllegalStateException("无法写入文件")
                viewModel.onExportWritten()
            } catch (e: Exception) {
                viewModel.reportError("导出失败：${e.message}")
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (text == null) viewModel.reportError("读取备份文件失败") else viewModel.parseBackup(text)
        } catch (e: Exception) {
            viewModel.reportError("读取备份文件失败：${e.message}")
        }
    }

    LaunchedEffect(state.snackbar) {
        val message = state.snackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        viewModel.consumeSnackbar()
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("数据与设置", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(12.dp))

        SectionCard(title = "数据") {
            val exportInteraction = rememberPressInteraction()
            Button(
                onClick = { exportLauncher.launch("workbench-backup.json") },
                interactionSource = exportInteraction,
                modifier = Modifier.fillMaxWidth().pressScale(exportInteraction)
            ) {
                Text("导出备份")
            }
            TextButton(onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) }) {
                Text("从备份恢复")
            }
            Text(
                state.lastBackupText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { viewModel.showClearDialog() }) {
                Text("清空全部数据（二次确认）", color = MaterialTheme.colorScheme.error)
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "偏好") {
            PreferenceSwitch(
                label = "首页显示「备份提醒」",
                checked = state.settings.showBackupReminder,
                onChange = { viewModel.setShowBackupReminder(it) }
            )
            PreferenceSwitch(
                label = "勾选完成时轻震动",
                checked = state.settings.completionHaptic,
                onChange = { viewModel.setCompletionHaptic(it) }
            )
            PreferenceSwitch(
                label = "提醒总开关",
                checked = state.settings.reminderEnabled,
                onChange = { viewModel.setReminderEnabled(it) }
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "关于") {
            Text(
                "版本 1.0.0 · 数据只存在本机\n无账号、无联网、无统计上报",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    if (state.clearDialogVisible) {
        AlertDialog(
            containerColor = Glass.dialogColor,
            shape = Glass.cardShape,
            onDismissRequest = { viewModel.hideClearDialog() },
            title = { Text("清空全部数据") },
            text = { Text("将删除全部计划、备忘、白名单和命中记录，且不可恢复。建议先导出备份。") },
            confirmButton = {
                Button(onClick = { viewModel.confirmClear() }) { Text("确认清空") }
            },
            dismissButton = { TextButton(onClick = { viewModel.hideClearDialog() }) { Text("取消") } }
        )
    }

    state.pendingRestore?.let { backup ->
        AlertDialog(
            containerColor = Glass.dialogColor,
            shape = Glass.cardShape,
            onDismissRequest = { viewModel.cancelRestore() },
            title = { Text("确认恢复备份") },
            text = {
                Text(
                    "将用备份覆盖当前数据：计划 ${backup.data.plans.size} 条、备忘 ${backup.data.memos.size} 条、" +
                        "白名单 ${backup.data.whitelist.size} 个、命中记录 ${backup.data.hits.size} 条，偏好设置也会一并覆盖。\n" +
                        "恢复前会自动备份当前数据。"
                )
            },
            confirmButton = { Button(onClick = { viewModel.confirmRestore() }) { Text("确认恢复") } },
            dismissButton = { TextButton(onClick = { viewModel.cancelRestore() }) { Text("取消") } }
        )
    }
}

@Composable
private fun PreferenceSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    // 行间距拉开，避免多枚开关视觉上贴在一起；保证 44dp 可点区
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 8.dp).heightIn(min = 44.dp)
    ) {
        Text(label, modifier = Modifier.weight(1f))
        LiquidToggle(checked = checked, onCheckedChange = onChange)
    }
}
