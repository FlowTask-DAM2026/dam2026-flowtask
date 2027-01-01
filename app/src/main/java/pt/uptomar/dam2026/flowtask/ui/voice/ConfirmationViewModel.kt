package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.flowtask.data.local.BoardEntity
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway
import pt.uptomar.dam2026.flowtask.parser.ParsedKanbanColumn
import pt.uptomar.dam2026.flowtask.parser.ParsedPriority
import pt.uptomar.dam2026.flowtask.parser.VoiceCommandAction
import pt.uptomar.dam2026.flowtask.parser.VoiceCommandParser
import pt.uptomar.dam2026.flowtask.ui.boards.BoardOption
import pt.uptomar.dam2026.flowtask.ui.boards.TaskFormColumn
import pt.uptomar.dam2026.flowtask.ui.boards.TaskFormPriority
import pt.uptomar.dam2026.flowtask.ui.boards.TaskFormValues
import pt.uptomar.dam2026.flowtask.ui.boards.toDomainColumn
import pt.uptomar.dam2026.flowtask.ui.boards.toDomainPriority
import pt.uptomar.dam2026.flowtask.ui.boards.toOption
import pt.uptomar.dam2026.flowtask.ui.calendar.EventFormValues

/** Destino aberto automaticamente após o utilizador confirmar e criar o item por voz (issue #43). */
sealed interface VoiceCreatedDestination {
    data class OpenBoard(val boardId: Long) : VoiceCreatedDestination
    data class OpenCalendar(val date: LocalDate) : VoiceCreatedDestination
}

/** Estado do ecrã de confirmação de comando de voz (ADR-0012, issue #43). */
data class ConfirmationUiState(
    val transcript: String = "",
    val selectedAction: VoiceCommandAction = VoiceCommandAction.CREATE_TASK,
    val boards: List<BoardOption> = emptyList(),
    val unmatchedBoardName: String? = null,
    val isCreatingBoard: Boolean = false,
    val taskInitialValues: TaskFormValues = TaskFormValues(),
    val eventInitialValues: EventFormValues = EventFormValues(),
    val parseVersion: Int = 0,
    val isSubmitting: Boolean = false,
    val snackbarMessage: String? = null,
    val createdDestination: VoiceCreatedDestination? = null,
)

/**
 * ViewModel do ecrã de confirmação do comando de voz (ADR-0012, issue #43):
 * - Interpreta o texto transcrito com [VoiceCommandParser] e pré-preenche [TaskFormValues] ou
 *   [EventFormValues] sem nunca executar nenhuma escrita automática.
 * - Permite editar o texto e clicar em "Interpretar de novo".
 * - Escolhe o board por omissão (último usado ou "Pessoal") e permite criar um board inexistente.
 * - Só cria a tarefa ou o evento quando o utilizador toca explicitamente em "Criar".
 */
