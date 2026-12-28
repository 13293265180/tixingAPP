package com.personal.workbench.feature.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.workbench.data.PlanEntity
import com.personal.workbench.data.PlanStore
import com.personal.workbench.domain.PlanLogic
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlanEditorState(
    val visible: Boolean = false,
    val title: String = "",
    val start: Int? = null,
    val end: Int? = null,
    val priority: Int = 0,
    val note: String = "",
    val error: String? = null
)

data class PlanUiState(
    val date: String,
    val today: String,
    val undone: List<PlanEntity> = emptyList(),
    val done: List<PlanEntity> = emptyList(),
    val doneCollapsed: Boolean = true,
    val editor: PlanEditorState = PlanEditorState(),
    val snackbar: String? = null,
    val undoAvailable: Boolean = false
)

class PlanViewModel(
    private val store: PlanStore,
    private val todayProvider: () -> String = { PlanLogic.today() },
    private val onCompleted: () -> Unit = {}
) : ViewModel() {

    private val _state = MutableStateFlow(PlanUiState(date = todayProvider(), today = todayProvider()))
    val state = _state.asStateFlow()

    private var observeJob: Job? = null
    private var editingOriginal: PlanEntity? = null
    private var lastDeleted: PlanEntity? = null

    init {
        observeDate(_state.value.date)
    }

    private fun observeDate(date: String) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            store.observe(date).collect { plans ->
                val (undone, done) = PlanLogic.splitDone(PlanLogic.sort(plans))
                _state.update { it.copy(undone = undone, done = done) }
            }
        }
    }

    fun selectDate(date: String) {
        if (date == state.value.date) return
        _state.update { it.copy(date = date) }
        observeDate(date)
    }

    fun openEditor(plan: PlanEntity?) {
        editingOriginal = plan
        _state.update {
            it.copy(
                editor = PlanEditorState(
                    visible = true,
                    title = plan?.title.orEmpty(),
                    start = plan?.startMinutes,
                    end = plan?.endMinutes,
                    priority = plan?.priority ?: 0,
                    note = plan?.note.orEmpty()
                )
            )
        }
    }

    fun closeEditor() {
        editingOriginal = null
        _state.update { it.copy(editor = PlanEditorState()) }
    }

    fun updateEditor(transform: (PlanEditorState) -> PlanEditorState) {
        _state.update { it.copy(editor = transform(it.editor)) }
    }

    /** 保存：标题必填；时间段必须成对且结束晚于开始 */
    fun saveEditor() {
        val editor = state.value.editor
        when {
            editor.title.isBlank() -> {
                updateEditor { it.copy(error = "标题不能为空") }
                return
            }
            !PlanLogic.validTimeRange(editor.start, editor.end) -> {
                updateEditor { it.copy(error = "时间段需成对填写，且结束晚于开始") }
                return
            }
        }
        val base = editingOriginal
        val plan = (base ?: PlanEntity(title = "", date = state.value.date)).copy(
            title = editor.title.trim(),
            date = state.value.date,
            startMinutes = editor.start,
            endMinutes = editor.end,
            priority = editor.priority,
            note = editor.note.trim()
        )
        // 校验通过即关闭弹层，写库放到后台，避免 IO 卡住界面
        closeEditor()
        viewModelScope.launch {
            runCatching { store.save(plan) }.onFailure {
                _state.update { s -> s.copy(snackbar = "保存失败，请重试", undoAvailable = false) }
            }
        }
    }

    fun setDone(plan: PlanEntity, done: Boolean) {
        viewModelScope.launch {
            store.setDone(plan, done)
            if (done) onCompleted()
        }
    }

    fun delete(plan: PlanEntity) {
        viewModelScope.launch {
            store.delete(plan)
            lastDeleted = plan
            _state.update { it.copy(snackbar = "已删除「${plan.title}」", undoAvailable = true) }
        }
    }

    fun undoDelete() {
        val plan = lastDeleted ?: return
        viewModelScope.launch {
            store.reinsert(plan)
            lastDeleted = null
            _state.update { it.copy(snackbar = null, undoAvailable = false) }
        }
    }

    /** Snackbar 消失后撤销窗口结束 */
    fun consumeSnackbar() {
        lastDeleted = null
        _state.update { it.copy(snackbar = null, undoAvailable = false) }
    }

    fun postponeUnfinished() {
        val from = state.value.date
        val to = PlanLogic.plusDays(from, 1)
        viewModelScope.launch {
            val moved = store.postponeUnfinished(from, to)
            _state.update {
                it.copy(
                    snackbar = if (moved > 0) "已顺延 $moved 条到明天" else "没有需要顺延的事项",
                    undoAvailable = false
                )
            }
        }
    }

    fun toggleDoneCollapsed() {
        _state.update { it.copy(doneCollapsed = !it.doneCollapsed) }
    }
}
