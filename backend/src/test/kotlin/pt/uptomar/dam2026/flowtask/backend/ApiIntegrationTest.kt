package pt.uptomar.dam2026.flowtask.backend

import java.time.LocalDate
import kotlin.test.assertEquals
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import pt.uptomar.dam2026.flowtask.backend.auth.AuthResponse
import pt.uptomar.dam2026.flowtask.backend.board.BoardResponse
import pt.uptomar.dam2026.flowtask.backend.event.EventResponse
import pt.uptomar.dam2026.flowtask.backend.task.TaskResponse
import tools.jackson.databind.ObjectMapper

/**
 * Issue 2.3 (#15): testes de integração de ponta a ponta da API REST (boards, tarefas e eventos)
 * contra PostgreSQL real usando tokens JWT reais emitidos por `/api/auth/registo`, `/api/auth/login`
 * e `/api/auth/refresh`.
 *
 * Cobre explicitamente os três pilares pedidos pela issue:
 * - pedidos sem autenticação ou com token inválido devolvem `401 NAO_AUTENTICADO`;
 * - dados inválidos devolvem `400 DADOS_INVALIDOS` com erros por campo em português;
 * - recursos de outro utilizador devolvem `404 NAO_ENCONTRADO` sem revelar existência nem alterar dados.
 */
