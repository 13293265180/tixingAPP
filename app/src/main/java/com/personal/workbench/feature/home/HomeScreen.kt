package com.personal.workbench.feature.home

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.workbench.domain.PlanLogic
import com.personal.workbench.domain.TimeText
import com.personal.workbench.ui.AppTab
import com.personal.workbench.ui.LiquidButton
import com.personal.workbench.ui.LiquidProgress
import com.personal.workbench.ui.Motion
import com.personal.workbench.ui.SectionCard
import com.personal.workbench.ui.pressScale
import com.personal.workbench.ui.rememberPressInteraction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    snackbarHostState: SnackbarHostState,
    onNavigate: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // 与提醒页同源：按 ON_RESUME 刷新，保证从系统设置返回后首页状态不滞留。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermission() }
    LaunchedEffect(state.snackbar) {
        val message = state.snackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        viewModel.consumeSnackbar()
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        // iOS 大标题：日期作主标题，副标题一行弱化
        Text("${state.date} ${state.weekday}", style = MaterialTheme.typography.headlineLarge)
        Text("今天", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))

        SectionCard(title = "今日计划") {
            Text("已完成 ${state.doneCount}/${state.totalCount}", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            // 完成数变化时进度条平滑追赶，而不是瞬间跳到新值
            val progressTarget = if (state.totalCount == 0) 0f else state.doneCount.toFloat() / state.totalCount
            val animatedProgress by animateFloatAsState(
                targetValue = progressTarget,
                animationSpec = Motion.indicatorSpring
            )
            LiquidProgress(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            if (state.undonePlans.isEmpty()) {
                Text(
                    if (state.totalCount == 0) "今天还没有计划" else "今天的事都做完了",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                state.undonePlans.take(3).forEach { plan ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = false, onCheckedChange = { viewModel.setPlanDone(plan, true) })
                        Text(plan.title, modifier = Modifier.weight(1f))
                        val time = PlanLogic.formatMinutes(plan.startMinutes)
                        if (time.isNotEmpty()) {
                            Text(time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            TextButton(onClick = { onNavigate(AppTab.PLAN) }) { Text("查看全部") }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "快速备忘") {
            val memoInteraction = rememberPressInteraction()
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.memoDraft,
                    onValueChange = { viewModel.setMemoDraft(it) },
                    placeholder = { Text("随手记一笔") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Spacer(Modifier.width(8.dp))
                LiquidButton(
                    onClick = { viewModel.addMemoFromHome() },
                    enabled = state.memoDraft.isNotBlank(),
                    interactionSource = memoInteraction,
                    modifier = Modifier
                ) {
                    Text("记下")
                }
            }
            state.recentMemo?.let { memo ->
                Spacer(Modifier.height(8.dp))
                Text(
                    "最近：${memo.text.take(40)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { onNavigate(AppTab.MEMO) }) { Text("查看全部") }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "消息提醒（QQ / 微信）") {
            val status = when {
                !state.permissionGranted -> "未开启通知使用权"
                !state.reminderEnabled -> "已暂停"
                else -> "守护中"
            }
            Text(status, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "白名单 ${state.whitelistCount} 个 · 今日命中 ${state.todayHits} 次",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.latestHit?.let { hit ->
                Text(
                    "最近 ${TimeText.clock(
                        java.time.Instant.ofEpochMilli(hit.happenedAt).atZone(java.time.ZoneId.systemDefault()).hour,
                        java.time.Instant.ofEpochMilli(hit.happenedAt).atZone(java.time.ZoneId.systemDefault()).minute
                    )} · ${hit.sourceTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { onNavigate(AppTab.REMINDER) }) { Text("管理") }
        }

        if (state.backupStale) {
            Spacer(Modifier.height(12.dp))
            SectionCard(title = "备份提醒") {
                Text(
                    if (state.lastBackupAt == 0L) "还没有导出过备份" else "距上次备份已超过 7 天",
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { onNavigate(AppTab.SETTINGS) }) { Text("去备份") }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
