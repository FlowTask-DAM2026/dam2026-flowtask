package pt.uptomar.dam2026.flowtask.ui.boards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.flowtask.data.local.BoardEntity
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway

/** Estado do ecrã do board Kanban (ADR-0010, ADR-0013, issue #27). */
data class BoardDetailUiState(
    val boardId: Long,
    val boardName: String? = null,
    val availableBoards: List<BoardOption> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val selectedColumn: KanbanColumn = KanbanColumn.A_FAZER,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val fullScreenError: String? = null,
    val snackbarMessage: String? = null,
    val movingTaskId: Long? = null,
    val isCreateSheetOpen: Boolean = false,
    val isSavingTask: Boolean = false,
    val selectedTask: TaskEntity? = null,
    val editingTask: TaskEntity? = null,
    val deleteTaskDialog: TaskEntity? = null,
    val isDeletingTask: Boolean = false,
) {
    fun tasksIn(column: KanbanColumn): List<TaskEntity> =
        tasks.filter { it.kanbanColumn == column }
}

/**
 * ViewModel do ecrã Kanban de um board: agrupa tarefas pelas 3 colunas fixas (`A fazer`,
 * `Em curso`, `Concluído`), move tarefas online-primeiro, cria novas tarefas com [TaskForm] e
 * regista o último board usado (issues #27 e #28).
 */
