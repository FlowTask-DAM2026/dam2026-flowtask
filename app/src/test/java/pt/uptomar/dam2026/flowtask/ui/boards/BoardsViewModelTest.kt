package pt.uptomar.dam2026.flowtask.ui.boards

import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.uptomar.dam2026.flowtask.data.local.BoardEntity
import pt.uptomar.dam2026.flowtask.data.local.BoardWithTaskCount
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult

/**
 * Issue 3.3 (#26): testes unitários do [BoardsViewModel] — impede nomes duplicados (mesmo com
 * maiúsculas diferentes), exige confirmação antes de apagar e preserva a cache em modo offline.
 */
class BoardsViewModelTest {

    @Test
    fun `prevents creating two boards with the same name regardless of case`() {
        val gateway = FakeBoardGateway(initial = listOf(board(1L, "Escola", 2)))
        val viewModel = BoardsViewModel(gateway, testScope())

        viewModel.openCreateDialog()
        viewModel.onEditorNameChanged("  escola ")
        assertEquals(BoardNameError.DUPLICATE, viewModel.uiState.value.editorDialog?.localError)
        assertFalse(viewModel.uiState.value.editorDialog!!.canConfirm)

        viewModel.confirmEditorDialog()
        assertEquals(0, gateway.createCalls)

        viewModel.onEditorNameChanged("Trabalho")
        assertNull(viewModel.uiState.value.editorDialog?.localError)
        assertTrue(viewModel.uiState.value.editorDialog!!.canConfirm)

        viewModel.confirmEditorDialog()
        assertEquals(1, gateway.createCalls)
        assertNull(viewModel.uiState.value.editorDialog)
        assertEquals(listOf("Escola", "Trabalho"), viewModel.uiState.value.boards.map { it.board.name })
    }

    @Test
    fun `deleting a board requires explicit confirmation and removes it only after confirming`() {
        val item = board(1L, "Escola", 3)
        val gateway = FakeBoardGateway(initial = listOf(item))
        val viewModel = BoardsViewModel(gateway, testScope())

        viewModel.requestDelete(item)
        assertNotNull(viewModel.uiState.value.deleteDialog)
        assertEquals(0, gateway.deleteCalls)

        viewModel.dismissDeleteDialog()
        assertNull(viewModel.uiState.value.deleteDialog)
        assertEquals(0, gateway.deleteCalls)

        viewModel.requestDelete(item)
        viewModel.confirmDelete()
        assertEquals(1, gateway.deleteCalls)
        assertTrue(viewModel.uiState.value.boards.isEmpty())
    }

    @Test
    fun `offline refresh keeps cached boards visible and flags offline state`() {
        val gateway = FakeBoardGateway(
            initial = listOf(board(1L, "Pessoal", 1)),
            refreshResult = RepositoryResult.Error(message = "Sem ligação", isOffline = true),
        )
        val viewModel = BoardsViewModel(gateway, testScope())

        assertTrue(viewModel.uiState.value.isOffline)
        assertNull(viewModel.uiState.value.fullScreenError)
        assertEquals(listOf("Pessoal"), viewModel.uiState.value.boards.map { it.board.name })
    }

    private fun testScope() = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private fun board(id: Long, name: String, count: Int) = BoardWithTaskCount(
        board = BoardEntity(id, name, Instant.EPOCH, Instant.EPOCH),
        taskCount = count,
    )

    private class FakeBoardGateway(
        initial: List<BoardWithTaskCount>,
        private val refreshResult: RepositoryResult<List<BoardEntity>> = RepositoryResult.Success(initial.map { it.board }),
    ) : BoardGateway {
        private val flow = MutableStateFlow(initial)
        private var nextId = 10L
        var createCalls = 0
        var deleteCalls = 0

        override fun observeBoards(): Flow<List<BoardEntity>> = flow.map { list -> list.map { it.board } }
        override fun observeBoardsWithTaskCounts(): Flow<List<BoardWithTaskCount>> = flow
        override fun observeBoard(id: Long): Flow<BoardEntity?> = flow.map { list -> list.find { it.board.id == id }?.board }

        override suspend fun refreshBoards(): RepositoryResult<List<BoardEntity>> = refreshResult

        override suspend fun createBoard(name: String): RepositoryResult<BoardEntity> {
            createCalls++
            val entity = BoardEntity(nextId++, name, Instant.EPOCH, Instant.EPOCH)
            flow.value = flow.value + BoardWithTaskCount(entity, 0)
            return RepositoryResult.Success(entity)
        }

        override suspend fun renameBoard(id: Long, name: String): RepositoryResult<BoardEntity> {
            val updated = BoardEntity(id, name, Instant.EPOCH, Instant.EPOCH)
            flow.value = flow.value.map { if (it.board.id == id) it.copy(board = updated) else it }
            return RepositoryResult.Success(updated)
        }

        override suspend fun deleteBoard(id: Long): RepositoryResult<Unit> {
            deleteCalls++
            flow.value = flow.value.filterNot { it.board.id == id }
            return RepositoryResult.Success(Unit)
        }
    }
}
