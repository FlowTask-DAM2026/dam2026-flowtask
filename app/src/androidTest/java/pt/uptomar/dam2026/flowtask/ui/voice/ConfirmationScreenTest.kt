package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway
import pt.uptomar.dam2026.flowtask.ui.boards.SampleBoardGateway
import pt.uptomar.dam2026.flowtask.ui.boards.TaskFormTags
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/**
 * Issue 5.10 (#43): testes de UI do ecrã de confirmação de comando de voz — impede criação quando
 * falta o título, mostra opção de criar board inexistente e só executa após confirmação.
 */
@RunWith(AndroidJUnit4::class)
class ConfirmationScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun missingTitleDisablesCreateAndUnmatchedBoardShowsCreateBoardOption() {
        composeRule.setContent {
            FlowTaskTheme {
                VoiceConfirmationScreen(
                    initialTranscript = "Cria uma tarefa, board: NovoBoard",
                    onBack = {},
                    boardGateway = SampleBoardGateway,
                )
            }
        }

        composeRule.onNodeWithTag(ConfirmationScreenTags.CREATE_MISSING_BOARD_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(TaskFormTags.SAVE_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun confirmingParsedTaskCallsGatewayAndOpensCreatedBoard() {
        var createdCount = 0
        var openedBoardId: Long? = null
        val fakeTaskGateway = object : TaskGateway {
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
                createdCount++
                return RepositoryResult.Success(
                    TaskEntity(10L, boardId, title, description, priority, column, dueDate, Instant.EPOCH, Instant.EPOCH),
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
            override suspend fun moveTask(taskId: Long, column: KanbanColumn): RepositoryResult<TaskEntity> = RepositoryResult.Error("Não usado")
            override suspend fun deleteTask(taskId: Long): RepositoryResult<Unit> = RepositoryResult.Success(Unit)
        }

        composeRule.setContent {
            FlowTaskTheme {
                VoiceConfirmationScreen(
                    initialTranscript = "Cria uma tarefa, board: Pessoal, titulo: estudar arquitetura",
                    onBack = {},
                    onTaskCreated = { openedBoardId = it },
                    boardGateway = SampleBoardGateway,
                    taskGateway = fakeTaskGateway,
                )
            }
        }

        composeRule.onNodeWithText("estudar arquitetura").assertIsDisplayed()
        assertEquals(0, createdCount)

        composeRule.onNodeWithTag(TaskFormTags.SAVE_BUTTON).performClick()
        composeRule.waitForIdle()

        assertEquals(1, createdCount)
        assertEquals(1L, openedBoardId)
    }
}
