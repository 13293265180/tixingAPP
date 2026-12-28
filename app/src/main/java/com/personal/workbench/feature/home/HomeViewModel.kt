package com.personal.workbench.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.workbench.data.HitRecordEntity
import com.personal.workbench.data.MemoEntity
import com.personal.workbench.data.MemoStore
import com.personal.workbench.data.PlanEntity
import com.personal.workbench.data.PlanStore
import com.personal.workbench.data.ReminderStore
import com.personal.workbench.domain.PlanLogic
import com.personal.workbench.domain.TimeText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val date: String = "",
    val weekday: String = "",
    val undonePlans: List<PlanEntity> = emptyList(),
    val doneCount: Int = 0,
    val totalCount: Int = 0,
    val recentMemo: MemoEntity? = null,
    val memoDraft: String = "",
    val reminderEnabled: Boolean = true,
    val permissionGranted: Boolean = false,
    val whitelistCount: Int = 0,
    val todayHits: Int = 0,
    val latestHit: HitRecordEntity? = null,
    val lastBackupAt: Long = 0L,
    val showBackupReminder: Boolean = true,
    val backupStale: Boolean = false,
    val snackbar: String? = null
)

/** 首页不存自有数据，只把四个模块聚合成一屏摘要，并提供两个快捷写入口 */
class HomeViewModel(
    private val plans: PlanStore,
    private val memos: MemoStore,
    private val reminders: ReminderStore,
    private val todayProvider: () -> String = { PlanLogic.today() },
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val permissionProvider: () -> Boolean = { true },
    private val onCompleted: () -> Unit = {}
) : ViewModel() {

    private val _state = MutableStateFlow(
        HomeUiState(
            date = todayProvider(),
            weekday = TimeText.weekday(todayProvider()),
            permissionGranted = permissionProvider()
        )
    )
    val state = _state.asStateFlow()

    init {
        val today = todayProvider()
        viewModelScope.launch {
            plans.observe(today).collect { list ->
                val (undone, done) = PlanLogic.splitDone(PlanLogic.sort(list))
                _state.update { it.copy(undonePlans = undone, doneCount = done.size, totalCount = list.size) }
            }
        }
        viewModelScope.launch {
            memos.observeAll().collect { list -> _state.update { it.copy(recentMemo = list.firstOrNull()) } }
        }
        viewModelScope.launch {
            reminders.observeWhitelist().collect { list -> _state.update { it.copy(whitelistCount = list.size) } }
        }
        viewModelScope.launch {
            reminders.observeTodayHits(PlanLogic.dayStartMillis(today))
                .collect { count -> _state.update { it.copy(todayHits = count) } }
        }
        viewModelScope.launch {
            reminders.observeLatestHit().collect { hit -> _state.update { it.copy(latestHit = hit) } }
        }
        viewModelScope.launch {
            reminders.settings.collect { settings ->
                _state.update {
                    it.copy(
                        reminderEnabled = settings.reminderEnabled,
                        showBackupReminder = settings.showBackupReminder,
                        lastBackupAt = settings.lastBackupAt,
                        backupStale = settings.showBackupReminder && isStale(settings.lastBackupAt)
                    )
                }
            }
        }
    }

    private fun isStale(lastBackupAt: Long): Boolean {
        if (lastBackupAt <= 0L) return true
        return clock() - lastBackupAt > 7L * 24 * 60 * 60 * 1000
    }

    fun refreshPermission() {
        _state.update { it.copy(permissionGranted = permissionProvider(), backupStale = it.showBackupReminder && isStale(it.lastBackupAt)) }
    }

    fun setMemoDraft(value: String) {
        _state.update { it.copy(memoDraft = value) }
    }

    /** 首页不跳转直接记备忘 */
    fun addMemoFromHome() {
        val text = state.value.memoDraft
        if (text.isBlank()) return
        viewModelScope.launch {
            memos.add(text)
            _state.update { it.copy(memoDraft = "", snackbar = "已记下") }
        }
    }

    /** 首页卡片内直接勾选计划 */
    fun setPlanDone(plan: PlanEntity, done: Boolean) {
        viewModelScope.launch {
            plans.setDone(plan, done)
            if (done) onCompleted()
        }
    }

    fun consumeSnackbar() {
        _state.update { it.copy(snackbar = null) }
    }
}