class ConfirmationViewModel(
    initialTranscript: String,
    private val boardGateway: BoardGateway,
    private val taskGateway: TaskGateway,
    private val eventGateway: EventGateway,
    private val lastUsedBoardIdFlow: Flow<Long?> = flowOf(null),
    private val parser: VoiceCommandParser = VoiceCommandParser(),
    private val referenceDateProvider: () -> LocalDate = { LocalDate.now() },
    private val externalScope: CoroutineScope? = null,
) : ViewModel() {

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private var cachedBoards: List<BoardEntity> = emptyList()
    private var lastUsedBoardId: Long? = null

    private val _uiState = MutableStateFlow(ConfirmationUiState(transcript = initialTranscript))
    val uiState: StateFlow<ConfirmationUiState> = _uiState.asStateFlow()

    init {
        parseAndApply(initialTranscript, incrementVersion = true)
        scope.launch {
            lastUsedBoardIdFlow.collect { lastId ->
                lastUsedBoardId = lastId
                reconcileBoardsOnCurrentState()
            }
        }
        scope.launch {
            boardGateway.observeBoards().collect { boards ->
                cachedBoards = boards
                reconcileBoardsOnCurrentState()
            }
        }
    }

    fun onTranscriptChanged(value: String) {
        _uiState.update { it.copy(transcript = value) }
    }

    fun reparse() {
        parseAndApply(_uiState.value.transcript, incrementVersion = true)
    }

    fun selectAction(action: VoiceCommandAction) {
        _uiState.update { it.copy(selectedAction = action) }
    }

    fun createMissingBoard() {
        val missingName = _uiState.value.unmatchedBoardName?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (_uiState.value.isCreatingBoard) return

        _uiState.update { it.copy(isCreatingBoard = true) }
        scope.launch {
            when (val result = boardGateway.createBoard(missingName)) {
                is RepositoryResult.Success -> {
                    val created = result.data
                    _uiState.update { state ->
                        val updatedBoards = (state.boards.filterNot { it.id == created.id } + created.toOption())
                        state.copy(
                            boards = updatedBoards,
                            unmatchedBoardName = null,
                            isCreatingBoard = false,
                            taskInitialValues = state.taskInitialValues.copy(boardId = created.id),
                            parseVersion = state.parseVersion + 1,
                        )
                    }
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(isCreatingBoard = false, snackbarMessage = result.message)
                }
            }
        }
    }

    fun confirmTask(values: TaskFormValues) {
        if (_uiState.value.isSubmitting) return
        val boardId = values.boardId ?: return
        _uiState.update { it.copy(isSubmitting = true, snackbarMessage = null) }

        scope.launch {
            val result = taskGateway.createTask(
                boardId = boardId,
                title = values.title,
                description = values.description.takeIf { it.isNotBlank() },
                priority = values.priority.toDomainPriority(),
                column = values.column.toDomainColumn(),
                dueDate = values.dueDate,
            )
            when (result) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        createdDestination = VoiceCreatedDestination.OpenBoard(result.data.boardId),
                    )
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = result.message)
                }
            }
        }
    }

    fun confirmEvent(values: EventFormValues) {
        if (_uiState.value.isSubmitting) return
        val date = values.date ?: return
        val startTime = values.startTime ?: return
        _uiState.update { it.copy(isSubmitting = true, snackbarMessage = null) }

        scope.launch {
            val result = eventGateway.createEvent(
                title = values.title,
                date = date,
                startTime = startTime,
                endTime = values.endTime,
                location = values.location.takeIf { it.isNotBlank() },
                description = values.description.takeIf { it.isNotBlank() },
            )
            when (result) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        createdDestination = VoiceCreatedDestination.OpenCalendar(result.data.date),
                    )
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, snackbarMessage = result.message)
                }
            }
        }
    }

    fun onSnackbarDismissed() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun parseAndApply(rawText: String, incrementVersion: Boolean) {
        val parsed = parser.parse(rawText, referenceDate = referenceDateProvider())
        val resolvedAction = parsed.action ?: _uiState.value.selectedAction
        val boardResolution = resolveBoardSelection(parsed.boardName)

        val taskValues = TaskFormValues(
            boardId = boardResolution.selectedBoardId,
            title = parsed.title.orEmpty(),
            description = parsed.description.orEmpty(),
            priority = parsed.priority.toFormPriority(),
            column = parsed.column.toFormColumn(),
            dueDate = parsed.date,
        )
        val eventValues = EventFormValues(
            title = parsed.title.orEmpty(),
            date = parsed.date ?: referenceDateProvider(),
            startTime = parsed.startTime,
            endTime = parsed.endTime,
            location = parsed.location.orEmpty(),
            description = parsed.description.orEmpty(),
        )

        _uiState.update { state ->
            state.copy(
                transcript = rawText,
                selectedAction = resolvedAction,
                boards = cachedBoards.map { it.toOption() },
                unmatchedBoardName = boardResolution.unmatchedBoardName,
                taskInitialValues = taskValues,
                eventInitialValues = eventValues,
                parseVersion = if (incrementVersion) state.parseVersion + 1 else state.parseVersion,
            )
        }
    }

    private fun reconcileBoardsOnCurrentState() {
        val options = cachedBoards.map { it.toOption() }
        val current = _uiState.value
        val parsed = parser.parse(current.transcript, referenceDate = referenceDateProvider())
        val resolution = resolveBoardSelection(parsed.boardName)
        val updatedBoardId = current.taskInitialValues.boardId
            ?.takeIf { id -> options.any { it.id == id } }
            ?: resolution.selectedBoardId

        _uiState.update { state ->
            val boardChanged = updatedBoardId != state.taskInitialValues.boardId
            state.copy(
                boards = options,
                unmatchedBoardName = resolution.unmatchedBoardName,
                taskInitialValues = state.taskInitialValues.copy(boardId = updatedBoardId),
                parseVersion = if (boardChanged) state.parseVersion + 1 else state.parseVersion,
            )
        }
    }

    private fun resolveBoardSelection(spokenBoard: String?): BoardResolution {
        val trimmedSpoken = spokenBoard?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmedSpoken != null) {
            val matchedName = parser.matchBoardName(trimmedSpoken, cachedBoards.map { it.name })
            if (matchedName != null) {
                val matchedId = cachedBoards.firstOrNull { it.name == matchedName }?.id
                return BoardResolution(selectedBoardId = matchedId, unmatchedBoardName = null)
            }
            return BoardResolution(
                selectedBoardId = defaultBoardId(),
                unmatchedBoardName = trimmedSpoken,
            )
        }
        return BoardResolution(selectedBoardId = defaultBoardId(), unmatchedBoardName = null)
    }

    private fun defaultBoardId(): Long? {
        val lastId = lastUsedBoardId
        if (lastId != null && cachedBoards.any { it.id == lastId }) {
            return lastId
        }
        val pessoal = cachedBoards.firstOrNull { it.name.equals("Pessoal", ignoreCase = true) }
        if (pessoal != null) return pessoal.id
        return cachedBoards.firstOrNull()?.id
    }

    private data class BoardResolution(
        val selectedBoardId: Long?,
        val unmatchedBoardName: String?,
    )
}

private fun ParsedPriority.toFormPriority(): TaskFormPriority = when (this) {
    ParsedPriority.BAIXA -> TaskFormPriority.BAIXA
    ParsedPriority.MEDIA -> TaskFormPriority.MEDIA
    ParsedPriority.ALTA -> TaskFormPriority.ALTA
}

private fun ParsedKanbanColumn.toFormColumn(): TaskFormColumn = when (this) {
    ParsedKanbanColumn.A_FAZER -> TaskFormColumn.A_FAZER
    ParsedKanbanColumn.EM_CURSO -> TaskFormColumn.EM_CURSO
    ParsedKanbanColumn.CONCLUIDO -> TaskFormColumn.CONCLUIDO
}
