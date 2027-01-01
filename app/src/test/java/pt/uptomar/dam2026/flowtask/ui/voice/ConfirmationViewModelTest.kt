package pt.uptomar.dam2026.flowtask.ui.voice

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.uptomar.dam2026.flowtask.data.local.BoardEntity
import pt.uptomar.dam2026.flowtask.data.local.BoardWithTaskCount
import pt.uptomar.dam2026.flowtask.data.local.EventEntity
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway
import pt.uptomar.dam2026.flowtask.parser.VoiceCommandAction

/**
 * Issue 5.10 (#43): testes unitários do [ConfirmationViewModel] — nenhum comando é executado sem
 * confirmação explícita, board por omissão usa último usado ou "Pessoal", board inexistente pode
 * ser criado e reinterpretar atualiza os campos.
 */
class ConfirmationViewModelTest {

    private val refDate = LocalDate.of(2026, 12, 26)

    @Test
    fun `never executes automatically and creates task on explicit confirmation opening target board`() {
        val boardGateway = FakeBoardGateway(
            listOf(
                BoardEntity(1L, "Pessoal", Instant.EPOCH, Instant.EPOCH),
                BoardEntity(2L, "Faculdade", Instant.EPOCH, Instant.EPOCH),
            ),
        )
        val taskGateway = FakeTaskGateway()
        val eventGateway = FakeEventGateway()

        val viewModel = ConfirmationViewModel(
            initialTranscript = "Cria uma tarefa, titulo: estudar arquitetura de software, prioridade: alta",
            boardGateway = boardGateway,
            taskGateway = taskGateway,
            eventGateway = eventGateway,
            lastUsedBoardIdFlow = flowOf(2L),
            referenceDateProvider = { refDate },
            externalScope = testScope(),
        )

        // Nada foi criado automaticamente antes de confirmar.
        assertEquals(0, taskGateway.createCalls)
        assertEquals(0, eventGateway.createCalls)
        assertEquals(VoiceCommandAction.CREATE_TASK, viewModel.uiState.value.selectedAction)
        assertEquals(2L, viewModel.uiState.value.taskInitialValues.boardId)
        assertEquals("estudar arquitetura de software", viewModel.uiState.value.taskInitialValues.title)

        // Só cria após confirmação explícita e abre o board destino.
        viewModel.confirmTask(viewModel.uiState.value.taskInitialValues)
        assertEquals(1, taskGateway.createCalls)
        assertEquals(VoiceCreatedDestination.OpenBoard(2L), viewModel.uiState.value.createdDestination)
    }

    @Test
    fun `unmatched spoken board can be created directly and reparsing updates event fields`() {
        val boardGateway = FakeBoardGateway(listOf(BoardEntity(1L, "Pessoal", Instant.EPOCH, Instant.EPOCH)))
        val taskGateway = FakeTaskGateway()
        val eventGateway = FakeEventGateway()

        val viewModel = ConfirmationViewModel(
            initialTranscript = "Cria uma tarefa, board: Projeto Novo, titulo: preparar demo",
            boardGateway = boardGateway,
            taskGateway = taskGateway,
            eventGateway = eventGateway,
            referenceDateProvider = { refDate },
            externalScope = testScope(),
        )

        assertEquals("Projeto Novo", viewModel.uiState.value.unmatchedBoardName)
        viewModel.createMissingBoard()
        assertNull(viewModel.uiState.value.unmatchedBoardName)
        assertEquals(10L, viewModel.uiState.value.taskInitialValues.boardId)

        // Editar texto e interpretar de novo como evento.
        viewModel.onTranscriptChanged("Agenda uma reunião para amanhã às 15 horas, titulo: reunião de equipa, board: calendario")
        viewModel.reparse()

        assertEquals(VoiceCommandAction.CREATE_EVENT, viewModel.uiState.value.selectedAction)
        assertEquals(refDate.plusDays(1), viewModel.uiState.value.eventInitialValues.date)
        assertEquals(LocalTime.of(15, 0), viewModel.uiState.value.eventInitialValues.startTime)
        assertEquals(LocalTime.of(16, 0), viewModel.uiState.value.eventInitialValues.endTime)

        viewModel.confirmEvent(viewModel.uiState.value.eventInitialValues)
        assertEquals(1, eventGateway.createCalls)
        assertEquals(
            VoiceCreatedDestination.OpenCalendar(refDate.plusDays(1)),
            viewModel.uiState.value.createdDestination,
        )
    }

