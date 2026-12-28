package com.personal.workbench.feature.reminder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.workbench.data.HitRecordEntity
import com.personal.workbench.data.ReminderStore
import com.personal.workbench.data.WhitelistEntryEntity
import com.personal.workbench.domain.RingPolicy
import com.personal.workbench.domain.VibrationPatterns
import com.personal.workbench.reminder.VibrationPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReminderUiState(
    val permissionGranted: Boolean = false,
    val reminderEnabled: Boolean = true,
    val patternId: String = VibrationPatterns.default.id,
    val customPattern: String = "",
    val whitelist: List<WhitelistEntryEntity> = emptyList(),
    val hits: List<HitRecordEntity> = emptyList(),
    val addDialogVisible: Boolean = false,
    val newKeyword: String = "",
    val newType: String = "friend",
    val customEditing: Boolean = false,
    val customDraft: String = "",
    val firstRunPromptVisible: Boolean = false,
    val previewing: Boolean = false,
    val ringMode: String = RingPolicy.OFF,
    val ringPreviewing: Boolean = false,
    val snackbar: String? = null
) {
    val status: String
        get() = when {
            !permissionGranted -> "未开启通知使用权"
            !reminderEnabled -> "已暂停"
            else -> "守护中"
        }
}

class ReminderViewModel(
    private val store: ReminderStore,
    private val permissionProvider: () -> Boolean = { true },
    private val onPreview: (LongArray) -> Unit = {},
    private val onStopPreview: () -> Unit = {},
    /** 响铃模式写入、试听播放/停止由装配层注入，避免 ViewModel 依赖 Android 音频组件 */
    private val onSetRingMode: (String) -> Unit = {},
    private val onPreviewRing: (String) -> Unit = {},
    private val onStopRing: () -> Unit = {},
    /** 复用页面已有的 Flow 把偏好 / 白名单同步到后台提醒内存快照，避免新增常驻数据库查询 */
    private val onSettingsChanged: (com.personal.workbench.data.AppSettings) -> Unit = {},
    private val onWhitelistChanged: (List<WhitelistEntryEntity>) -> Unit = {}
) : ViewModel() {

    private val _state = MutableStateFlow(ReminderUiState(permissionGranted = permissionProvider()))
    val state = _state.asStateFlow()

    init {
        if (!_state.value.permissionGranted) {
            _state.update { it.copy(firstRunPromptVisible = true) }
        }
        viewModelScope.launch {
            store.settings.collect { settings ->
                _state.update {
                    it.copy(
                        reminderEnabled = settings.reminderEnabled,
                        patternId = settings.patternId,
                        customPattern = settings.customPattern,
                        ringMode = RingPolicy.normalize(settings.ringMode)
                    )
                }
                onSettingsChanged(settings)
            }
        }
        viewModelScope.launch {
            store.observeWhitelist().collect { list ->
                _state.update { it.copy(whitelist = list) }
                onWhitelistChanged(list)
            }
        }
        viewModelScope.launch {
            store.observeHits().collect { list -> _state.update { it.copy(hits = list) } }
        }
    }

    fun refreshPermission() {
        _state.update { it.copy(permissionGranted = permissionProvider()) }
    }

    fun dismissFirstRunPrompt() {
        _state.update { it.copy(firstRunPromptVisible = false) }
    }

    fun setEnabled(value: Boolean) {
        viewModelScope.launch { store.setReminderEnabled(value) }
    }

    fun choosePattern(id: String) {
        viewModelScope.launch {
            if (id == VibrationPatterns.CUSTOM_ID) {
                _state.update {
                    it.copy(customEditing = true, customDraft = if (it.customPattern.isBlank()) "0,200,100,200" else it.customPattern)
                }
            } else {
                store.setPattern(id, state.value.customPattern)
            }
        }
    }

    /** 自定义节奏：先校验再保存，非法不写入 */
    fun saveCustomPattern() {
        val raw = state.value.customDraft
        val parsed = VibrationPatterns.parse(raw)
        if (parsed == null) {
            _state.update { it.copy(snackbar = "节奏格式不合法：逗号分隔、至少 2 段、首段 0、每段不超过 5000ms") }
            return
        }
        viewModelScope.launch {
            store.setPattern(VibrationPatterns.CUSTOM_ID, VibrationPatterns.serialize(parsed))
            _state.update { it.copy(customEditing = false, customDraft = "") }
        }
    }

    fun cancelCustomEditing() {
        _state.update { it.copy(customEditing = false, customDraft = "") }
    }

    fun setCustomDraft(value: String) {
        _state.update { it.copy(customDraft = value) }
    }

    /** 试听：第一次点击开始持续震动，再点一次（或离开页面）停止 */
    fun preview() {
        if (state.value.previewing) {
            stopPreview()
            return
        }
        onPreview(VibrationPatterns.resolve(state.value.patternId, state.value.customPattern))
        _state.update { it.copy(previewing = true) }
        viewModelScope.launch {
            delay(VibrationPlayer.PREVIEW_MAX_MS)
            if (_state.value.previewing) stopPreview()
        }
    }

    fun stopPreview() {
        onStopPreview()
        onStopRing()
        _state.update { it.copy(previewing = false, ringPreviewing = false) }
    }

    /** 设置响铃模式：关闭 / 普通 / 强制 */
    fun setRingMode(mode: String) {
        onSetRingMode(RingPolicy.normalize(mode))
    }

    /** 试听响铃：按当前模式播放一次，8 秒后自动停止，再点一次也可停止 */
    fun previewRing() {
        if (state.value.ringPreviewing) {
            stopRingPreview()
            return
        }
        if (state.value.ringMode == RingPolicy.OFF) {
            _state.update { it.copy(snackbar = "先选择普通响铃或强制响铃") }
            return
        }
        onPreviewRing(state.value.ringMode)
        _state.update { it.copy(ringPreviewing = true) }
        viewModelScope.launch {
            delay(VibrationPlayer.PREVIEW_MAX_MS)
            if (_state.value.ringPreviewing) stopRingPreview()
        }
    }

    fun stopRingPreview() {
        onStopRing()
        _state.update { it.copy(ringPreviewing = false) }
    }

    fun showAddDialog() {
        _state.update { it.copy(addDialogVisible = true, newKeyword = "", newType = "friend") }
    }

    fun hideAddDialog() {
        _state.update { it.copy(addDialogVisible = false) }
    }

    fun setNewKeyword(value: String) {
        _state.update { it.copy(newKeyword = value) }
    }

    fun setNewType(value: String) {
        _state.update { it.copy(newType = value) }
    }

    fun addEntry() {
        val keyword = state.value.newKeyword.trim()
        when {
            keyword.isEmpty() -> {
                _state.update { it.copy(snackbar = "名称或群名不能为空") }
                return
            }
            state.value.whitelist.any { it.keyword.equals(keyword, ignoreCase = true) } -> {
                _state.update { it.copy(snackbar = "名单里已经有这个名称") }
                return
            }
        }
        viewModelScope.launch {
            store.addWhitelist(keyword, state.value.newType)
            _state.update { it.copy(addDialogVisible = false, newKeyword = "", snackbar = "已加入白名单") }
        }
    }

    fun deleteEntry(entry: WhitelistEntryEntity) {
        viewModelScope.launch { store.deleteEntry(entry) }
    }

    fun setEntryEnabled(entry: WhitelistEntryEntity, enabled: Boolean) {
        viewModelScope.launch { store.setEntryEnabled(entry, enabled) }
    }

    fun clearHits() {
        viewModelScope.launch { store.clearHits() }
    }

    fun consumeSnackbar() {
        _state.update { it.copy(snackbar = null) }
    }
}
