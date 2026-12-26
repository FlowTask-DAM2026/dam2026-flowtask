package pt.uptomar.dam2026.flowtask.backend.config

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
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import pt.uptomar.dam2026.flowtask.backend.TestcontainersConfiguration
import pt.uptomar.dam2026.flowtask.backend.auth.AuthResponse
import pt.uptomar.dam2026.flowtask.backend.board.BoardResponse
import tools.jackson.databind.ObjectMapper

/**
 * Issue 2.2 (#17): controlo de acesso ponta-a-ponta com JWT real emitido por `/api/auth/registo`
 * validado pelo OAuth2 Resource Server contra PostgreSQL real (ADR-0007).
 */
@SpringBootTest(properties = ["JWT_SECRET=segredo-de-teste-com-pelo-menos-32-bytes-hs256"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class SecurityAccessControlTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val jdbc: JdbcTemplate,
) {

    @AfterEach
    fun cleanDatabase() {
        jdbc.update("delete from users")
    }

    @Test
    fun `request without token or with tampered token returns 401 in uniform Portuguese ApiError format`() {
        mockMvc.get("/api/boards").andExpect {
            status { isUnauthorized() }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_JSON) }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
            jsonPath("$.mensagem") { isNotEmpty() }
            jsonPath("$.campos") { isMap() }
        }

        mockMvc.get("/api/boards") {
            header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.assinatura")
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }

    @Test
    fun `real JWT grants access to own boards and returns 404 when accessing another user's board`() {
        val ana = registerUser("ana.sec@example.pt")
        val rui = registerUser("rui.sec@example.pt")

        val createdBoardJson = mockMvc.post("/api/boards") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${rui.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "nome": "Privado do Rui" }"""
        }.andExpect {
            status { isCreated() }
        }.andReturn().response.contentAsString
        val ruiBoard = objectMapper.readValue(createdBoardJson, BoardResponse::class.java)

        // Ana vê apenas o seu board inicial "Pessoal".
        mockMvc.get("/api/boards") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${ana.accessToken}")
        }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].nome") { value("Pessoal") }
        }

        // Ana tenta aceder, renomear ou apagar o board do Rui -> 404 NAO_ENCONTRADO.
        mockMvc.get("/api/boards/${ruiBoard.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${ana.accessToken}")
        }.andExpect {
            status { isNotFound() }
            jsonPath("$.codigo") { value("NAO_ENCONTRADO") }
        }

        mockMvc.put("/api/boards/${ruiBoard.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${ana.accessToken}")
            contentType = MediaType.APPLICATION_JSON
            content = """{ "nome": "Alterado" }"""
        }.andExpect {
            status { isNotFound() }
            jsonPath("$.codigo") { value("NAO_ENCONTRADO") }
        }

        mockMvc.delete("/api/boards/${ruiBoard.id}") {
            header(HttpHeaders.AUTHORIZATION, "Bearer ${ana.accessToken}")
        }.andExpect {
            status { isNotFound() }
            jsonPath("$.codigo") { value("NAO_ENCONTRADO") }
        }
    }

    private fun registerUser(email: String): AuthResponse {
        val json = mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "$email", "password": "password123" }"""
        }.andExpect {
            status { isCreated() }
        }.andReturn().response.contentAsString
        return objectMapper.readValue(json, AuthResponse::class.java)
    }
}
