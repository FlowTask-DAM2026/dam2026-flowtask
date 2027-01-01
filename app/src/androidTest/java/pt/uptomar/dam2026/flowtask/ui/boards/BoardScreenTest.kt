package pt.uptomar.dam2026.flowtask.ui.boards

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/**
 * Issue 3.4 (#27): testes de UI do ecrã do board Kanban — visualização por colunas fixas e mover
 * uma tarefa para outra coluna através do menu do cartão.
 */
@RunWith(AndroidJUnit4::class)
class BoardScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun movingTaskMovesCardToTargetColumnTab() {
        val task = TaskEntity(
            id = 42L,
            boardId = 1L,
            title = "Entregar relatório",
            priority = Priority.ALTA,
            kanbanColumn = KanbanColumn.A_FAZER,
            dueDate = LocalDate.of(2026, 12, 30),
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
        )
        val gateway = InMemoryTaskGateway(listOf(task))

        composeRule.setContent {
            FlowTaskTheme {
                KanbanBoardScreen(
                    boardId = 1L,
                    onBack = {},
                    boardGateway = SampleBoardGateway,
                    taskGateway = gateway,
                )
            }
        }

        composeRule.onNodeWithText("Entregar relatório").assertIsDisplayed()
        composeRule.onNodeWithTag(KanbanBoardTags.moveButton(42L)).performClick()
        composeRule.onNodeWithTag(KanbanBoardTags.moveTarget(42L, KanbanColumn.EM_CURSO)).performClick()

        composeRule.onNodeWithTag(KanbanBoardTags.columnTab(KanbanColumn.EM_CURSO)).performClick()
        composeRule.onNodeWithText("Entregar relatório").assertIsDisplayed()
    }

    private class InMemoryTaskGateway(initial: List<TaskEntity>) : TaskGateway {
        private val flow = MutableStateFlow(initial)
        override fun observeTasks(boardId: Long): Flow<List<TaskEntity>> = flow.map { list -> list.filter { it.boardId == boardId } }
        override fun observeTask(taskId: Long): Flow<TaskEntity?> = flow.map { list -> list.find { it.id == taskId } }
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
        ): RepositoryResult<TaskEntity> = RepositoryResult.Error("Não usado")
        override suspend fun moveTask(taskId: Long, column: KanbanColumn): RepositoryResult<TaskEntity> {
            val moved = flow.value.first { it.id == taskId }.copy(kanbanColumn = column)
            flow.value = flow.value.map { if (it.id == taskId) moved else it }
            return RepositoryResult.Success(moved)
        }
        override suspend fun deleteTask(taskId: Long): RepositoryResult<Unit> = RepositoryResult.Success(Unit)
    }
}