class BoardDetailViewModel(
    private val boardId: Long,
    private val boardGateway: BoardGateway,
    private val taskGateway: TaskGateway,
    private val onBoardVisited: suspend (Long) -> Unit = {},
    private val externalScope: CoroutineScope? = null,
    refreshOnInit: Boolean = true,
) : ViewModel() {

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _uiState = MutableStateFlow(BoardDetailUiState(boardId = boardId))
    val uiState: StateFlow<BoardDetailUiState> = _uiState.asStateFlow()

    init {
        scope.launch { onBoardVisited(boardId) }
        scope.launch {
            boardGateway.observeBoard(boardId).collect { board ->
                _uiState.update { it.copy(boardName = board?.name ?: it.boardName) }
            }
        }
        scope.launch {
            boardGateway.observeBoards().collect { boards ->
                _uiState.update { state ->
                    val options = boards.map { it.toOption() }
                    val resolvedName = boards.find { it.id == boardId }?.name ?: state.boardName
                    state.copy(availableBoards = options, boardName = resolvedName)
                }
            }
        }
        scope.launch {
            taskGateway.observeTasks(boardId).collect { items ->
                _uiState.update { state ->
                    val refreshedSelected = state.selectedTask?.let { sel -> items.find { it.id == sel.id } }
                    state.copy(
                        tasks = items,
                        selectedTask = refreshedSelected,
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

    fun selectColumn(column: KanbanColumn) {
        _uiState.update { it.copy(selectedColumn = column) }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        _uiState.update { it.copy(isRefreshing = true, fullScreenError = null) }
        scope.launch {
            when (val result = taskGateway.refreshTasks(boardId)) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        isOffline = false,
                        fullScreenError = null,
                    )
                }

                is RepositoryResult.Error -> _uiState.update { state ->
                    val hasCached = state.tasks.isNotEmpty()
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

    fun moveTask(taskId: Long, targetColumn: KanbanColumn) {
        if (_uiState.value.movingTaskId != null) return
        _uiState.update { it.copy(movingTaskId = taskId) }
        scope.launch {
            when (val result = taskGateway.moveTask(taskId, targetColumn)) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(movingTaskId = null, isOffline = false)
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(
                        movingTaskId = null,
                        isOffline = result.isOffline || it.isOffline,
                        snackbarMessage = result.message,
                    )
                }
            }
        }
    }

    fun openCreateTask() {
        _uiState.update { it.copy(isCreateSheetOpen = true) }
    }

    fun dismissCreateTask() {
        if (_uiState.value.isSavingTask) return
        _uiState.update { it.copy(isCreateSheetOpen = false) }
    }

    fun createTask(values: TaskFormValues) {
        if (_uiState.value.isSavingTask) return
        val targetBoardId = values.boardId ?: boardId
        _uiState.update { it.copy(isSavingTask = true) }
        scope.launch {
            val result = taskGateway.createTask(
                boardId = targetBoardId,
                title = values.title,
                description = values.description.takeIf { it.isNotBlank() },
                priority = values.priority.toDomainPriority(),
                column = values.column.toDomainColumn(),
                dueDate = values.dueDate,
            )
            when (result) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(
                        isSavingTask = false,
                        isCreateSheetOpen = false,
                        selectedColumn = result.data.kanbanColumn,
                        isOffline = false,
                    )
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(
                        isSavingTask = false,
                        isOffline = result.isOffline || it.isOffline,
                        snackbarMessage = result.message,
                    )
                }
            }
        }
    }

    fun openTaskDetail(task: TaskEntity) {
        _uiState.update { it.copy(selectedTask = task) }
    }

    fun dismissTaskDetail() {
        _uiState.update { it.copy(selectedTask = null) }
    }

    fun startEditingSelectedTask() {
        val task = _uiState.value.selectedTask ?: return
        _uiState.update { it.copy(selectedTask = null, editingTask = task) }
    }

    fun dismissEditTask() {
        if (_uiState.value.isSavingTask) return
        _uiState.update { it.copy(editingTask = null) }
    }

    fun updateTask(values: TaskFormValues) {
        val task = _uiState.value.editingTask ?: return
        if (_uiState.value.isSavingTask) return
        _uiState.update { it.copy(isSavingTask = true) }
        scope.launch {
            val result = taskGateway.updateTask(
                taskId = task.id,
                title = values.title,
                description = values.description.takeIf { it.isNotBlank() },
                priority = values.priority.toDomainPriority(),
                column = values.column.toDomainColumn(),
                dueDate = values.dueDate,
            )
            when (result) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(
                        isSavingTask = false,
                        editingTask = null,
                        selectedColumn = result.data.kanbanColumn,
                        isOffline = false,
                    )
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(
                        isSavingTask = false,
                        isOffline = result.isOffline || it.isOffline,
                        snackbarMessage = result.message,
                    )
                }
            }
        }
    }

    fun requestDeleteSelectedTask() {
        val task = _uiState.value.selectedTask ?: return
        _uiState.update { it.copy(deleteTaskDialog = task) }
    }

    fun dismissDeleteTask() {
        if (_uiState.value.isDeletingTask) return
        _uiState.update { it.copy(deleteTaskDialog = null) }
    }

    fun confirmDeleteTask() {
        val task = _uiState.value.deleteTaskDialog ?: return
        if (_uiState.value.isDeletingTask) return
        _uiState.update { it.copy(isDeletingTask = true) }
        scope.launch {
            when (val result = taskGateway.deleteTask(task.id)) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(
                        isDeletingTask = false,
                        deleteTaskDialog = null,
                        selectedTask = null,
                        isOffline = false,
                    )
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(
                        isDeletingTask = false,
                        deleteTaskDialog = null,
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
}

internal fun BoardEntity.toOption(): BoardOption = BoardOption(id = id, name = name)

internal fun TaskFormPriority.toDomainPriority(): Priority = when (this) {
    TaskFormPriority.BAIXA -> Priority.BAIXA
    TaskFormPriority.MEDIA -> Priority.MEDIA
    TaskFormPriority.ALTA -> Priority.ALTA
}

internal fun Priority.toFormPriority(): TaskFormPriority = when (this) {
    Priority.BAIXA -> TaskFormPriority.BAIXA
    Priority.MEDIA -> TaskFormPriority.MEDIA
    Priority.ALTA -> TaskFormPriority.ALTA
}

internal fun TaskFormColumn.toDomainColumn(): KanbanColumn = when (this) {
    TaskFormColumn.A_FAZER -> KanbanColumn.A_FAZER
    TaskFormColumn.EM_CURSO -> KanbanColumn.EM_CURSO
    TaskFormColumn.CONCLUIDO -> KanbanColumn.CONCLUIDO
}

internal fun KanbanColumn.toFormColumn(): TaskFormColumn = when (this) {
    KanbanColumn.A_FAZER -> TaskFormColumn.A_FAZER
    KanbanColumn.EM_CURSO -> TaskFormColumn.EM_CURSO
    KanbanColumn.CONCLUIDO -> TaskFormColumn.CONCLUIDO
}
