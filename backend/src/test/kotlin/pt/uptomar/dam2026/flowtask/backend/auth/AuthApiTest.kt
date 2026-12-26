package pt.uptomar.dam2026.flowtask.backend.auth

import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import pt.uptomar.dam2026.flowtask.backend.TestcontainersConfiguration
import pt.uptomar.dam2026.flowtask.backend.board.BoardRepository
import pt.uptomar.dam2026.flowtask.backend.user.User
import pt.uptomar.dam2026.flowtask.backend.user.UserRepository
import tools.jackson.databind.ObjectMapper

/**
 * Issue 2.1 (#16): registo, login, refresh e logout com email e password contra PostgreSQL real
 * (ADR-0007, ADR-0010).
 */
@SpringBootTest(properties = ["JWT_SECRET=segredo-de-teste-com-pelo-menos-32-bytes-hs256"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class AuthApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val users: UserRepository,
    @Autowired private val boards: BoardRepository,
    @Autowired private val refreshTokens: RefreshTokenRepository,
    @Autowired private val passwordEncoder: PasswordEncoder,
    @Autowired private val jwtTokens: JwtTokenService,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val jdbc: JdbcTemplate,
) {

    @AfterEach
    fun cleanDatabase() {
        jdbc.update("delete from users")
    }

    @Test
    fun `registering creates user with BCrypt hash, creates Pessoal board and issues valid tokens`() {
        val body = mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "  Ana.Martins@Example.pt ", "password": "password123" }"""
        }.andExpect {
            status { isCreated() }
            jsonPath("$.utilizador.email") { value("ana.martins@example.pt") }
            jsonPath("$.expiraEmSegundos") { value(900) }
            jsonPath("$.accessToken") { isNotEmpty() }
            jsonPath("$.refreshToken") { isNotEmpty() }
        }.andReturn().response.contentAsString

        val response = objectMapper.readValue(body, AuthResponse::class.java)
        val savedUser = users.findByEmailIgnoreCase("ana.martins@example.pt")
        assertNotNull(savedUser)
        assertNotEquals("password123", savedUser.passwordHash)
        assertTrue(passwordEncoder.matches("password123", savedUser.passwordHash))

        val userBoards = boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(savedUser.id!!)
        assertEquals(listOf("Pessoal"), userBoards.map { it.name })

        val decodedJwt = jwtTokens.decode(response.accessToken)
        assertEquals(savedUser.id.toString(), decodedJwt.subject)
    }

    @Test
    fun `registering with a duplicate email returns 409 regardless of letter case`() {
        mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "ana@example.pt", "password": "password123" }"""
        }.andExpect {
            status { isCreated() }
        }

        mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "ANA@example.pt", "password": "outrapassword" }"""
        }.andExpect {
            status { isConflict() }
            jsonPath("$.codigo") { value("CONFLITO") }
            jsonPath("$.mensagem") { value("Já existe uma conta com este email.") }
        }
    }

    @Test
    fun `registering with invalid email or short password returns 400 validation errors`() {
        mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "invalido", "password": "curta" }"""
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.campos.email") { isNotEmpty() }
            jsonPath("$.campos.password") { isNotEmpty() }
        }
    }

    @Test
    fun `registering accepts a password with exactly 72 UTF-8 bytes`() {
        // "ã" ocupa 2 bytes em UTF-8.
        register("limite@example.pt", "ã".repeat(36)).andExpect { status { isCreated() } }
    }

    @Test
    fun `registering with a password over 72 bytes returns 400 even with fewer than 72 characters`() {
        listOf("ã".repeat(37), "a".repeat(73)).forEach { password ->
            register("longa@example.pt", password).andExpect {
                status { isBadRequest() }
                jsonPath("$.codigo") { value("VALIDACAO") }
                jsonPath("$.campos.password") {
                    value("A password é demasiado longa: o máximo são 72 caracteres, e os acentos e emojis contam como mais do que um.")
                }
            }
        }
    }

    @Test
    fun `login with a password over 72 bytes returns 401`() {
        register("rui@example.pt", "password123").andExpect { status { isCreated() } }

        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "rui@example.pt", "password": "${"ã".repeat(40)}" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }

    @Test
    fun `login succeeds with valid credentials and returns 401 for wrong password or Google-only account`() {
        mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "rui@example.pt", "password": "password123" }"""
        }.andExpect { status { isCreated() } }

        users.save(User(email = "google.only@example.pt", passwordHash = null))

        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "RUI@example.pt", "password": "password123" }"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.utilizador.email") { value("rui@example.pt") }
            jsonPath("$.accessToken") { isNotEmpty() }
            jsonPath("$.refreshToken") { isNotEmpty() }
        }

        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "rui@example.pt", "password": "errada123" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
            jsonPath("$.mensagem") { value("Email ou password incorretos.") }
        }

        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "google.only@example.pt", "password": "password123" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }

    @Test
    fun `refresh rotates tokens and refreshing with a revoked or logged-out token returns 401`() {
        val registerJson = mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "sessao@example.pt", "password": "password123" }"""
        }.andReturn().response.contentAsString
        val initial = objectMapper.readValue(registerJson, AuthResponse::class.java)

        val refreshJson = mockMvc.post("/api/auth/refresh") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "refreshToken": "${initial.refreshToken}" }"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.accessToken") { isNotEmpty() }
            jsonPath("$.refreshToken") { isNotEmpty() }
        }.andReturn().response.contentAsString
        val rotated = objectMapper.readValue(refreshJson, AuthResponse::class.java)
        assertNotEquals(initial.refreshToken, rotated.refreshToken)

        // O refresh token antigo foi revogado na rotação: voltar a usá-lo tem de dar 401.
        mockMvc.post("/api/auth/refresh") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "refreshToken": "${initial.refreshToken}" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }

        // Logout revoga o refresh token atual: tentar renovar depois do logout também dá 401.
        mockMvc.post("/api/auth/logout") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "refreshToken": "${rotated.refreshToken}" }"""
        }.andExpect {
            status { isNoContent() }
        }

        mockMvc.post("/api/auth/refresh") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "refreshToken": "${rotated.refreshToken}" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }

    @Test
    fun `refreshing with an expired refresh token returns 401`() {
        val user = users.save(User(email = "expirado@example.pt", passwordHash = passwordEncoder.encode("password123")))
        val rawExpired = "token-expirado-de-teste"
        refreshTokens.save(
            RefreshToken(
                user = user,
                tokenHash = AuthService.sha256Hex(rawExpired),
                expiresAt = Instant.now().minusSeconds(60),
            ),
        )

        mockMvc.post("/api/auth/refresh") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "refreshToken": "$rawExpired" }"""
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }

    private fun register(email: String, password: String) = mockMvc.post("/api/auth/registo") {
        contentType = MediaType.APPLICATION_JSON
        content = """{ "email": "$email", "password": "$password" }"""
    }
}
