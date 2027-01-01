package pt.uptomar.dam2026.flowtask.ui.boards

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.local.BoardEntity
import pt.uptomar.dam2026.flowtask.data.local.BoardWithTaskCount
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/**
 * Issue 3.3 (#26): testes de UI da lista de boards — bloqueio de nome duplicado no diálogo e
 * confirmação explícita antes de apagar um board.
 */
@RunWith(AndroidJUnit4::class)
class BoardsScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun createDialogRejectsDuplicateBoardNameCaseInsensitively() {
        val gateway = InMemoryBoardGateway(listOf(BoardWithTaskCount(BoardEntity(1L, "Escola", Instant.EPOCH, Instant.EPOCH), 2)))

        composeRule.setContent {
            FlowTaskTheme {
                BoardsScreen(onOpenBoard = {}, onAbout = {}, boardGateway = gateway)
            }
        }

        composeRule.onNodeWithText("Escola").assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.boards_task_count_many, 2)).assertIsDisplayed()

        composeRule.onNodeWithTag(BoardsScreenTags.NEW_BOARD_BUTTON).performClick()
        composeRule.onNodeWithTag(BoardsScreenTags.DIALOG_NAME_FIELD).performTextInput("escola")

        composeRule.onNodeWithText(text(R.string.boards_error_name_duplicate)).assertIsDisplayed()
        composeRule.onNodeWithTag(BoardsScreenTags.DIALOG_CONFIRM_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun deleteBoardShowsConfirmationWarningThatTasksWillBeDeleted() {
        val gateway = InMemoryBoardGateway(listOf(BoardWithTaskCount(BoardEntity(1L, "Escola", Instant.EPOCH, Instant.EPOCH), 2)))

        composeRule.setContent {
            FlowTaskTheme {
                BoardsScreen(onOpenBoard = {}, onAbout = {}, boardGateway = gateway)
            }
        }

        composeRule.onNodeWithTag(BoardsScreenTags.boardOptions(1L)).performClick()
        composeRule.onNodeWithText(text(R.string.boards_action_delete)).performClick()

        composeRule.onNodeWithText(text(R.string.boards_delete_title)).assertIsDisplayed()
        composeRule.onNodeWithTag(BoardsScreenTags.DELETE_CONFIRM_BUTTON).performClick()

        composeRule.onNodeWithText(text(R.string.boards_empty_title)).assertIsDisplayed()
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)

    private class InMemoryBoardGateway(initial: List<BoardWithTaskCount>) : BoardGateway {
        private val flow = MutableStateFlow(initial)
        override fun observeBoards(): Flow<List<BoardEntity>> = flow.map { list -> list.map { it.board } }
        override fun observeBoardsWithTaskCounts(): Flow<List<BoardWithTaskCount>> = flow
        override fun observeBoard(id: Long): Flow<BoardEntity?> = flow.map { list -> list.find { it.board.id == id }?.board }
        override suspend fun refreshBoards(): RepositoryResult<List<BoardEntity>> = RepositoryResult.Success(flow.value.map { it.board })
        override suspend fun createBoard(name: String): RepositoryResult<BoardEntity> {
            val entity = BoardEntity(2L, name, Instant.EPOCH, Instant.EPOCH)
            flow.value = flow.value + BoardWithTaskCount(entity, 0)
            return RepositoryResult.Success(entity)
        }
        override suspend fun renameBoard(id: Long, name: String): RepositoryResult<BoardEntity> {
            val entity = BoardEntity(id, name, Instant.EPOCH, Instant.EPOCH)
            flow.value = flow.value.map { if (it.board.id == id) it.copy(board = entity) else it }
            return RepositoryResult.Success(entity)
        }
        override suspend fun deleteBoard(id: Long): RepositoryResult<Unit> {
            flow.value = flow.value.filterNot { it.board.id == id }
            return RepositoryResult.Success(Unit)
        }
    }
}
