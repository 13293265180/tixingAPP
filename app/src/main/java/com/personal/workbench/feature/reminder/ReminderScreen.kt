package com.personal.workbench.feature.reminder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.workbench.domain.TimeText
import com.personal.workbench.domain.RingPolicy
import com.personal.workbench.domain.VibrationPatterns
import com.personal.workbench.reminder.ReminderNotifier
import com.personal.workbench.ui.Glass
import com.personal.workbench.ui.LiquidButton
import com.personal.workbench.ui.LiquidPill
import com.personal.workbench.ui.LiquidToggle
import com.personal.workbench.ui.SectionCard
import com.personal.workbench.ui.pressScale
import com.personal.workbench.ui.rememberPressInteraction
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderScreen(
    viewModel: ReminderViewModel,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    fun notificationAllowed(): Boolean =
        android.os.Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    var notificationGranted by remember { mutableStateOf(notificationAllowed()) }
    val requestNotification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationGranted = it
    }

    // 从系统「通知使用权」设置页返回时 Activity 只走 onResume，Compose 不会重新进入组合，
    // 因此必须按生命周期事件刷新，否则授权状态会停留在旧值。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermission()
        notificationGranted = notificationAllowed()
    }
    DisposableEffect(Unit) { onDispose { viewModel.stopPreview() } }
    LaunchedEffect(state.snackbar) {
        val message = state.snackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        viewModel.consumeSnackbar()
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("消息提醒（QQ / 微信）", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        SectionCard(title = "状态") {
            Text(state.status, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                if (state.permissionGranted) "通知使用权已开启 · 监听 QQ 与微信" else "需要开启通知使用权才能读取 QQ / 微信通知标题",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!state.permissionGranted) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }) { Text("去开启通知使用权") }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                }
            }) { Text("允许后台运行（免电池优化）") }
            if (!notificationGranted) {
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { requestNotification.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text("开启提醒通知权限（用于息屏提示）")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("提醒总开关", modifier = Modifier.weight(1f))
                LiquidToggle(checked = state.reminderEnabled, onCheckedChange = { viewModel.setEnabled(it) })
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "白名单（${state.whitelist.size}）") {
            if (state.whitelist.isEmpty()) {
                Text("还没有名单，只有名单里的人/群才会震动", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.whitelist.forEach { entry ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.keyword)
                        Text(
                            if (entry.type == "group") "群" else "好友",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { viewModel.setEntryEnabled(entry, !entry.enabled) }) {
                        Text(if (entry.enabled) "停用" else "启用")
                    }
                    TextButton(onClick = { viewModel.deleteEntry(entry) }) { Text("删除", color = Glass.accentRed) }
                }
            }
            Spacer(Modifier.height(8.dp))
            val addInteraction = rememberPressInteraction()
            LiquidButton(
                onClick = { viewModel.showAddDialog() },
                interactionSource = addInteraction,
                modifier = Modifier.fillMaxWidth()
            ) { Text("+ 添加") }
            Spacer(Modifier.height(4.dp))
            Text(
                "QQ / 微信通用：按通知标题里的名字 / 群名匹配，改备注后要同步改这里",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "震动节奏") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VibrationPatterns.presets.forEach { pattern ->
                    LiquidPill(
                        text = pattern.label,
                        selected = state.patternId == pattern.id,
                        onClick = { viewModel.choosePattern(pattern.id) }
                    )
                }
                LiquidPill(
                    text = "自定义",
                    selected = state.patternId == VibrationPatterns.CUSTOM_ID,
                    onClick = { viewModel.choosePattern(VibrationPatterns.CUSTOM_ID) }
                )
            }
            Text(
                "当前：${VibrationPatterns.labelOf(state.patternId)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            val previewInteraction = rememberPressInteraction()
            LiquidButton(
                onClick = { viewModel.preview() },
                interactionSource = previewInteraction,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.previewing) "停止试听" else "试听震动（持续）")
            }
            Text(
                "命中白名单消息时会按这个节奏持续震动，打开 App 或点「停止提醒」可停止",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = {
                context.sendBroadcast(Intent(ReminderNotifier.ACTION_TEST).setPackage(context.packageName))
            }) { Text("测试提醒（息屏亮屏 + 持续震动）") }
            TextButton(onClick = {
                context.sendBroadcast(Intent(ReminderNotifier.ACTION_TEST_WECHAT).setPackage(context.packageName))
            }) { Text("测试微信提醒（自检）") }
            if (state.customEditing) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.customDraft,
                    onValueChange = { viewModel.setCustomDraft(it) },
                    label = { Text("节奏毫秒序列，如 0,200,100,200") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row {
                    TextButton(onClick = { viewModel.cancelCustomEditing() }) { Text("取消") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { viewModel.saveCustomPattern() }) { Text("保存节奏") }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "响铃") {
            Text(
                "当前：${RingPolicy.label(state.ringMode)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RingPolicy.modes.forEach { mode ->
                    LiquidPill(
                        text = RingPolicy.shortLabel(mode),
                        selected = state.ringMode == mode,
                        onClick = { viewModel.setRingMode(mode) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LiquidButton(
                onClick = { viewModel.previewRing() },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (state.ringPreviewing) "停止试听响铃" else "试听响铃") }
            Spacer(Modifier.height(8.dp))
            Text(
                RingPolicy.description(state.ringMode),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "强制响铃走闹钟音量，静音/震动模式下也会响；系统勿扰若屏蔽闹钟需在系统设置里放行。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "命中记录") {
            if (state.hits.isEmpty()) {
                Text("还没有命中记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                state.hits.take(10).forEach { hit ->
                    val zoned = Instant.ofEpochMilli(hit.happenedAt).atZone(ZoneId.systemDefault())
                    Text(
                        "${TimeText.clock(zoned.hour, zoned.minute)} · ${hit.sourceTitle}（${hit.matchedKeyword}）",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(onClick = { viewModel.clearHits() }) { Text("清空记录") }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (state.firstRunPromptVisible) {
        AlertDialog(
            containerColor = Glass.dialogColor,
            shape = Glass.cardShape,
            onDismissRequest = { viewModel.dismissFirstRunPrompt() },
            title = { Text("需要通知使用权") },
            text = {
                Text("本 App 只读取 QQ / 微信通知的标题用来匹配白名单，不读取聊天内容、不联网。请在系统设置里为「提醒」开启通知使用权。")
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.dismissFirstRunPrompt()
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                }) { Text("去开启") }
            },
            dismissButton = { TextButton(onClick = { viewModel.dismissFirstRunPrompt() }) { Text("稍后") } }
        )
    }

    if (state.addDialogVisible) {
        AlertDialog(
            containerColor = Glass.dialogColor,
            shape = Glass.cardShape,
            onDismissRequest = { viewModel.hideAddDialog() },
            title = { Text("加入白名单") },
            text = {
                Column {
                    OutlinedTextField(
                        value = state.newKeyword,
                        onValueChange = { viewModel.setNewKeyword(it) },
                        label = { Text("联系人备注名或群名") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    Row {
                        LiquidPill(
                            text = "好友",
                            selected = state.newType == "friend",
                            onClick = { viewModel.setNewType("friend") }
                        )
                        Spacer(Modifier.width(8.dp))
                        LiquidPill(
                            text = "群",
                            selected = state.newType == "group",
                            onClick = { viewModel.setNewType("group") }
                        )
                    }
                }
            },
            confirmButton = { Button(onClick = { viewModel.addEntry() }) { Text("添加") } },
            dismissButton = { TextButton(onClick = { viewModel.hideAddDialog() }) { Text("取消") } }
        )
    }
}
