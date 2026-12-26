package pt.uptomar.dam2026.flowtask.ui.boards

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.local.BoardEntity
import pt.uptomar.dam2026.flowtask.data.local.BoardWithTaskCount
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.di.appViewModelFactory
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskEmptyState
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskErrorState
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskLoadingState
import pt.uptomar.dam2026.flowtask.ui.components.OfflineCacheBanner
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Tags usadas pelos testes de UI do ecrã de lista de boards (issue #26). */
object BoardsScreenTags {
    const val NEW_BOARD_BUTTON = "boards_new_button"
    const val DIALOG_NAME_FIELD = "boards_dialog_name_field"
    const val DIALOG_CONFIRM_BUTTON = "boards_dialog_confirm_button"
    const val DELETE_CONFIRM_BUTTON = "boards_delete_confirm_button"
    fun boardCard(boardId: Long) = "board_card_$boardId"
    fun boardOptions(boardId: Long) = "board_options_$boardId"
}

/** Gateway de amostra usado apenas em pré-visualizações e testes de navegação sem backend. */
object SampleBoardGateway : BoardGateway {
    private val sampleBoard = BoardEntity(
        id = 1L,
        name = "Pessoal",
        createdAt = Instant.parse("2026-12-01T10:00:00Z"),
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )
    private val sampleList = listOf(BoardWithTaskCount(board = sampleBoard, taskCount = 0))

    override fun observeBoards(): Flow<List<BoardEntity>> = flowOf(listOf(sampleBoard))
    override fun observeBoardsWithTaskCounts(): Flow<List<BoardWithTaskCount>> = flowOf(sampleList)
    override fun observeBoard(id: Long): Flow<BoardEntity?> = flowOf(sampleBoard.takeIf { it.id == id })
    override suspend fun refreshBoards(): RepositoryResult<List<BoardEntity>> =
        RepositoryResult.Success(listOf(sampleBoard))
    override suspend fun createBoard(name: String): RepositoryResult<BoardEntity> =
        RepositoryResult.Success(sampleBoard.copy(id = 2L, name = name))
    override suspend fun renameBoard(id: Long, name: String): RepositoryResult<BoardEntity> =
        RepositoryResult.Success(sampleBoard.copy(id = id, name = name))
    override suspend fun deleteBoard(id: Long): RepositoryResult<Unit> = RepositoryResult.Success(Unit)
}

/**
 * Ecrã inicial da app depois de entrar: mostra os boards do utilizador com contagem de tarefas,
 * puxar para atualizar, criação/renomeação com validação e remoção com confirmação (issue #26).
 */
@Composable
fun BoardsScreen(
    onOpenBoard: (Long) -> Unit,
    onAbout: () -> Unit,
    onLogout: (() -> Unit)? = null,
    boardGateway: BoardGateway = SampleBoardGateway,
    viewModel: BoardsViewModel = viewModel(
        factory = appViewModelFactory { BoardsViewModel(gateway = boardGateway) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BoardsScreenContent(
        uiState = uiState,
        onOpenBoard = onOpenBoard,
        onRefresh = viewModel::refresh,
        onNewBoard = viewModel::openCreateDialog,
        onRenameBoard = viewModel::openRenameDialog,
        onDeleteBoard = viewModel::requestDelete,
        onEditorNameChanged = viewModel::onEditorNameChanged,
        onEditorConfirm = viewModel::confirmEditorDialog,
        onEditorDismiss = viewModel::dismissEditorDialog,
        onDeleteConfirm = viewModel::confirmDelete,
        onDeleteDismiss = viewModel::dismissDeleteDialog,
        onSnackbarDismissed = viewModel::onSnackbarDismissed,
        onAbout = onAbout,
        onLogout = onLogout,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardsScreenContent(
    uiState: BoardsUiState,
    onOpenBoard: (Long) -> Unit,
    onRefresh: () -> Unit,
    onNewBoard: () -> Unit,
    onRenameBoard: (BoardWithTaskCount) -> Unit,
    onDeleteBoard: (BoardWithTaskCount) -> Unit,
    onEditorNameChanged: (String) -> Unit,
    onEditorConfirm: () -> Unit,
    onEditorDismiss: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onDeleteDismiss: () -> Unit,
    onSnackbarDismissed: () -> Unit,
    onAbout: () -> Unit,
    onLogout: (() -> Unit)? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onSnackbarDismissed()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.boards_title)) },
                actions = {
                    TextButton(
                        onClick = onNewBoard,
                        modifier = Modifier.testTag(BoardsScreenTags.NEW_BOARD_BUTTON),
                    ) {
                        Text(stringResource(R.string.boards_new_action))
                    }
                    if (onLogout != null) {
                        TextButton(onClick = onLogout) {
                            Text(stringResource(R.string.action_logout))
                        }
                    }
                    IconButton(onClick = onAbout) {
                        Icon(
                            painterResource(R.drawable.ic_info),
                            contentDescription = stringResource(R.string.action_about),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                uiState.isInitialLoading && uiState.boards.isEmpty() -> {
                    FlowTaskLoadingState(isServerWaking = true)
                }

                uiState.fullScreenError != null && uiState.boards.isEmpty() -> {
                    FlowTaskErrorState(
                        message = uiState.fullScreenError,
                        onRetry = onRefresh,
                    )
                }

                uiState.boards.isEmpty() -> {
                    FlowTaskEmptyState(
                        title = stringResource(R.string.boards_empty_title),
                        description = stringResource(R.string.boards_empty_description),
                        actionLabel = stringResource(R.string.boards_new_action),
                        onAction = onNewBoard,
                    )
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
                            items = uiState.boards,
                            key = { it.board.id },
                        ) { item ->
                            BoardListCard(
                                item = item,
                                onClick = { onOpenBoard(item.board.id) },
                                onRename = { onRenameBoard(item) },
                                onDelete = { onDeleteBoard(item) },
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.editorDialog?.let { dialog ->
        BoardEditorDialog(
            state = dialog,
            onNameChanged = onEditorNameChanged,
            onConfirm = onEditorConfirm,
            onDismiss = onEditorDismiss,
        )
    }

    uiState.deleteDialog?.let { dialog ->
        BoardDeleteConfirmationDialog(
            state = dialog,
            onConfirm = onDeleteConfirm,
            onDismiss = onDeleteDismiss,
        )
    }
}

@Composable
private fun BoardListCard(
    item: BoardWithTaskCount,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(BoardsScreenTags.boardCard(item.board.id)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.board.name,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = when (item.taskCount) {
                        0 -> stringResource(R.string.boards_task_count_zero)
                        1 -> stringResource(R.string.boards_task_count_one)
                        else -> stringResource(R.string.boards_task_count_many, item.taskCount)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box {
                TextButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag(BoardsScreenTags.boardOptions(item.board.id)),
                ) {
                    Text(stringResource(R.string.boards_options_content_description))
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.boards_action_rename)) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.boards_action_delete)) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BoardEditorDialog(
    state: BoardEditorDialogState,
    onNameChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val errorText = state.serverError
        ?: state.localError?.takeIf { state.touched }?.let { stringResource(it.messageRes) }

    AlertDialog(
        onDismissRequest = { if (!state.isSubmitting) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (state.isRename) R.string.boards_dialog_rename_title else R.string.boards_dialog_create_title,
                ),
            )
        },
        text = {
            OutlinedTextField(
                value = state.name,
                onValueChange = onNameChanged,
                label = { Text(stringResource(R.string.boards_dialog_name_label)) },
                singleLine = true,
                enabled = !state.isSubmitting,
                isError = errorText != null,
                supportingText = errorText?.let { err -> { Text(err) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(BoardsScreenTags.DIALOG_NAME_FIELD),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = state.canConfirm,
                modifier = Modifier.testTag(BoardsScreenTags.DIALOG_CONFIRM_BUTTON),
            ) {
                Text(
                    stringResource(
                        if (state.isRename) R.string.boards_dialog_rename_confirm else R.string.boards_dialog_create_confirm,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isSubmitting) {
                Text(stringResource(R.string.boards_dialog_cancel))
            }
        },
    )
}

@Composable
private fun BoardDeleteConfirmationDialog(
    state: BoardDeleteDialogState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!state.isDeleting) onDismiss() },
        title = { Text(stringResource(R.string.boards_delete_title)) },
        text = { Text(stringResource(R.string.boards_delete_message, state.boardName)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !state.isDeleting,
                modifier = Modifier.testTag(BoardsScreenTags.DELETE_CONFIRM_BUTTON),
            ) {
                Text(stringResource(R.string.boards_delete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isDeleting) {
                Text(stringResource(R.string.boards_dialog_cancel))
            }
        },
    )
}

/** Board Kanban com as colunas A fazer, Em curso e Concluído (issue #27). */
@Composable
fun BoardScreen(
    boardId: Long,
    onBack: () -> Unit,
    boardGateway: BoardGateway = SampleBoardGateway,
    taskGateway: pt.uptomar.dam2026.flowtask.data.repository.TaskGateway = pt.uptomar.dam2026.flowtask.data.repository.EmptyTaskGateway,
    onBoardVisited: suspend (Long) -> Unit = {},
) {
    KanbanBoardScreen(
        boardId = boardId,
        onBack = onBack,
        boardGateway = boardGateway,
        taskGateway = taskGateway,
        onBoardVisited = onBoardVisited,
    )
}

@Preview(showBackground = true)
@Composable
private fun BoardsScreenPreview() {
    FlowTaskTheme {
        BoardsScreenContent(
            uiState = BoardsUiState(
                boards = listOf(
                    BoardWithTaskCount(
                        board = BoardEntity(1L, "Pessoal", Instant.EPOCH, Instant.EPOCH),
                        taskCount = 3,
                    ),
                    BoardWithTaskCount(
                        board = BoardEntity(2L, "Escola", Instant.EPOCH, Instant.EPOCH),
                        taskCount = 1,
                    ),
                ),
                isInitialLoading = false,
            ),
            onOpenBoard = {},
            onRefresh = {},
            onNewBoard = {},
            onRenameBoard = {},
            onDeleteBoard = {},
            onEditorNameChanged = {},
            onEditorConfirm = {},
            onEditorDismiss = {},
            onDeleteConfirm = {},
            onDeleteDismiss = {},
            onSnackbarDismissed = {},
            onAbout = {},
        )
    }
}
