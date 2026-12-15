package pt.uptomar.dam2026.flowtask.backend.task

import java.time.Clock
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.hamcrest.Matchers.endsWith
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.web.servlet.MockHttpServletRequestDsl
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import pt.uptomar.dam2026.flowtask.backend.TestcontainersConfiguration
import pt.uptomar.dam2026.flowtask.backend.board.Board
import pt.uptomar.dam2026.flowtask.backend.board.BoardRepository
import pt.uptomar.dam2026.flowtask.backend.user.User
import pt.uptomar.dam2026.flowtask.backend.user.UserRepository

/**
 * Issue 1.5: API REST de tarefas. Não é possível criar ou ver tarefas num board de outro
 * utilizador.
 *
 * Corre contra PostgreSQL real e sem transação à volta do teste, como o `BoardApiTest`; os dados
 * são apagados depois de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class TaskApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val users: UserRepository,
    @Autowired private val boards: BoardRepository,
    @Autowired private val tasks: TaskRepository,
    @Autowired private val jdbc: JdbcTemplate,
    @Autowired private val clock: Clock,
) {

    private var ana = 0L
    private var rui = 0L
    private lateinit var anaBoard: Board
    private lateinit var ruiBoard: Board

    @BeforeEach
    fun createUsersAndBoards() {
        val anaUser = users.save(User("ana.tasks@example.pt"))
        val ruiUser = users.save(User("rui.tasks@example.pt"))
        ana = anaUser.id!!
        rui = ruiUser.id!!
        anaBoard = boards.save(Board(anaUser, "Escola"))
        ruiBoard = boards.save(Board(ruiUser, "Trabalho"))
    }

    @AfterEach
    fun deleteData() {
        // Apagar os utilizadores apaga em cascata os boards e as tarefas.
        jdbc.update("delete from users")
    }

    // --- Só as tarefas do próprio utilizador (critério de aceitação) ---

    @Test
    fun `a user cannot list or create tasks in another user's board`() {
        tasks.save(Task(ruiBoard, title = "Preparar reunião"))

        mockMvc.get("/api/boards/${ruiBoard.id}/tasks") { with(asUser(ana)) }
            .andExpectNotFound("Board não encontrado.")
        mockMvc.post("/api/boards/${ruiBoard.id}/tasks") { with(asUser(ana)); jsonBody("""{ "titulo": "Intrusa" }""") }
            .andExpectNotFound("Board não encontrado.")

        assertEquals(listOf("Preparar reunião"), tasks.findAll().map { it.title })
    }

    @Test
    fun `a user cannot read, edit, move or delete another user's task`() {
        val task = tasks.save(Task(ruiBoard, title = "Preparar reunião")).id!!

        mockMvc.get("/api/tasks/$task") { with(asUser(ana)) }.andExpectNotFound("Tarefa não encontrada.")
        mockMvc.put("/api/tasks/$task") { with(asUser(ana)); jsonBody("""{ "titulo": "Minha" }""") }
            .andExpectNotFound("Tarefa não encontrada.")
        mockMvc.patch("/api/tasks/$task/coluna") { with(asUser(ana)); jsonBody("""{ "coluna": "CONCLUIDO" }""") }
            .andExpectNotFound("Tarefa não encontrada.")
        mockMvc.delete("/api/tasks/$task") { with(asUser(ana)) }.andExpectNotFound("Tarefa não encontrada.")

        val unchanged = tasks.findById(task).orElseThrow()
        assertEquals("Preparar reunião", unchanged.title)
        assertEquals(KanbanColumn.A_FAZER, unchanged.kanbanColumn)
    }

    @Test
    fun `a board or task that does not exist returns 404`() {
        mockMvc.get("/api/boards/999999/tasks") { with(asUser(ana)) }.andExpectNotFound("Board não encontrado.")
        mockMvc.get("/api/tasks/999999") { with(asUser(ana)) }.andExpectNotFound("Tarefa não encontrada.")
    }

    @Test
    fun `requests without authentication are refused`() {
        mockMvc.get("/api/boards/${anaBoard.id}/tasks").andExpect { status { isUnauthorized() } }
        mockMvc.get("/api/tasks/1").andExpect { status { isUnauthorized() } }
    }

    // --- Listar e ler ---

    @Test
    fun `listing returns only the tasks of that board, in creation order`() {
        val other = boards.save(Board(users.findById(ana).orElseThrow(), "Pessoal"))
        tasks.save(Task(anaBoard, title = "Estudar"))
        tasks.save(Task(anaBoard, title = "Entregar relatório"))
        tasks.save(Task(other, title = "Ir às compras"))

        mockMvc.get("/api/boards/${anaBoard.id}/tasks") { with(asUser(ana)) }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(2) }
            jsonPath("$[0].titulo") { value("Estudar") }
            jsonPath("$[1].titulo") { value("Entregar relatório") }
        }
    }

    @Test
    fun `reading a task returns all its data`() {
        val id = tasks.save(
            Task(anaBoard, "Estudar", "Capítulos 1 a 3", Priority.ALTA, KanbanColumn.EM_CURSO, LocalDate.of(2027, 1, 8)),
        ).id!!

        mockMvc.get("/api/tasks/$id") { with(asUser(ana)) }.andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id) }
            jsonPath("$.boardId") { value(anaBoard.id) }
            jsonPath("$.titulo") { value("Estudar") }
            jsonPath("$.descricao") { value("Capítulos 1 a 3") }
            jsonPath("$.prioridade") { value("ALTA") }
            jsonPath("$.coluna") { value("EM_CURSO") }
            jsonPath("$.dataLimite") { value("2027-01-08") }
        }
    }

    // --- Criar ---

    @Test
    fun `creating a task with only a title uses medium priority and the to-do column`() {
        createTask("""{ "titulo": "  Estudar  " }""").andExpect {
            status { isCreated() }
            header { string("Location", endsWith("/api/tasks/${tasks.findAll().single().id}")) }
            jsonPath("$.boardId") { value(anaBoard.id) }
            jsonPath("$.titulo") { value("Estudar") }
            jsonPath("$.descricao") { value(null) }
            jsonPath("$.prioridade") { value("MEDIA") }
            jsonPath("$.coluna") { value("A_FAZER") }
            jsonPath("$.dataLimite") { value(null) }
            jsonPath("$.criadoEm") { isString() }
        }
    }

    @Test
    fun `creating a task keeps the priority, column, description and due date of the request`() {
        val today = today()
        createTask(
            """{ "titulo": "Estudar", "descricao": "Capítulo 1", "prioridade": "ALTA", "coluna": "EM_CURSO", "dataLimite": "$today" }""",
        ).andExpect {
            status { isCreated() }
            jsonPath("$.descricao") { value("Capítulo 1") }
            jsonPath("$.prioridade") { value("ALTA") }
            jsonPath("$.coluna") { value("EM_CURSO") }
            // Hoje ainda não é passado.
            jsonPath("$.dataLimite") { value(today.toString()) }
        }
    }

    @Test
    fun `creating a task with a due date in the past returns 400 on that field`() {
        createTask("""{ "titulo": "Estudar", "dataLimite": "${today().minusDays(1)}" }""").andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.mensagem") { value("Alguns campos não são válidos.") }
            jsonPath("$.campos.dataLimite") { value("A data limite não pode estar no passado.") }
        }
        assertEquals(0, tasks.count())
    }

    @Test
    fun `creating a task without a title or with texts that are too long returns 400`() {
        createTask("""{ "titulo": "  ", "descricao": "${"d".repeat(1001)}" }""").andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.campos.titulo") { value("O título é obrigatório.") }
            jsonPath("$.campos.descricao") { value("A descrição tem no máximo 1000 caracteres.") }
        }
        createTask("""{ "titulo": "${"t".repeat(101)}" }""").andExpect {
            status { isBadRequest() }
            jsonPath("$.campos.titulo") { value("O título tem no máximo 100 caracteres.") }
        }
    }

    @Test
    fun `an unknown priority returns 400`() {
        createTask("""{ "titulo": "Estudar", "prioridade": "URGENTE" }""").andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("PEDIDO_INVALIDO") }
        }
    }

    // --- Editar ---

    @Test
    fun `editing a task replaces its data`() {
        val id = tasks.save(Task(anaBoard, "Estudar", "Capítulo 1", dueDate = LocalDate.of(2027, 1, 8))).id!!

        mockMvc.put("/api/tasks/$id") {
            with(asUser(ana))
            jsonBody("""{ "titulo": "Rever", "descricao": " ", "prioridade": "BAIXA", "coluna": "CONCLUIDO" }""")
        }.andExpect {
            status { isOk() }
            jsonPath("$.titulo") { value("Rever") }
            // Uma descrição em branco e uma data em falta limpam os valores anteriores.
            jsonPath("$.descricao") { value(null) }
            jsonPath("$.dataLimite") { value(null) }
            jsonPath("$.prioridade") { value("BAIXA") }
            jsonPath("$.coluna") { value("CONCLUIDO") }
        }
    }

    @Test
    fun `editing without priority or column keeps the current ones`() {
        val id = tasks.save(Task(anaBoard, "Estudar", priority = Priority.ALTA, kanbanColumn = KanbanColumn.EM_CURSO)).id!!

        mockMvc.put("/api/tasks/$id") { with(asUser(ana)); jsonBody("""{ "titulo": "Rever" }""") }.andExpect {
            status { isOk() }
            jsonPath("$.prioridade") { value("ALTA") }
            jsonPath("$.coluna") { value("EM_CURSO") }
        }
    }

    @Test
    fun `an overdue task can be edited without changing its due date`() {
        val yesterday = today().minusDays(1)
        val id = tasks.save(Task(anaBoard, "Estudar", dueDate = yesterday)).id!!

        mockMvc.put("/api/tasks/$id") {
            with(asUser(ana)); jsonBody("""{ "titulo": "Rever", "dataLimite": "$yesterday" }""")
        }.andExpect {
            status { isOk() }
            jsonPath("$.dataLimite") { value(yesterday.toString()) }
        }
    }

    @Test
    fun `editing without a title returns 400`() {
        val id = tasks.save(Task(anaBoard, "Estudar")).id!!

        mockMvc.put("/api/tasks/$id") { with(asUser(ana)); jsonBody("{}") }.andExpect {
            status { isBadRequest() }
            jsonPath("$.campos.titulo") { value("O título é obrigatório.") }
        }
    }

    // --- Mover ---

    @Test
    fun `moving a task changes only its column`() {
        val id = tasks.save(Task(anaBoard, "Estudar", "Capítulo 1", Priority.ALTA)).id!!

        mockMvc.patch("/api/tasks/$id/coluna") { with(asUser(ana)); jsonBody("""{ "coluna": "EM_CURSO" }""") }.andExpect {
            status { isOk() }
            jsonPath("$.coluna") { value("EM_CURSO") }
            jsonPath("$.titulo") { value("Estudar") }
            jsonPath("$.descricao") { value("Capítulo 1") }
            jsonPath("$.prioridade") { value("ALTA") }
        }
        assertEquals(KanbanColumn.EM_CURSO, tasks.findById(id).orElseThrow().kanbanColumn)
    }

    @Test
    fun `moving a task without a column returns 400`() {
        val id = tasks.save(Task(anaBoard, "Estudar")).id!!

        mockMvc.patch("/api/tasks/$id/coluna") { with(asUser(ana)); jsonBody("{}") }.andExpect {
            status { isBadRequest() }
            jsonPath("$.campos.coluna") { value("A coluna é obrigatória.") }
        }
    }

    // --- Apagar ---

    @Test
    fun `deleting a task returns 204 and keeps its board`() {
        val id = tasks.save(Task(anaBoard, "Estudar")).id!!

        mockMvc.delete("/api/tasks/$id") { with(asUser(ana)) }.andExpect { status { isNoContent() } }

        assertTrue(tasks.findById(id).isEmpty)
        assertTrue(boards.findById(anaBoard.id!!).isPresent)
    }

    // --- Ajudas ---

    /** O dia de hoje para o backend, com o mesmo relógio que o serviço usa. */
    private fun today(): LocalDate = LocalDate.now(clock)

    /** Cria uma tarefa pela API no board da Ana. */
    private fun createTask(json: String): ResultActionsDsl =
        mockMvc.post("/api/boards/${anaBoard.id}/tasks") { with(asUser(ana)); jsonBody(json) }

    /** JWT simulado do utilizador [userId], como o que a fase 2 vai emitir (`sub` = id). */
    private fun asUser(userId: Long) = jwt().jwt { it.subject(userId.toString()) }

    private fun MockHttpServletRequestDsl.jsonBody(json: String) {
        contentType = MediaType.APPLICATION_JSON
        content = json
    }

    private fun ResultActionsDsl.andExpectNotFound(message: String) = andExpect {
        status { isNotFound() }
        jsonPath("$.codigo") { value("NAO_ENCONTRADO") }
        jsonPath("$.mensagem") { value(message) }
    }
}
