package com.personal.workbench.feature.memo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.workbench.data.MemoEntity
import com.personal.workbench.data.MemoStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MemoEditorState(val visible: Boolean = false, val id: Long = 0L, val text: String = "", val error: String? = null)

data class MemoUiState(
    val memos: List<MemoEntity> = emptyList(),
    val query: String = "",
    val draft: String = "",
    val editor: MemoEditorState = MemoEditorState(),
    val snackbar: String? = null,
    val undoAvailable: Boolean = false
)

class MemoViewModel(private val store: MemoStore) : ViewModel() {

    private val _state = MutableStateFlow(MemoUiState())
    val state = _state.asStateFlow()

    private var all: List<MemoEntity> = emptyList()
    private var editingOriginal: MemoEntity? = null
    private var lastDeleted: MemoEntity? = null

    init {
        viewModelScope.launch {
            store.observeAll().collect { list ->
                all = list
                refreshVisible()
            }
        }
    }

    private fun refreshVisible() {
        val query = state.value.query.trim()
        val visible = if (query.isEmpty()) all else all.filter { it.text.contains(query, ignoreCase = true) }
        _state.update { it.copy(memos = visible) }
    }

    fun setDraft(value: String) {
        _state.update { it.copy(draft = value) }
    }

    fun setQuery(value: String) {
        _state.update { it.copy(query = value) }
        refreshVisible()
    }

    /** 首页与备忘页共用的即输即存入口 */
    fun addFromDraft() = addText(state.value.draft)

    fun addText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            store.add(text)
            _state.update { it.copy(draft = "") }
        }
    }

    fun openEditor(memo: MemoEntity) {
        editingOriginal = memo
        _state.update { it.copy(editor = MemoEditorState(visible = true, id = memo.id, text = memo.text)) }
    }

    fun closeEditor() {
        editingOriginal = null
        _state.update { it.copy(editor = MemoEditorState()) }
    }

    fun updateEditor(transform: (MemoEditorState) -> MemoEditorState) {
        _state.update { it.copy(editor = transform(it.editor)) }
    }

    fun saveEditor() {
        val editor = state.value.editor
        if (editor.text.isBlank()) {
            updateEditor { it.copy(error = "内容不能为空") }
            return
        }
        val original = editingOriginal ?: return
        closeEditor()
        viewModelScope.launch {
            runCatching { store.save(original.copy(text = editor.text.trim())) }.onFailure {
                _state.update { s -> s.copy(snackbar = "保存失败，请重试", undoAvailable = false) }
            }
        }
    }

    fun setPinned(memo: MemoEntity, pinned: Boolean) {
        viewModelScope.launch { store.setPinned(memo, pinned) }
    }

    fun delete(memo: MemoEntity) {
        viewModelScope.launch {
            store.delete(memo)
            lastDeleted = memo
            _state.update { it.copy(snackbar = "已删除一条备忘", undoAvailable = true) }
        }
    }

    fun undoDelete() {
        val memo = lastDeleted ?: return
        viewModelScope.launch {
            store.reinsert(memo)
            lastDeleted = null
            _state.update { it.copy(snackbar = null, undoAvailable = false) }
        }
    }

    fun consumeSnackbar() {
        lastDeleted = null
        _state.update { it.copy(snackbar = null, undoAvailable = false) }
    }
}