@SpringBootTest(
    properties = [
        "JWT_SECRET=segredo-de-integracao-com-pelo-menos-32-bytes-hs256",
    ],
)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class ApiIntegrationTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val jdbc: JdbcTemplate,
) {

    @AfterEach
    fun cleanDatabase() {
        jdbc.update("delete from users")
    }

    @Test
    fun `unauthenticated or invalid-token requests to boards, tasks and events return 401`() {
        mockMvc.get("/api/boards").andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
        mockMvc.post("/api/boards") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "nome": "Faculdade" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
        mockMvc.get("/api/boards/1/tasks").andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
        mockMvc.patch("/api/tasks/1/coluna") {
            header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.aqui")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "coluna": "CONCLUIDO" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
        mockMvc.get("/api/events?de=2026-12-01&ate=2026-12-31").andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
        mockMvc.post("/api/events") {
            header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.aqui")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "titulo": "Aula", "data": "2026-12-20", "horaInicio": "10:00" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }

    @Test
    fun `invalid payloads for boards, tasks and events return 400 DADOS_INVALIDOS with field errors`() {
        val auth = registerAndGetTokens("validacao@example.pt")
        val board = createBoard(auth.accessToken, "Faculdade")
        val yesterday = LocalDate.now().minusDays(1)

        // Board sem nome.
        mockMvc.post("/api/boards") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${auth.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "nome": "   " }"""
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("DADOS_INVALIDOS") }
            jsonPath("$.campos.nome") { isNotEmpty() }
        }

        // Tarefa sem título.
        mockMvc.post("/api/boards/${board.id}/tasks") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${auth.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "titulo": "   " }"""
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("DADOS_INVALIDOS") }
            jsonPath("$.campos.titulo") { isNotEmpty() }
        }

        // Tarefa nova com data limite no passado.
        mockMvc.post("/api/boards/${board.id}/tasks") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${auth.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "titulo": "Entregar ficha", "dataLimite": "$yesterday" }"""
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("DADOS_INVALIDOS") }
            jsonPath("$.campos.dataLimite") { isNotEmpty() }
        }

        // Evento com hora de fim anterior à hora de início.
        mockMvc.post("/api/events") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${auth.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "titulo": "Reunião", "data": "2026-12-20", "horaInicio": "15:00", "horaFim": "14:00" }"""
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("DADOS_INVALIDOS") }
            jsonPath("$.campos.horaFim") { isNotEmpty() }
        }

        // Listagem de eventos com intervalo invertido (ate < de).
        mockMvc.get("/api/events?de=2026-12-20&ate=2026-12-10") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${auth.accessToken}")
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("DADOS_INVALIDOS") }
        }
    }

    @Test
    fun `user cannot access or modify another user's boards, tasks or events using real JWT`() {
        val ana = registerAndGetTokens("ana.isolamento@example.pt")
        val rui = registerAndGetTokens("rui.isolamento@example.pt")

        val anaBoard = createBoard(ana.accessToken, "Projeto DAM")
        val anaTask = createTask(ana.accessToken, anaBoard.id, "Preparar defesa")
        val anaEvent = createEvent(ana.accessToken, "Reunião com orientador", "2026-12-22", "14:00", "15:00")

        // Rui não vê o board, a tarefa nem o evento da Ana e recebe sempre 404.
        mockMvc.get("/api/boards/${anaBoard.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
        }.andExpect {
            status { isNotFound() }
            jsonPath("$.codigo") { value("NAO_ENCONTRADO") }
        }
        mockMvc.put("/api/boards/${anaBoard.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "nome": "Roubado" }"""
        }.andExpect { status { isNotFound() } }
        mockMvc.delete("/api/boards/${anaBoard.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
        }.andExpect { status { isNotFound() } }

        mockMvc.get("/api/boards/${anaBoard.id}/tasks") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
        }.andExpect { status { isNotFound() } }
        mockMvc.post("/api/boards/${anaBoard.id}/tasks") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "titulo": "Intrusa" }"""
        }.andExpect { status { isNotFound() } }
        mockMvc.get("/api/tasks/${anaTask.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
        }.andExpect { status { isNotFound() } }
        mockMvc.put("/api/tasks/${anaTask.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "titulo": "Alterada" }"""
        }.andExpect { status { isNotFound() } }
        mockMvc.patch("/api/tasks/${anaTask.id}/coluna") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "coluna": "CONCLUIDO" }"""
        }.andExpect { status { isNotFound() } }
        mockMvc.delete("/api/tasks/${anaTask.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
        }.andExpect { status { isNotFound() } }

        mockMvc.get("/api/events/${anaEvent.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
        }.andExpect { status { isNotFound() } }
        mockMvc.put("/api/events/${anaEvent.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "titulo": "Alterado", "data": "2026-12-22", "horaInicio": "14:00" }"""
        }.andExpect { status { isNotFound() } }
        mockMvc.delete("/api/events/${anaEvent.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
        }.andExpect { status { isNotFound() } }

        // Listagens do Rui não incluem dados da Ana (só o seu board "Pessoal" e 0 eventos).
        mockMvc.get("/api/boards") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
        }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].nome") { value("Pessoal") }
        }
        mockMvc.get("/api/events?de=2026-12-01&ate=2026-12-31") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
        }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(0) }
        }

        // Os dados da Ana permaneceram intactos.
        mockMvc.get("/api/tasks/${anaTask.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${ana.accessToken}")
        }.andExpect {
            status { isOk() }
            jsonPath("$.titulo") { value("Preparar defesa") }
        }
    }

    @Test
    fun `full authenticated workflow across boards, tasks, events and token refresh succeeds`() {
        val initialAuth = registerAndGetTokens("fluxo.completo@example.pt")

        // Renova o access token via refresh token e usa o novo token nos pedidos seguintes.
        val refreshedJson = mockMvc.post("/api/auth/refresh") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "refreshToken": "${initialAuth.refreshToken}" }"""
        }.andExpect {
            status { isOk() }
        }.andReturn().response.contentAsString
        val refreshed = objectMapper.readValue(refreshedJson, AuthResponse::class.java)
        val token = refreshed.accessToken

        val board = createBoard(token, "Trabalho")
        val task = createTask(token, board.id, "Rever PRs da Fase 2")
        val event = createEvent(token, "Entrega intermédia", "2026-12-28", "10:00", "11:00")

        // Mover tarefa para CONCLUIDO e confirmar.
        mockMvc.patch("/api/tasks/${task.id}/coluna") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "coluna": "CONCLUIDO" }"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.coluna") { value("CONCLUIDO") }
        }

        // Confirmar listagem de eventos no intervalo.
        mockMvc.get("/api/events?de=2026-12-01&ate=2026-12-31") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].id") { value(event.id) }
            jsonPath("$[0].titulo") { value("Entrega intermédia") }
        }

        // Apagar tarefa, evento e board.
        mockMvc.delete("/api/tasks/${task.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { status { isNoContent() } }
        mockMvc.delete("/api/events/${event.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { status { isNoContent() } }
        mockMvc.delete("/api/boards/${board.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect { status { isNoContent() } }

        // Sobra apenas o board inicial "Pessoal".
        val remainingBoards = mockMvc.get("/api/boards") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        }.andExpect {
            status { isOk() }
        }.andReturn().response.contentAsString
        val boards = objectMapper.readValue(remainingBoards, Array<BoardResponse>::class.java)
        assertEquals(listOf("Pessoal"), boards.map { it.nome })
    }

    private fun registerAndGetTokens(email: String): AuthResponse {
        val json = mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "$email", "password": "password123" }"""
        }.andExpect {
            status { isCreated() }
        }.andReturn().response.contentAsString
        return objectMapper.readValue(json, AuthResponse::class.java)
    }

    private fun createBoard(accessToken: String, name: String): BoardResponse {
        val json = mockMvc.post("/api/boards") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "nome": "$name" }"""
        }.andExpect {
            status { isCreated() }
        }.andReturn().response.contentAsString
        return objectMapper.readValue(json, BoardResponse::class.java)
    }

    private fun createTask(accessToken: String, boardId: Long, title: String): TaskResponse {
        val json = mockMvc.post("/api/boards/$boardId/tasks") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "titulo": "$title", "prioridade": "ALTA" }"""
        }.andExpect {
            status { isCreated() }
        }.andReturn().response.contentAsString
        return objectMapper.readValue(json, TaskResponse::class.java)
    }

    private fun createEvent(
        accessToken: String,
        title: String,
        date: String,
        start: String,
        end: String,
    ): EventResponse {
        val json = mockMvc.post("/api/events") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "titulo": "$title", "data": "$date", "horaInicio": "$start", "horaFim": "$end" }"""
        }.andExpect {
            status { isCreated() }
        }.andReturn().response.contentAsString
        return objectMapper.readValue(json, EventResponse::class.java)
    }
}
