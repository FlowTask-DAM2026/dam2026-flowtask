package pt.uptomar.dam2026.flowtask.ui.boards

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.format.DateTimeFormatter
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.EmptyTaskGateway
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway
import pt.uptomar.dam2026.flowtask.di.appViewModelFactory
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskEmptyState
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskErrorState
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskLoadingState
import pt.uptomar.dam2026.flowtask.ui.components.OfflineCacheBanner

/** Tags usadas pelos testes de UI do ecrã do board Kanban (issue #27). */
object KanbanBoardTags {
    const val NEW_TASK_FAB = "kanban_new_task_fab"
    fun columnTab(column: KanbanColumn) = "kanban_tab_${column.name.lowercase()}"
    fun taskCard(taskId: Long) = "kanban_task_$taskId"
    fun moveButton(taskId: Long) = "kanban_move_$taskId"
    fun moveTarget(taskId: Long, column: KanbanColumn) = "kanban_move_${taskId}_${column.name.lowercase()}"
}

/**
 * Ecrã do board Kanban com as 3 colunas fixas (`A fazer`, `Em curso`, `Concluído`), cartões com
 * título, prioridade e data limite, menu para mover de coluna e criação de tarefa (issue #27).
 */
@Composable
fun KanbanBoardScreen(
    boardId: Long,
    onBack: () -> Unit,
    boardGateway: BoardGateway = SampleBoardGateway,
    taskGateway: TaskGateway = EmptyTaskGateway,
    onBoardVisited: suspend (Long) -> Unit = {},
    onTaskClick: (TaskEntity) -> Unit = {},
    viewModel: BoardDetailViewModel = viewModel(
        key = "board_detail_$boardId",
        factory = appViewModelFactory {
            BoardDetailViewModel(
                boardId = boardId,
                boardGateway = boardGateway,
                taskGateway = taskGateway,
                onBoardVisited = onBoardVisited,
            )
        },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    KanbanBoardScreenContent(
        uiState = uiState,
        onBack = onBack,
        onSelectColumn = viewModel::selectColumn,
        onRefresh = viewModel::refresh,
        onMoveTask = viewModel::moveTask,
        onTaskClick = onTaskClick,
        onOpenCreateTask = viewModel::openCreateTask,
        onDismissCreateTask = viewModel::dismissCreateTask,
        onCreateTask = viewModel::createTask,
        onSnackbarDismissed = viewModel::onSnackbarDismissed,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KanbanBoardScreenContent(
    uiState: BoardDetailUiState,
    onBack: () -> Unit,
    onSelectColumn: (KanbanColumn) -> Unit,
    onRefresh: () -> Unit,
    onMoveTask: (Long, KanbanColumn) -> Unit,
    onTaskClick: (TaskEntity) -> Unit,
    onOpenCreateTask: () -> Unit,
    onDismissCreateTask: () -> Unit,
    onCreateTask: (TaskFormValues) -> Unit,
    onSnackbarDismissed: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onSnackbarDismissed()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(uiState.boardName ?: stringResource(R.string.board_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenCreateTask,
                modifier = Modifier.testTag(KanbanBoardTags.NEW_TASK_FAB),
            ) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val columns = KanbanColumn.entries
            val selectedIndex = columns.indexOf(uiState.selectedColumn).coerceAtLeast(0)

            PrimaryTabRow(selectedTabIndex = selectedIndex) {
                columns.forEach { column ->
                    val count = uiState.tasksIn(column).size
                    Tab(
                        selected = column == uiState.selectedColumn,
                        onClick = { onSelectColumn(column) },
                        modifier = Modifier.testTag(KanbanBoardTags.columnTab(column)),
                        text = {
                            Text(
                                text = stringResource(
                                    R.string.kanban_column_tab_label,
                                    stringResource(column.labelRes()),
                                    count,
                                ),
                                maxLines = 1,
                            )
                        },
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                val visibleTasks = uiState.tasksIn(uiState.selectedColumn)
                when {
                    uiState.isInitialLoading && uiState.tasks.isEmpty() -> {
                        FlowTaskLoadingState(isServerWaking = true)
                    }

                    uiState.fullScreenError != null && uiState.tasks.isEmpty() -> {
                        FlowTaskErrorState(
                            message = uiState.fullScreenError,
                            onRetry = onRefresh,
                        )
                    }

                    visibleTasks.isEmpty() -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (uiState.isOffline) {
                                Box(modifier = Modifier.padding(16.dp)) {
                                    OfflineCacheBanner(onRetry = onRefresh)
                                }
                            }
                            FlowTaskEmptyState(
                                title = stringResource(
                                    R.string.kanban_empty_column_title,
                                    stringResource(uiState.selectedColumn.labelRes()),
                                ),
                                description = stringResource(R.string.kanban_empty_column_description),
                                actionLabel = stringResource(R.string.kanban_new_task),
                                onAction = onOpenCreateTask,
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (uiState.isOffline) {
                                item(key = "offline_banner") {
                                    OfflineCacheBanner(onRetry = onRefresh)
                                }
                            }

                            items(
                                items = visibleTasks,
                                key = { it.id },
                            ) { task ->
                                KanbanTaskCard(
                                    task = task,
                                    dateFormatter = dateFormatter,
                                    isMoving = uiState.movingTaskId == task.id,
                                    onClick = { onTaskClick(task) },
                                    onMoveTo = { target -> onMoveTask(task.id, target) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.isCreateSheetOpen) {
        val boardOptions = uiState.availableBoards.ifEmpty {
            listOf(BoardOption(id = uiState.boardId, name = uiState.boardName ?: stringResource(R.string.board_title)))
        }
        ModalBottomSheet(
            onDismissRequest = onDismissCreateTask,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.kanban_create_task_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                TaskForm(
                    boards = boardOptions,
                    initialValues = TaskFormValues(
                        boardId = uiState.boardId,
                        column = uiState.selectedColumn.toFormColumn(),
                    ),
                    isEditing = false,
                    isSaving = uiState.isSavingTask,
                    onSubmit = onCreateTask,
                )
            }
        }
    }
}

@Composable
private fun KanbanTaskCard(
    task: TaskEntity,
    dateFormatter: DateTimeFormatter,
    isMoving: Boolean,
    onClick: () -> Unit,
    onMoveTo: (KanbanColumn) -> Unit,
) {
    var moveMenuExpanded by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(KanbanBoardTags.taskCard(task.id)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    TextButton(
                        onClick = { moveMenuExpanded = true },
                        enabled = !isMoving,
                        modifier = Modifier.testTag(KanbanBoardTags.moveButton(task.id)),
                    ) {
                        Text(stringResource(R.string.kanban_move_action))
                    }
                    DropdownMenu(
                        expanded = moveMenuExpanded,
                        onDismissRequest = { moveMenuExpanded = false },
                    ) {
                        KanbanColumn.entries
                            .filter { it != task.kanbanColumn }
                            .forEach { target ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                R.string.kanban_move_to,
                                                stringResource(target.labelRes()),
                                            ),
                                        )
                                    },
                                    modifier = Modifier.testTag(KanbanBoardTags.moveTarget(task.id, target)),
                                    onClick = {
                                        moveMenuExpanded = false
                                        onMoveTo(target)
                                    },
                                )
                            }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AssistChip(
                    onClick = onClick,
                    label = { Text(stringResource(task.priority.labelRes())) },
                )
                task.dueDate?.let { due ->
                    Text(
                        text = stringResource(R.string.kanban_due_date, due.format(dateFormatter)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@StringRes
internal fun KanbanColumn.labelRes(): Int = when (this) {
    KanbanColumn.A_FAZER -> R.string.kanban_column_todo
    KanbanColumn.EM_CURSO -> R.string.kanban_column_in_progress
    KanbanColumn.CONCLUIDO -> R.string.kanban_column_done
}

@StringRes
internal fun Priority.labelRes(): Int = when (this) {
    Priority.BAIXA -> R.string.kanban_priority_low
    Priority.MEDIA -> R.string.kanban_priority_medium
    Priority.ALTA -> R.string.kanban_priority_high
}
