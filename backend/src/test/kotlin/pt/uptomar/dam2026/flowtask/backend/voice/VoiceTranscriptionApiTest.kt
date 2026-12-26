package pt.uptomar.dam2026.flowtask.backend.voice

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertFalse
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.post
import pt.uptomar.dam2026.flowtask.backend.TestcontainersConfiguration
import pt.uptomar.dam2026.flowtask.backend.auth.AuthResponse
import tools.jackson.databind.ObjectMapper

/**
 * Issue 5.2 (#35): testes de integração de `POST /api/voice/transcribe` com Spring Security JWT,
 * PostgreSQL real e um servidor HTTP local a simular a API da Groq.
 */
@SpringBootTest(
    properties = [
        "JWT_SECRET=segredo-de-teste-voz-com-pelo-menos-32-bytes-hs256",
        "GROQ_API_KEY=${VoiceTranscriptionApiTest.TEST_GROQ_KEY}",
    ],
)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class VoiceTranscriptionApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val jdbc: JdbcTemplate,
) {

    @AfterEach
    fun cleanUp() {
        jdbc.update("delete from users")
        NEXT_GROQ_STATUS.set(200)
    }

    @Test
    fun `unauthenticated voice transcription request returns 401`() {
        val file = MockMultipartFile("audio", "comando.m4a", "audio/mp4", "bytes".toByteArray())
        mockMvc.multipart("/api/voice/transcribe") {
            file(file)
        }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }

    @Test
    fun `authenticated voice upload returns transcribed text and never leaks API key on errors`() {
        val token = registerAndGetAccessToken()
        val file = MockMultipartFile("audio", "comando.m4a", "audio/mp4", "m4a-audio-bytes".toByteArray())

        mockMvc.multipart("/api/voice/transcribe") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            file(file)
        }.andExpect {
            status { isOk() }
            jsonPath("$.texto") { value("Cria uma tarefa, board: Pessoal, titulo: estudar DAM") }
        }

        // Quando a Groq devolve 429, o backend responde 429 LIMITE_ATINGIDO sem expor a chave.
        NEXT_GROQ_STATUS.set(429)
        val rateLimitedBody = mockMvc.multipart("/api/voice/transcribe") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            file(file)
        }.andExpect {
            status { isTooManyRequests() }
            jsonPath("$.codigo") { value("LIMITE_ATINGIDO") }
        }.andReturn().response.contentAsString
        assertFalse(rateLimitedBody.contains(TEST_GROQ_KEY))

        // Áudio vazio devolve 400 VALIDACAO.
        val emptyFile = MockMultipartFile("audio", "vazio.m4a", "audio/mp4", ByteArray(0))
        mockMvc.multipart("/api/voice/transcribe") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            file(emptyFile)
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.campos.audio") { isNotEmpty() }
        }
    }

    private fun registerAndGetAccessToken(): String {
        val json = mockMvc.post("/api/auth/registo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{ "email": "voz@example.pt", "password": "password123" }"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        return objectMapper.readValue(json, AuthResponse::class.java).accessToken
    }

    companion object {
        const val TEST_GROQ_KEY = "gsk_integration_secret_never_exposed"
        private val NEXT_GROQ_STATUS = AtomicInteger(200)

        private val GROQ_SERVER: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/audio/transcriptions") { exchange ->
                val status = NEXT_GROQ_STATUS.get()
                val body = if (status == 200) {
                    """{ "text": "Cria uma tarefa, board: Pessoal, titulo: estudar DAM" }"""
                } else {
                    """{ "error": { "message": "Quota exceeded for $TEST_GROQ_KEY" } }"""
                }.toByteArray(StandardCharsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(status, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
                exchange.close()
            }
            start()
        }

        @JvmStatic
        @DynamicPropertySource
        fun registerGroqBaseUrl(registry: DynamicPropertyRegistry) {
            registry.add("flowtask.groq.base-url") { "http://127.0.0.1:${GROQ_SERVER.address.port}" }
        }

        @JvmStatic
        @AfterAll
        fun stopGroqServer() {
            GROQ_SERVER.stop(0)
        }
    }
}
