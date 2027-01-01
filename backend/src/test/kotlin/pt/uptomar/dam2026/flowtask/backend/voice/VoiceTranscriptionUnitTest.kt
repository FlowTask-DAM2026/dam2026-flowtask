package pt.uptomar.dam2026.flowtask.backend.voice

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockMultipartFile
import pt.uptomar.dam2026.flowtask.backend.config.FlowTaskProperties
import pt.uptomar.dam2026.flowtask.backend.error.BadGatewayException
import pt.uptomar.dam2026.flowtask.backend.error.InvalidFieldException
import pt.uptomar.dam2026.flowtask.backend.error.PayloadTooLargeException
import pt.uptomar.dam2026.flowtask.backend.error.TooManyRequestsException
import tools.jackson.databind.ObjectMapper

/**
 * Issue 5.2 (#35): testes unitários de validação de áudio e da integração HTTP com a API da Groq
 * (envio multipart com `model` e `language=pt`, mapeamento de 429/502/400 e garantia de que a
 * `GROQ_API_KEY` nunca aparece em erros).
 */
class VoiceTranscriptionUnitTest {

    private lateinit var groqServer: HttpServer
    private lateinit var baseUrl: String
    private val secretKey = "gsk_super_secret_test_key_never_expose"
    private val objectMapper = ObjectMapper()

    @BeforeEach
    fun setUp() {
        groqServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        baseUrl = "http://127.0.0.1:${groqServer.address.port}"
    }

    @AfterEach
    fun tearDown() {
        groqServer.stop(0)
    }

    @Test
    fun `transcribes valid audio via Groq multipart request with configured model and Portuguese language`() {
        var receivedAuthHeader: String? = null
        var receivedBody = ""
        groqServer.createContext("/audio/transcriptions") { exchange ->
            receivedAuthHeader = exchange.requestHeaders.getFirst("Authorization")
            receivedBody = exchange.requestBody.readBytes().toString(StandardCharsets.UTF_8)
            val response = """{ "text": "  Cria uma tarefa, titulo: estudar DAM  " }""".toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
            exchange.close()
        }
        groqServer.start()

        val service = createService(apiKey = secretKey)
        val audio = MockMultipartFile("audio", "comando.m4a", "audio/mp4", "fake-m4a-bytes".toByteArray())

        val result = service.transcribe(audio)

        assertEquals("Cria uma tarefa, titulo: estudar DAM", result.texto)
        assertEquals("Bearer $secretKey", receivedAuthHeader)
        assertTrue(receivedBody.contains("whisper-large-v3-turbo"))
        assertTrue(receivedBody.contains("name=\"language\""))
        assertTrue(receivedBody.contains("pt"))
    }

    @Test
    fun `rejects empty audio, oversized audio and unsupported formats with clear errors`() {
        val service = VoiceService(
            transcriptionClient = object : SpeechTranscriptionClient {
                override fun transcribe(audioBytes: ByteArray, fileName: String, contentType: String) = "texto"
            },
        )

        val empty = MockMultipartFile("audio", "vazio.m4a", "audio/mp4", ByteArray(0))
        assertFailsWith<InvalidFieldException> { service.transcribe(empty) }

        val oversized = MockMultipartFile(
            "audio",
            "grande.m4a",
            "audio/mp4",
            ByteArray((VoiceService.MAX_AUDIO_BYTES + 1).toInt()),
        )
        assertFailsWith<PayloadTooLargeException> { service.transcribe(oversized) }

        val unsupported = MockMultipartFile("audio", "nota.txt", "text/plain", "ola".toByteArray())
        assertFailsWith<InvalidFieldException> { service.transcribe(unsupported) }
    }

    @Test
    fun `maps Groq 429 and 5xx errors without ever leaking GROQ_API_KEY`() {
        var statusToReturn = 429
        groqServer.createContext("/audio/transcriptions") { exchange ->
            val response = """{ "error": { "message": "Rate limit with $secretKey" } }""".toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(statusToReturn, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
            exchange.close()
        }
        groqServer.start()

        val service = createService(apiKey = secretKey)
        val audio = MockMultipartFile("audio", "comando.wav", "audio/wav", "wav-bytes".toByteArray())

        val rateLimitEx = assertFailsWith<TooManyRequestsException> { service.transcribe(audio) }
        assertFalse(rateLimitEx.message.contains(secretKey))

        statusToReturn = 500
        val upstreamEx = assertFailsWith<BadGatewayException> { service.transcribe(audio) }
        assertFalse(upstreamEx.message.contains(secretKey))
    }

    private fun createService(apiKey: String): VoiceService {
        val props = FlowTaskProperties(
            groq = FlowTaskProperties.Groq(
                apiKey = apiKey,
                model = "whisper-large-v3-turbo",
                baseUrl = baseUrl,
            ),
        )
        return VoiceService(GroqTranscriptionClient(props, objectMapper))
    }
}
