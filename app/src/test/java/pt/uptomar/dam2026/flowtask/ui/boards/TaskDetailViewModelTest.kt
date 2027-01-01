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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway

/**
 * Issue 3.6 (#29): testes unitários do detalhe, edição e remoção com confirmação de tarefas.
 */
class TaskDetailViewModelTest {

    @Test
    fun `editing a task updates it in gateway and deleting requires explicit confirmation`() {
        val task = TaskEntity(
            id = 7L,
            boardId = 1L,
            title = "Rever código",
            description = "Verificar testes",
            priority = Priority.MEDIA,
            kanbanColumn = KanbanColumn.A_FAZER,
            dueDate = LocalDate.of(2026, 12, 30),
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
        )
        val gateway = FakeTaskGateway(listOf(task))
        val viewModel = BoardDetailViewModel(
            boardId = 1L,
            boardGateway = SampleBoardGateway,
            taskGateway = gateway,
            externalScope = testScope(),
        )

        // Abrir detalhe e editar.
        viewModel.openTaskDetail(task)
        assertEquals(task, viewModel.uiState.value.selectedTask)
        viewModel.startEditingSelectedTask()
        assertNotNull(viewModel.uiState.value.editingTask)

        viewModel.updateTask(
            TaskFormValues(
                boardId = 1L,
                title = "Rever código e docs",
                description = "Tudo revisto",
                priority = TaskFormPriority.ALTA,
                column = TaskFormColumn.EM_CURSO,
                dueDate = LocalDate.of(2026, 12, 31),
            ),
        )
        assertNull(viewModel.uiState.value.editingTask)
        val edited = viewModel.uiState.value.tasks.single()
        assertEquals("Rever código e docs", edited.title)
        assertEquals(KanbanColumn.EM_CURSO, edited.kanbanColumn)

        // Pedir remoção: cancelar não apaga; confirmar apaga e remove do board.
        viewModel.openTaskDetail(edited)
        viewModel.requestDeleteSelectedTask()
        assertNotNull(viewModel.uiState.value.deleteTaskDialog)
        viewModel.dismissDeleteTask()
        assertEquals(0, gateway.deleteCalls)
        assertEquals(1, viewModel.uiState.value.tasks.size)

        viewModel.requestDeleteSelectedTask()
        viewModel.confirmDeleteTask()
        assertEquals(1, gateway.deleteCalls)
        assertNull(viewModel.uiState.value.selectedTask)
        assertTrue(viewModel.uiState.value.tasks.isEmpty())
    }

    private fun testScope() = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private class FakeTaskGateway(initial: List<TaskEntity>) : TaskGateway {
        private val flow = MutableStateFlow(initial)
        var deleteCalls = 0

        override fun observeTasks(boardId: Long): Flow<List<TaskEntity>> = flow.map { it.filter { t -> t.boardId == boardId } }
        override fun observeTask(taskId: Long): Flow<TaskEntity?> = flow.map { it.find { t -> t.id == taskId } }
        override suspend fun refreshTasks(boardId: Long): RepositoryResult<List<TaskEntity>> = RepositoryResult.Success(flow.value)
        override suspend fun createTask(
            boardId: Long,
            title: String,
            description: String?,
            priority: Priority,
            column: KanbanColumn,
            dueDate: LocalDate?,
        ): RepositoryResult<TaskEntity> = RepositoryResult.Error("Não usado")
        override suspend fun updateTask(
            taskId: Long,
            title: String,
            description: String?,
            priority: Priority,
            column: KanbanColumn,
            dueDate: LocalDate?,
        ): RepositoryResult<TaskEntity> {
            val updated = flow.value.first { it.id == taskId }.copy(
                title = title,
                description = description,
                priority = priority,
                kanbanColumn = column,
                dueDate = dueDate,
            )
            flow.value = flow.value.map { if (it.id == taskId) updated else it }
            return RepositoryResult.Success(updated)
        }
        override suspend fun moveTask(taskId: Long, column: KanbanColumn): RepositoryResult<TaskEntity> = RepositoryResult.Error("Não usado")
        override suspend fun deleteTask(taskId: Long): RepositoryResult<Unit> {
            deleteCalls++
            flow.value = flow.value.filterNot { it.id == taskId }
            return RepositoryResult.Success(Unit)
        }
    }
}
