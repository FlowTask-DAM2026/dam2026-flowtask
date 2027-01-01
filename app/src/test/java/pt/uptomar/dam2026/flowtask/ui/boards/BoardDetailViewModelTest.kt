package pt.uptomar.dam2026.flowtask.ui.boards

import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway

/**
 * Issue 3.4 (#27): testes unitários do [BoardDetailViewModel] — agrupamento pelas 3 colunas fixas,
 * mover tarefa atualiza backend + cache e mantém-se após refresh, e criação via [TaskFormValues].
 */
class BoardDetailViewModelTest {

    @Test
    fun `moving a task updates column in gateway and persists after refresh`() {
        val initial = TaskEntity(
            id = 10L,
            boardId = 1L,
            title = "Estudar DAM",
            priority = Priority.ALTA,
            kanbanColumn = KanbanColumn.A_FAZER,
            dueDate = LocalDate.of(2026, 12, 30),
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
        )
        val taskGateway = FakeTaskGateway(listOf(initial))
        var visitedBoardId: Long? = null

        val viewModel = BoardDetailViewModel(
            boardId = 1L,
            boardGateway = SampleBoardGateway,
            taskGateway = taskGateway,
            onBoardVisited = { visitedBoardId = it },
            externalScope = testScope(),
        )

        assertEquals(1L, visitedBoardId)
        assertEquals(1, viewModel.uiState.value.tasksIn(KanbanColumn.A_FAZER).size)
        assertEquals(0, viewModel.uiState.value.tasksIn(KanbanColumn.EM_CURSO).size)

        viewModel.moveTask(10L, KanbanColumn.EM_CURSO)
        assertEquals(1, taskGateway.moveCalls)
        assertEquals(0, viewModel.uiState.value.tasksIn(KanbanColumn.A_FAZER).size)
        assertEquals(1, viewModel.uiState.value.tasksIn(KanbanColumn.EM_CURSO).size)

        viewModel.refresh()
        assertEquals(1, viewModel.uiState.value.tasksIn(KanbanColumn.EM_CURSO).size)
        assertEquals("Estudar DAM", viewModel.uiState.value.tasksIn(KanbanColumn.EM_CURSO).single().title)
    }

    @Test
    fun `creating a task via TaskForm closes sheet and switches to target column`() {
        val taskGateway = FakeTaskGateway(emptyList())
        val viewModel = BoardDetailViewModel(
            boardId = 1L,
            boardGateway = SampleBoardGateway,
            taskGateway = taskGateway,
            externalScope = testScope(),
        )

        viewModel.openCreateTask()
        assertTrue(viewModel.uiState.value.isCreateSheetOpen)

        viewModel.createTask(
            TaskFormValues(
                boardId = 1L,
                title = "Rever Kanban",
                description = "Testar colunas",
                priority = TaskFormPriority.ALTA,
                column = TaskFormColumn.EM_CURSO,
                dueDate = LocalDate.of(2026, 12, 31),
            ),
        )

        assertFalse(viewModel.uiState.value.isCreateSheetOpen)
        assertEquals(KanbanColumn.EM_CURSO, viewModel.uiState.value.selectedColumn)
        assertEquals(listOf("Rever Kanban"), viewModel.uiState.value.tasksIn(KanbanColumn.EM_CURSO).map { it.title })
    }

    private fun testScope() = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private class FakeTaskGateway(initial: List<TaskEntity>) : TaskGateway {
        private val flow = MutableStateFlow(initial)
        private var nextId = 100L
        var moveCalls = 0

        override fun observeTasks(boardId: Long): Flow<List<TaskEntity>> =
            flow.map { list -> list.filter { it.boardId == boardId } }

        override fun observeTask(taskId: Long): Flow<TaskEntity?> =
            flow.map { list -> list.find { it.id == taskId } }

        override suspend fun refreshTasks(boardId: Long): RepositoryResult<List<TaskEntity>> =
            RepositoryResult.Success(flow.value.filter { it.boardId == boardId })

        override suspend fun createTask(
            boardId: Long,
            title: String,
            description: String?,
            priority: Priority,
            column: KanbanColumn,
            dueDate: LocalDate?,
        ): RepositoryResult<TaskEntity> {
            val entity = TaskEntity(
                id = nextId++,
                boardId = boardId,
                title = title,
                description = description,
                priority = priority,
                kanbanColumn = column,
                dueDate = dueDate,
                createdAt = Instant.EPOCH,
                updatedAt = Instant.EPOCH,
            )
            flow.value = flow.value + entity
            return RepositoryResult.Success(entity)
        }

        override suspend fun updateTask(
            taskId: Long,
            title: String,
            description: String?,
            priority: Priority,
            column: KanbanColumn,
            dueDate: LocalDate?,
        ): RepositoryResult<TaskEntity> {
            val existing = flow.value.first { it.id == taskId }
            val updated = existing.copy(
                title = title,
                description = description,
                priority = priority,
                kanbanColumn = column,
                dueDate = dueDate,
            )
            flow.value = flow.value.map { if (it.id == taskId) updated else it }
            return RepositoryResult.Success(updated)
        }

        override suspend fun moveTask(taskId: Long, column: KanbanColumn): RepositoryResult<TaskEntity> {
            moveCalls++
            val existing = flow.value.first { it.id == taskId }
            val moved = existing.copy(kanbanColumn = column)
            flow.value = flow.value.map { if (it.id == taskId) moved else it }
            return RepositoryResult.Success(moved)
        }

        override suspend fun deleteTask(taskId: Long): RepositoryResult<Unit> {
            flow.value = flow.value.filterNot { it.id == taskId }
            return RepositoryResult.Success(Unit)
        }
    }
}
