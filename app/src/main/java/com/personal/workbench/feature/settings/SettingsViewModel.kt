package com.personal.workbench.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.workbench.backup.BackupException
import com.personal.workbench.backup.BackupFile
import com.personal.workbench.backup.BackupManager
import com.personal.workbench.data.AppSettings
import com.personal.workbench.data.SettingsStore
import com.personal.workbench.domain.TimeText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val lastBackupText: String = "从未备份",
    val clearDialogVisible: Boolean = false,
    val pendingRestore: BackupFile? = null,
    val snackbar: String? = null
)

class SettingsViewModel(
    private val backupManager: BackupManager,
    private val settingsStore: SettingsStore,
    private val autoBackupDir: File? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
    /** 复用页面已有的偏好 Flow 同步后台提醒内存快照 */
    private val onSettingsChanged: (com.personal.workbench.data.AppSettings) -> Unit = {},
    /** 备份恢复会整体替换偏好与白名单，恢复成功后刷新一次快照 */
    private val onConfigChanged: () -> Unit = {}
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { settings ->
                _state.update { it.copy(settings = settings, lastBackupText = formatLastBackup(settings.lastBackupAt)) }
            }
        }
    }

    private fun formatLastBackup(timestamp: Long): String =
        if (timestamp <= 0L) "从未备份" else "最近备份：${TimeText.relative(timestamp, clock())}"

    /** 导出：返回备份 JSON 文本，由调用方写进用户选择的文件 */
    suspend fun exportJson(): String = backupManager.exportAndMark()

    fun onExportWritten() {
        _state.update { it.copy(snackbar = "已导出备份") }
    }

    fun reportError(message: String) {
        _state.update { it.copy(snackbar = message) }
    }

    /** 解析外部备份文件；合法则弹覆盖确认，非法给出明确提示且不写入任何数据 */
    fun parseBackup(json: String) {
        val backup = try {
            backupManager.parse(json)
        } catch (e: BackupException) {
            _state.update { it.copy(snackbar = e.message ?: "备份文件无效") }
            return
        }
        _state.update { it.copy(pendingRestore = backup) }
    }

    fun cancelRestore() {
        _state.update { it.copy(pendingRestore = null) }
    }

    /** 覆盖前自动备份当前数据；自动备份落盘失败则中止恢复 */
    fun confirmRestore() {
        val backup = state.value.pendingRestore ?: return
        viewModelScope.launch {
            val dir = autoBackupDir
            val result = runCatching {
                backupManager.restore(backup) { safetyJson ->
                    if (dir == null) throw BackupException("自动备份目录不可用")
                    if (!dir.exists() && !dir.mkdirs()) throw BackupException("自动备份目录创建失败")
                    val file = File(dir, "auto-backup-${clock()}.json")
                    file.writeText(safetyJson)
                }
            }
            result.onSuccess {
                _state.update {
                    it.copy(pendingRestore = null, snackbar = "已恢复，恢复前的数据已自动备份")
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(snackbar = error.message ?: "恢复失败，数据未被改动")
                }
            }
        }
    }

    fun showClearDialog() {
        _state.update { it.copy(clearDialogVisible = true) }
    }

    fun hideClearDialog() {
        _state.update { it.copy(clearDialogVisible = false) }
    }

    fun confirmClear() {
        viewModelScope.launch {
            backupManager.clearAll()
            _state.update { it.copy(clearDialogVisible = false, snackbar = "已清空全部业务数据") }
        }
    }

    fun setShowBackupReminder(value: Boolean) {
        viewModelScope.launch { settingsStore.setShowBackupReminder(value) }
    }

    fun setCompletionHaptic(value: Boolean) {
        viewModelScope.launch { settingsStore.setCompletionHaptic(value) }
    }

    fun setReminderEnabled(value: Boolean) {
        viewModelScope.launch { settingsStore.setReminderEnabled(value) }
    }

    fun consumeSnackbar() {
        _state.update { it.copy(snackbar = null) }
    }
}
