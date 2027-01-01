package pt.uptomar.dam2026.flowtask.ui.boards

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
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
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/**
 * Issue 3.6 (#29): testes de UI da folha de detalhe e do diálogo de confirmação de remoção de tarefa.
 */
@RunWith(AndroidJUnit4::class)
class TaskDetailSheetTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun deletingTaskRequiresConfirmationAndRemovesTaskFromBoard() {
        val task = TaskEntity(
            id = 55L,
            boardId = 1L,
            title = "Preparar slides",
            description = "Incluir demonstração ao vivo",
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

        // Abrir detalhe e ver descrição completa.
        composeRule.onNodeWithTag(KanbanBoardTags.taskCard(55L)).performClick()
        composeRule.onNodeWithText("Incluir demonstração ao vivo").assertIsDisplayed()

        // Cancelar primeira vez mantém a tarefa.
        composeRule.onNodeWithTag(KanbanBoardTags.DETAIL_DELETE_BUTTON).performClick()
        composeRule.onNodeWithText(text(R.string.task_delete_title)).assertIsDisplayed()
        composeRule.onNodeWithTag(KanbanBoardTags.DELETE_CANCEL_BUTTON).performClick()
        composeRule.onNodeWithText("Incluir demonstração ao vivo").assertIsDisplayed()

        // Confirmar segunda vez remove a tarefa do board.
        composeRule.onNodeWithTag(KanbanBoardTags.DETAIL_DELETE_BUTTON).performClick()
        composeRule.onNodeWithTag(KanbanBoardTags.DELETE_CONFIRM_BUTTON).performClick()
        composeRule.onNodeWithText("Preparar slides").assertDoesNotExist()
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)

    private class InMemoryTaskGateway(initial: List<TaskEntity>) : TaskGateway {
        private val flow = MutableStateFlow(initial)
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
        ): RepositoryResult<TaskEntity> = RepositoryResult.Error("Não usado")
        override suspend fun moveTask(taskId: Long, column: KanbanColumn): RepositoryResult<TaskEntity> = RepositoryResult.Error("Não usado")
        override suspend fun deleteTask(taskId: Long): RepositoryResult<Unit> {
            flow.value = flow.value.filterNot { it.id == taskId }
            return RepositoryResult.Success(Unit)
        }
    }
}
