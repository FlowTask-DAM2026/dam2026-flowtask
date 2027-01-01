package pt.uptomar.dam2026.flowtask.data.repository

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pt.uptomar.dam2026.flowtask.data.local.BoardDao
import pt.uptomar.dam2026.flowtask.data.local.BoardEntity
import pt.uptomar.dam2026.flowtask.data.local.BoardWithTaskCount
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskDao
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.remote.InMemoryAuthTokenProvider

/**
 * Issue 3.2 (#25): testa os repositórios online-primeiro de boards e tarefas contra um servidor
 * HTTP local real — cache local preservada sem rede, escritas só gravam após sucesso no backend e
 * erros em português são propagados sem corromper o Room.
 */
class BoardAndTaskRepositoryTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private lateinit var boardDao: FakeBoardDao
    private lateinit var taskDao: FakeTaskDao

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        baseUrl = "http://127.0.0.1:${server.address.port}/"
        taskDao = FakeTaskDao()
        boardDao = FakeBoardDao(taskDao)
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `cached boards and tasks remain visible when refresh fails without network`() = runBlocking {
        server.createContext("/api/boards") { exchange ->
            exchange.sendJson(
                200,
                """
                [
                  { "id": 1, "nome": "Pessoal", "criadoEm": "2026-12-01T10:00:00Z", "atualizadoEm": "2026-12-01T10:00:00Z" },
                  { "id": 2, "nome": "Escola", "criadoEm": "2026-12-02T10:00:00Z", "atualizadoEm": "2026-12-02T10:00:00Z" }
                ]
                """,
            )
        }
        server.createContext("/api/boards/1/tasks") { exchange ->
            exchange.sendJson(
                200,
                """
                [
                  {
                    "id": 10,
                    "boardId": 1,
                    "titulo": "Estudar DAM",
                    "descricao": "Rever Room",
                    "prioridade": "ALTA",
                    "coluna": "A_FAZER",
                    "dataLimite": "2026-12-30",
                    "criadoEm": "2026-12-01T11:00:00Z",
                    "atualizadoEm": "2026-12-01T11:00:00Z"
                  }
                ]
                """,
            )
        }
        server.start()

        val onlineNetwork = createNetwork(baseUrl)
        val onlineBoards = BoardRepository(onlineNetwork.boardApi, boardDao, onlineNetwork.json)
        val onlineTasks = TaskRepository(onlineNetwork.taskApi, taskDao, onlineNetwork.json)

        assertTrue(onlineBoards.refreshBoards() is RepositoryResult.Success)
        assertTrue(onlineTasks.refreshTasks(1L) is RepositoryResult.Success)
        assertEquals(listOf("Pessoal", "Escola"), onlineBoards.observeBoards().first().map { it.name })
        assertEquals(listOf("Estudar DAM"), onlineTasks.observeTasks(1L).first().map { it.title })

        // Agora sem rede (porta fechada): o refresh devolve erro offline mas a cache continua intacta.
        val closedPort = ServerSocket(0).use { it.localPort }
        val offlineNetwork = createNetwork("http://127.0.0.1:$closedPort/")
        val offlineBoards = BoardRepository(offlineNetwork.boardApi, boardDao, offlineNetwork.json)
        val offlineTasks = TaskRepository(offlineNetwork.taskApi, taskDao, offlineNetwork.json)

        val boardRefreshError = offlineBoards.refreshBoards()
        val taskRefreshError = offlineTasks.refreshTasks(1L)
        assertTrue(boardRefreshError is RepositoryResult.Error && boardRefreshError.isOffline)
        assertTrue(taskRefreshError is RepositoryResult.Error && taskRefreshError.isOffline)

        // Os dados já vistos continuam disponíveis na cache local.
        assertEquals(listOf("Pessoal", "Escola"), offlineBoards.observeBoards().first().map { it.name })
        assertEquals(listOf("Estudar DAM"), offlineTasks.observeTasks(1L).first().map { it.title })
        assertEquals(1, offlineBoards.observeBoardsWithTaskCounts().first().first { it.board.id == 1L }.taskCount)
    }

    @Test
    fun `online-first board and task mutations update Room only after backend succeeds`() = runBlocking {
        server.createContext("/api/boards") { exchange ->
            if (exchange.requestMethod == "POST") {
                val body = exchange.requestBody.readBytes().toString(StandardCharsets.UTF_8)
                if (body.contains("Repetido")) {
                    exchange.sendJson(
                        409,
                        """{ "codigo": "CONFLITO", "mensagem": "Já existe um board com esse nome.", "campos": { "nome": "Já existe um board com esse nome." } }""",
                    )
                } else {
                    exchange.sendJson(
                        201,
                        """{ "id": 5, "nome": "Faculdade", "criadoEm": "2026-12-10T09:00:00Z", "atualizadoEm": "2026-12-10T09:00:00Z" }""",
                    )
                }
            }
        }
        server.createContext("/api/boards/5") { exchange ->
            when (exchange.requestMethod) {
                "PUT" -> exchange.sendJson(
                    200,
                    """{ "id": 5, "nome": "IPT DAM", "criadoEm": "2026-12-10T09:00:00Z", "atualizadoEm": "2026-12-10T09:05:00Z" }""",
                )
                "DELETE" -> {
                    exchange.sendResponseHeaders(204, -1)
                    exchange.close()
                }
            }
        }
        server.createContext("/api/boards/5/tasks") { exchange ->
            exchange.sendJson(
                201,
                """
                {
                  "id": 99,
                  "boardId": 5,
                  "titulo": "Implementar repositórios",
                  "descricao": "Online primeiro",
                  "prioridade": "ALTA",
                  "coluna": "A_FAZER",
                  "dataLimite": "2026-12-31",
                  "criadoEm": "2026-12-10T09:10:00Z",
                  "atualizadoEm": "2026-12-10T09:10:00Z"
                }
                """,
            )
        }
        server.createContext("/api/tasks/99/coluna") { exchange ->
            exchange.sendJson(
                200,
                """
                {
                  "id": 99,
                  "boardId": 5,
                  "titulo": "Implementar repositórios",
                  "descricao": "Online primeiro",
                  "prioridade": "ALTA",
                  "coluna": "EM_CURSO",
                  "dataLimite": "2026-12-31",
                  "criadoEm": "2026-12-10T09:10:00Z",
                  "atualizadoEm": "2026-12-10T09:20:00Z"
                }
                """,
            )
        }
        server.createContext("/api/tasks/99") { exchange ->
            when (exchange.requestMethod) {
                "PUT" -> exchange.sendJson(
                    200,
                    """
                    {
                      "id": 99,
                      "boardId": 5,
                      "titulo": "Implementar repositórios (revisto)",
                      "descricao": "Online primeiro",
                      "prioridade": "MEDIA",
                      "coluna": "CONCLUIDO",
                      "dataLimite": "2026-12-31",
                      "criadoEm": "2026-12-10T09:10:00Z",
                      "atualizadoEm": "2026-12-10T09:30:00Z"
                    }
                    """,
                )
                "DELETE" -> {
                    exchange.sendResponseHeaders(204, -1)
                    exchange.close()
                }
            }
        }
        server.start()

        val network = createNetwork(baseUrl)
        val boardRepo = BoardRepository(network.boardApi, boardDao, network.json)
        val taskRepo = TaskRepository(network.taskApi, taskDao, network.json)

        // Erro 409 não escreve nada no Room e devolve o erro de campo em português.
        val conflict = boardRepo.createBoard("Repetido")
        assertTrue(conflict is RepositoryResult.Error)
        assertEquals("Já existe um board com esse nome.", (conflict as RepositoryResult.Error).fieldErrors["nome"])
        assertTrue(boardRepo.observeBoards().first().isEmpty())

        // Criar e renomear board.
        val createdBoard = boardRepo.createBoard("  Faculdade ")
        assertTrue(createdBoard is RepositoryResult.Success)
        assertEquals("Faculdade", boardRepo.observeBoard(5L).first()?.name)

        assertTrue(boardRepo.renameBoard(5L, "IPT DAM") is RepositoryResult.Success)
        assertEquals("IPT DAM", boardRepo.observeBoard(5L).first()?.name)

        // Criar, mover, editar e apagar tarefa.
        val createdTask = taskRepo.createTask(
            boardId = 5L,
            title = "Implementar repositórios",
            description = "Online primeiro",
            priority = Priority.ALTA,
            column = KanbanColumn.A_FAZER,
            dueDate = LocalDate.of(2026, 12, 31),
        )
        assertTrue(createdTask is RepositoryResult.Success)
        assertEquals(KanbanColumn.A_FAZER, taskRepo.observeTask(99L).first()?.kanbanColumn)

        assertTrue(taskRepo.moveTask(99L, KanbanColumn.EM_CURSO) is RepositoryResult.Success)
        assertEquals(KanbanColumn.EM_CURSO, taskRepo.observeTask(99L).first()?.kanbanColumn)

        assertTrue(
            taskRepo.updateTask(
                taskId = 99L,
                title = "Implementar repositórios (revisto)",
                description = "Online primeiro",
                priority = Priority.MEDIA,
                column = KanbanColumn.CONCLUIDO,
                dueDate = LocalDate.of(2026, 12, 31),
            ) is RepositoryResult.Success,
        )
        assertEquals(KanbanColumn.CONCLUIDO, taskRepo.observeTask(99L).first()?.kanbanColumn)

        assertTrue(taskRepo.deleteTask(99L) is RepositoryResult.Success)
        assertTrue(taskRepo.observeTasks(5L).first().isEmpty())

        assertTrue(boardRepo.deleteBoard(5L) is RepositoryResult.Success)
        assertTrue(boardRepo.observeBoards().first().isEmpty())
    }

    private fun createNetwork(url: String) = FlowTaskNetwork(
        baseUrl = url,
        tokenProvider = InMemoryAuthTokenProvider(initialAccessToken = "jwt-test"),
        enableDebugLogging = false,
        timeoutSeconds = 2L,
    )

    private fun HttpExchange.sendJson(status: Int, body: String) {
        val bytes = body.trimIndent().toByteArray(StandardCharsets.UTF_8)
        responseHeaders.add("Content-Type", "application/json; charset=UTF-8")
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
        close()
    }

    private class FakeBoardDao(
        private val taskDao: FakeTaskDao,
    ) : BoardDao {
        private val items = MutableStateFlow<List<BoardEntity>>(emptyList())

        override fun observeAll(): Flow<List<BoardEntity>> = items

        override fun observeAllWithTaskCounts(): Flow<List<BoardWithTaskCount>> = items.map { boards ->
            val tasks = taskDao.snapshot()
            boards.map { board ->
                BoardWithTaskCount(board = board, taskCount = tasks.count { it.boardId == board.id })
            }
        }

        override fun observeById(id: Long): Flow<BoardEntity?> = items.map { list -> list.find { it.id == id } }

        override suspend fun upsert(board: BoardEntity) {
            items.value = (items.value.filterNot { it.id == board.id } + board)
                .sortedWith(compareBy<BoardEntity> { it.createdAt }.thenBy { it.id })
        }

        override suspend fun upsertAll(boards: List<BoardEntity>) {
            val map = items.value.associateBy { it.id }.toMutableMap()
            boards.forEach { map[it.id] = it }
            items.value = map.values.sortedWith(compareBy<BoardEntity> { it.createdAt }.thenBy { it.id })
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
            taskDao.deleteByBoardId(id)
        }

        override suspend fun deleteNotIn(keepIds: List<Long>) {
            val removed = items.value.filterNot { it.id in keepIds }.map { it.id }
            items.value = items.value.filter { it.id in keepIds }
            removed.forEach { taskDao.deleteByBoardId(it) }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
            taskDao.deleteAll()
        }
    }

    private class FakeTaskDao : TaskDao {
        private val items = MutableStateFlow<List<TaskEntity>>(emptyList())

        fun snapshot(): List<TaskEntity> = items.value

        override fun observeByBoardId(boardId: Long): Flow<List<TaskEntity>> =
            items.map { list -> list.filter { it.boardId == boardId } }

        override fun observeById(id: Long): Flow<TaskEntity?> = items.map { list -> list.find { it.id == id } }

        override suspend fun upsert(task: TaskEntity) {
            items.value = (items.value.filterNot { it.id == task.id } + task)
                .sortedWith(compareBy<TaskEntity> { it.createdAt }.thenBy { it.id })
        }

        override suspend fun upsertAll(tasks: List<TaskEntity>) {
            val map = items.value.associateBy { it.id }.toMutableMap()
            tasks.forEach { map[it.id] = it }
            items.value = map.values.sortedWith(compareBy<TaskEntity> { it.createdAt }.thenBy { it.id })
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun deleteByBoardIdNotIn(boardId: Long, keepIds: List<Long>) {
            items.value = items.value.filterNot { it.boardId == boardId && it.id !in keepIds }
        }

        override suspend fun deleteByBoardId(boardId: Long) {
            items.value = items.value.filterNot { it.boardId == boardId }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }
}
