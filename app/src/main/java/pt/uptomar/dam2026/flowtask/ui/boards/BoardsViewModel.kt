package pt.uptomar.dam2026.flowtask.ui.boards

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.local.BoardWithTaskCount
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult

/** Erros locais de validação do nome de um board (ADR-0010, issue #26). */
enum class BoardNameError(@StringRes val messageRes: Int) {
    REQUIRED(R.string.boards_error_name_required),
    TOO_LONG(R.string.boards_error_name_too_long),
    DUPLICATE(R.string.boards_error_name_duplicate),
}

/** Estado do diálogo de criação ou renomeação de um board (issue #26). */
data class BoardEditorDialogState(
    val boardId: Long? = null,
    val originalName: String? = null,
    val name: String = "",
    val touched: Boolean = false,
    val localError: BoardNameError? = null,
    val serverError: String? = null,
    val isSubmitting: Boolean = false,
) {
    val isRename: Boolean get() = boardId != null
    val canConfirm: Boolean get() = !isSubmitting && localError == null && name.trim().isNotEmpty()
}

/** Estado do diálogo de confirmação de remoção de um board (issue #26). */
data class BoardDeleteDialogState(
    val boardId: Long,
    val boardName: String,
    val taskCount: Int,
    val isDeleting: Boolean = false,
)

/** Estado do ecrã de lista de boards (ADR-0010, ADR-0013, issue #26). */
data class BoardsUiState(
    val boards: List<BoardWithTaskCount> = emptyList(),
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val fullScreenError: String? = null,
    val snackbarMessage: String? = null,
    val editorDialog: BoardEditorDialogState? = null,
    val deleteDialog: BoardDeleteDialogState? = null,
)

/**
 * ViewModel do ecrã de lista de boards: observa a cache Room, atualiza com puxar-para-atualizar,
 * valida nomes duplicados (sem diferenciar maiúsculas) e exige confirmação antes de apagar
 * (issue #26).
 */
class BoardsViewModel(
    private val gateway: BoardGateway,
    private val externalScope: CoroutineScope? = null,
    refreshOnInit: Boolean = true,
) : ViewModel() {

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _uiState = MutableStateFlow(BoardsUiState())
    val uiState: StateFlow<BoardsUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            gateway.observeBoardsWithTaskCounts().collect { items ->
                _uiState.update { state ->
                    state.copy(
                        boards = items,
                        isInitialLoading = if (items.isNotEmpty()) false else state.isInitialLoading,
                        fullScreenError = if (items.isNotEmpty()) null else state.fullScreenError,
                    )
                }
            }
        }
        if (refreshOnInit) {
            refresh()
        } else {
            _uiState.update { it.copy(isInitialLoading = false) }
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        _uiState.update {
            it.copy(
                isRefreshing = true,
                fullScreenError = null,
            )
        }
        scope.launch {
            when (val result = gateway.refreshBoards()) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        isOffline = false,
                        fullScreenError = null,
                    )
                }

                is RepositoryResult.Error -> _uiState.update { state ->
                    val hasCached = state.boards.isNotEmpty()
                    state.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        isOffline = result.isOffline,
                        fullScreenError = if (hasCached) null else result.message,
                        snackbarMessage = if (hasCached && !result.isOffline) result.message else state.snackbarMessage,
                    )
                }
            }
        }
    }

    fun openCreateDialog() {
        _uiState.update {
            it.copy(
                editorDialog = BoardEditorDialogState(
                    localError = BoardNameError.REQUIRED,
                ),
            )
        }
    }

    fun openRenameDialog(item: BoardWithTaskCount) {
        val currentName = item.board.name
        _uiState.update {
            it.copy(
                editorDialog = BoardEditorDialogState(
                    boardId = item.board.id,
                    originalName = currentName,
                    name = currentName,
                    localError = validateBoardName(currentName, existingNames(), ignoreName = currentName),
                ),
            )
        }
    }

    fun onEditorNameChanged(value: String) {
        _uiState.update { state ->
            val dialog = state.editorDialog ?: return@update state
            state.copy(
                editorDialog = dialog.copy(
                    name = value,
                    touched = true,
                    localError = validateBoardName(value, existingNames(), ignoreName = dialog.originalName),
                    serverError = null,
                ),
            )
        }
    }

    fun dismissEditorDialog() {
        _uiState.update { it.copy(editorDialog = null) }
    }

    fun confirmEditorDialog() {
        val dialog = _uiState.value.editorDialog ?: return
        if (dialog.isSubmitting) return

        val validationError = validateBoardName(dialog.name, existingNames(), ignoreName = dialog.originalName)
        if (validationError != null) {
            _uiState.update {
                it.copy(editorDialog = dialog.copy(touched = true, localError = validationError))
            }
            return
        }

        val trimmed = dialog.name.trim()
        _uiState.update {
            it.copy(editorDialog = dialog.copy(isSubmitting = true, serverError = null))
        }

        scope.launch {
            val result = if (dialog.boardId == null) {
                gateway.createBoard(trimmed)
            } else {
                gateway.renameBoard(dialog.boardId, trimmed)
            }
            when (result) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(editorDialog = null, isOffline = false)
                }

                is RepositoryResult.Error -> _uiState.update { state ->
                    val currentDialog = state.editorDialog
                    val fieldError = result.fieldErrors["nome"]
                    state.copy(
                        isOffline = result.isOffline || state.isOffline,
                        editorDialog = currentDialog?.copy(
                            isSubmitting = false,
                            serverError = fieldError ?: result.message,
                        ),
                    )
                }
            }
        }
    }

    fun requestDelete(item: BoardWithTaskCount) {
        _uiState.update {
            it.copy(
                deleteDialog = BoardDeleteDialogState(
                    boardId = item.board.id,
                    boardName = item.board.name,
                    taskCount = item.taskCount,
                ),
            )
        }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(deleteDialog = null) }
    }

    fun confirmDelete() {
        val dialog = _uiState.value.deleteDialog ?: return
        if (dialog.isDeleting) return

        _uiState.update { it.copy(deleteDialog = dialog.copy(isDeleting = true)) }
        scope.launch {
            when (val result = gateway.deleteBoard(dialog.boardId)) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(deleteDialog = null, isOffline = false)
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(
                        deleteDialog = null,
                        isOffline = result.isOffline || it.isOffline,
                        snackbarMessage = result.message,
                    )
                }
            }
        }
    }

    fun onSnackbarDismissed() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun existingNames(): List<String> = _uiState.value.boards.map { it.board.name }

    companion object {
        const val MAX_BOARD_NAME_LENGTH = 60

        fun validateBoardName(
            value: String,
            existingNames: List<String>,
            ignoreName: String? = null,
        ): BoardNameError? {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) return BoardNameError.REQUIRED
            if (trimmed.length > MAX_BOARD_NAME_LENGTH) return BoardNameError.TOO_LONG
            val isDuplicate = existingNames.any { existing ->
                val sameAsIgnored = ignoreName != null && existing.equals(ignoreName.trim(), ignoreCase = true)
                !sameAsIgnored && existing.equals(trimmed, ignoreCase = true)
            }
            if (isDuplicate) return BoardNameError.DUPLICATE
            return null
        }
    }
}
