package pt.uptomar.dam2026.flowtask.backend.board

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.hamcrest.Matchers.endsWith
import org.hamcrest.Matchers.startsWith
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
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import pt.uptomar.dam2026.flowtask.backend.TestcontainersConfiguration
import pt.uptomar.dam2026.flowtask.backend.task.Task
import pt.uptomar.dam2026.flowtask.backend.task.TaskRepository
import pt.uptomar.dam2026.flowtask.backend.user.User
import pt.uptomar.dam2026.flowtask.backend.user.UserRepository

/**
 * Issue 1.4: API REST de boards. Todos os endpoints só veem os boards do próprio utilizador.
 *
 * Corre contra PostgreSQL real e sem transação à volta do teste, para os pedidos se comportarem
 * como em produção; os dados são apagados depois de cada teste. O utilizador autenticado é
 * simulado com um JWT cujo `sub` é o id do utilizador, como os tokens da fase 2.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class BoardApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val users: UserRepository,
    @Autowired private val boards: BoardRepository,
    @Autowired private val tasks: TaskRepository,
    @Autowired private val jdbc: JdbcTemplate,
) {

    private var ana = 0L
    private var rui = 0L

    @BeforeEach
    fun createUsers() {
        ana = users.save(User("ana.boards@example.pt")).id!!
        rui = users.save(User("rui.boards@example.pt")).id!!
    }

    @AfterEach
    fun deleteData() {
        // Apagar os utilizadores apaga em cascata os boards e as tarefas.
        jdbc.update("delete from users")
    }

    // --- Só os boards do próprio utilizador (critério de aceitação) ---

    @Test
    fun `listing returns only the boards of the authenticated user, in creation order`() {
        createBoard(ana, "Pessoal")
        createBoard(ana, "Escola")
        createBoard(rui, "Trabalho")

        mockMvc.get("/api/boards") { with(asUser(ana)) }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(2) }
            jsonPath("$[0].nome") { value("Pessoal") }
            jsonPath("$[1].nome") { value("Escola") }
        }
    }

    @Test
    fun `a user cannot read, rename or delete another user's board`() {
        val ruiBoard = createBoard(rui, "Trabalho")

        mockMvc.get("/api/boards/$ruiBoard") { with(asUser(ana)) }.andExpectBoardNotFound()
        mockMvc.put("/api/boards/$ruiBoard") { with(asUser(ana)); jsonBody("""{ "nome": "Meu" }""") }
            .andExpectBoardNotFound()
        mockMvc.delete("/api/boards/$ruiBoard") { with(asUser(ana)) }.andExpectBoardNotFound()

        assertEquals("Trabalho", boards.findById(ruiBoard).orElseThrow().name)
    }

    @Test
    fun `a board that does not exist returns 404`() {
        mockMvc.get("/api/boards/999999") { with(asUser(ana)) }.andExpectBoardNotFound()
    }

    @Test
    fun `requests without authentication are refused`() {
        mockMvc.get("/api/boards").andExpect { status { isUnauthorized() } }
        mockMvc.post("/api/boards") { jsonBody("""{ "nome": "Escola" }""") }.andExpect { status { isUnauthorized() } }
    }

    // --- Criar ---

    @Test
    fun `creating a board returns 201 with the board and its location`() {
        mockMvc.post("/api/boards") { with(asUser(ana)); jsonBody("""{ "nome": "Escola" }""") }.andExpect {
            status { isCreated() }
            header { string("Location", endsWith("/api/boards/" + boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(ana).single().id)) }
            jsonPath("$.id") { isNumber() }
            jsonPath("$.nome") { value("Escola") }
            jsonPath("$.criadoEm") { isString() }
            jsonPath("$.atualizadoEm") { isString() }
            // A resposta não expõe o dono nem outros dados internos.
            jsonPath("$.owner") { doesNotExist() }
        }
    }

    @Test
    fun `behind the hosting proxy the location uses the public https address`() {
        mockMvc.post("/api/boards") {
            with(asUser(ana))
            header("X-Forwarded-Proto", "https")
            header("X-Forwarded-Host", "flowtask.example")
            jsonBody("""{ "nome": "Escola" }""")
        }.andExpect {
            status { isCreated() }
            header { string("Location", startsWith("https://flowtask.example/api/boards/")) }
        }
    }

    @Test
    fun `the board name is saved without surrounding spaces`() {
        mockMvc.post("/api/boards") { with(asUser(ana)); jsonBody("""{ "nome": "  Escola  " }""") }.andExpect {
            status { isCreated() }
            jsonPath("$.nome") { value("Escola") }
        }
    }

    @Test
    fun `creating a board with a repeated name returns 409, ignoring case`() {
        createBoard(ana, "Escola")

        mockMvc.post("/api/boards") { with(asUser(ana)); jsonBody("""{ "nome": "escola" }""") }.andExpect {
            status { isConflict() }
            jsonPath("$.codigo") { value("CONFLITO") }
            jsonPath("$.mensagem") { value("Já existe um board com este nome.") }
        }
    }

    @Test
    fun `another user can create a board with the same name`() {
        createBoard(rui, "Escola")

        mockMvc.post("/api/boards") { with(asUser(ana)); jsonBody("""{ "nome": "Escola" }""") }.andExpect {
            status { isCreated() }
        }
    }

    @Test
    fun `creating a board without a name returns 400 with the field message`() {
        mockMvc.post("/api/boards") { with(asUser(ana)); jsonBody("""{ "nome": "   " }""") }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.campos.nome") { value("O nome do board é obrigatório.") }
        }
        mockMvc.post("/api/boards") { with(asUser(ana)); jsonBody("{}") }.andExpect {
            status { isBadRequest() }
            jsonPath("$.campos.nome") { value("O nome do board é obrigatório.") }
        }
    }

    @Test
    fun `a board name longer than 50 characters returns 400`() {
        mockMvc.post("/api/boards") { with(asUser(ana)); jsonBody("""{ "nome": "${"a".repeat(51)}" }""") }.andExpect {
            status { isBadRequest() }
            jsonPath("$.campos.nome") { value("O nome do board tem no máximo 50 caracteres.") }
        }
    }

    // --- Ler ---

    @Test
    fun `reading a board returns it`() {
        val id = createBoard(ana, "Escola")

        mockMvc.get("/api/boards/$id") { with(asUser(ana)) }.andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id) }
            jsonPath("$.nome") { value("Escola") }
        }
    }

    // --- Renomear ---

    @Test
    fun `renaming a board returns it with the new name`() {
        val id = createBoard(ana, "Escola")

        mockMvc.put("/api/boards/$id") { with(asUser(ana)); jsonBody("""{ "nome": "Universidade" }""") }.andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id) }
            jsonPath("$.nome") { value("Universidade") }
        }
        assertEquals("Universidade", boards.findById(id).orElseThrow().name)
    }

    @Test
    fun `renaming a board to the name of another of the user's boards returns 409`() {
        createBoard(ana, "Pessoal")
        val id = createBoard(ana, "Escola")

        mockMvc.put("/api/boards/$id") { with(asUser(ana)); jsonBody("""{ "nome": "PESSOAL" }""") }.andExpect {
            status { isConflict() }
            jsonPath("$.mensagem") { value("Já existe um board com este nome.") }
        }
    }

    @Test
    fun `renaming a board to a different case of its own name is allowed`() {
        val id = createBoard(ana, "escola")

        mockMvc.put("/api/boards/$id") { with(asUser(ana)); jsonBody("""{ "nome": "Escola" }""") }.andExpect {
            status { isOk() }
            jsonPath("$.nome") { value("Escola") }
        }
    }

    @Test
    fun `renaming with an invalid name returns 400`() {
        val id = createBoard(ana, "Escola")

        mockMvc.put("/api/boards/$id") { with(asUser(ana)); jsonBody("""{ "nome": "" }""") }.andExpect {
            status { isBadRequest() }
            jsonPath("$.campos.nome") { value("O nome do board é obrigatório.") }
        }
    }

    // --- Apagar ---

    @Test
    fun `deleting a board returns 204 and deletes its tasks`() {
        val id = createBoard(ana, "Escola")
        val board = boards.findById(id).orElseThrow()
        tasks.save(Task(board, title = "Estudar para o exame"))
        tasks.save(Task(board, title = "Entregar o relatório"))

        mockMvc.delete("/api/boards/$id") { with(asUser(ana)) }.andExpect {
            status { isNoContent() }
        }

        assertTrue(boards.findById(id).isEmpty)
        assertEquals(0, jdbc.queryForObject("select count(*) from tasks where board_id = ?", Int::class.java, id))
    }

    // --- Ajudas ---

    /** JWT simulado do utilizador [userId], como o que a fase 2 vai emitir (`sub` = id). */
    private fun asUser(userId: Long) = jwt().jwt { it.subject(userId.toString()) }

    private fun org.springframework.test.web.servlet.MockHttpServletRequestDsl.jsonBody(json: String) {
        contentType = MediaType.APPLICATION_JSON
        content = json
    }

    /** Cria um board pela API, como o utilizador [userId], e devolve o id. */
    private fun createBoard(userId: Long, name: String): Long {
        mockMvc.post("/api/boards") { with(asUser(userId)); jsonBody("""{ "nome": "$name" }""") }
            .andExpect { status { isCreated() } }
        return boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(userId).single { it.name == name }.id!!
    }

    private fun ResultActionsDsl.andExpectBoardNotFound() = andExpect {
        status { isNotFound() }
        jsonPath("$.codigo") { value("NAO_ENCONTRADO") }
        jsonPath("$.mensagem") { value("Board não encontrado.") }
    }
}