    private fun testScope() = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private class FakeBoardGateway(initial: List<BoardEntity>) : BoardGateway {
        private val flow = MutableStateFlow(initial)
        private var nextId = 10L
        override fun observeBoards(): Flow<List<BoardEntity>> = flow
        override fun observeBoardsWithTaskCounts(): Flow<List<BoardWithTaskCount>> =
            flow.map { list -> list.map { BoardWithTaskCount(it, 0) } }
        override fun observeBoard(id: Long): Flow<BoardEntity?> = flow.map { list -> list.find { it.id == id } }
        override suspend fun refreshBoards(): RepositoryResult<List<BoardEntity>> = RepositoryResult.Success(flow.value)
        override suspend fun createBoard(name: String): RepositoryResult<BoardEntity> {
            val created = BoardEntity(nextId++, name, Instant.EPOCH, Instant.EPOCH)
            flow.value = flow.value + created
            return RepositoryResult.Success(created)
        }
        override suspend fun renameBoard(id: Long, name: String): RepositoryResult<BoardEntity> =
            RepositoryResult.Error("Não usado")
        override suspend fun deleteBoard(id: Long): RepositoryResult<Unit> = RepositoryResult.Success(Unit)
    }

    private class FakeTaskGateway : TaskGateway {
        var createCalls = 0
        override fun observeTasks(boardId: Long): Flow<List<TaskEntity>> = flowOf(emptyList())
        override fun observeTask(taskId: Long): Flow<TaskEntity?> = flowOf(null)
        override suspend fun refreshTasks(boardId: Long): RepositoryResult<List<TaskEntity>> = RepositoryResult.Success(emptyList())
        override suspend fun createTask(
            boardId: Long,
            title: String,
            description: String?,
            priority: Priority,
            column: KanbanColumn,
            dueDate: LocalDate?,
        ): RepositoryResult<TaskEntity> {
            createCalls++
            return RepositoryResult.Success(
                TaskEntity(1L, boardId, title, description, priority, column, dueDate, Instant.EPOCH, Instant.EPOCH),
            )
        }
        override suspend fun updateTask(
            taskId: Long,
            title: String,
            description: String?,
            priority: Priority,
            column: KanbanColumn,
            dueDate: LocalDate?,
        ): RepositoryResult<TaskEntity> = RepositoryResult.Error("Não usado")
        override suspend fun moveTask(taskId: Long, column: KanbanColumn): RepositoryResult<TaskEntity> =
            RepositoryResult.Error("Não usado")
        override suspend fun deleteTask(taskId: Long): RepositoryResult<Unit> = RepositoryResult.Success(Unit)
    }

    private class FakeEventGateway : EventGateway {
        var createCalls = 0
        override fun observeEventsInRange(from: LocalDate, to: LocalDate): Flow<List<EventEntity>> = flowOf(emptyList())
        override fun observeEventsForDate(date: LocalDate): Flow<List<EventEntity>> = flowOf(emptyList())
        override fun observeEvent(eventId: Long): Flow<EventEntity?> = flowOf(null)
        override suspend fun refreshEvents(from: LocalDate, to: LocalDate): RepositoryResult<List<EventEntity>> =
            RepositoryResult.Success(emptyList())
        override suspend fun createEvent(
            title: String,
            date: LocalDate,
            startTime: LocalTime,
            endTime: LocalTime?,
            location: String?,
            description: String?,
            isMeeting: Boolean,
        ): RepositoryResult<EventEntity> {
            createCalls++
            return RepositoryResult.Success(
                EventEntity(1L, title, date, startTime, endTime ?: startTime.plusHours(1), location, description, Instant.EPOCH, Instant.EPOCH),
            )
        }
        override suspend fun updateEvent(
            eventId: Long,
            title: String,
            date: LocalDate,
            startTime: LocalTime,
            endTime: LocalTime?,
            location: String?,
            description: String?,
        ): RepositoryResult<EventEntity> = RepositoryResult.Error("Não usado")
        override suspend fun deleteEvent(eventId: Long): RepositoryResult<Unit> = RepositoryResult.Success(Unit)
    }
}
