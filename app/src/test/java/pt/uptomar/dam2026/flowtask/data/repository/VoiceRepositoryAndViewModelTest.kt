package pt.uptomar.dam2026.flowtask.data.repository

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.remote.InMemoryAuthTokenProvider
import pt.uptomar.dam2026.flowtask.ui.voice.VoiceTranscriptionUiState
import pt.uptomar.dam2026.flowtask.ui.voice.VoiceViewModel

/**
 * Issue 5.5 (#38): testes unitários de [VoiceRepository] e [VoiceViewModel] — envio multipart do
 * áudio para `/api/voice/transcribe`, receção do texto transcrito e tratamento de sem rede, limite
 * atingido (429) e áudio sem fala (400/vazio).
 */
class VoiceRepositoryAndViewModelTest {

    private lateinit var tempDir: File
    private lateinit var server: HttpServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("flowtask-voice-repo-test").toFile()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        baseUrl = "http://127.0.0.1:${server.address.port}/"
    }

    @After
    fun tearDown() {
        server.stop(0)
        tempDir.deleteRecursively()
    }

    @Test
    fun `uploads multipart audio and returns transcribed text`() = runBlocking {
        var requestBody = ""
        server.createContext("/api/voice/transcribe") { exchange ->
            requestBody = exchange.requestBody.readBytes().toString(StandardCharsets.UTF_8)
            exchange.sendJson(200, """{ "texto": "Cria uma tarefa, titulo: estudar DAM" }""")
        }
        server.start()

        val audio = File(tempDir, "comando.m4a").apply { writeText("fake-m4a-content") }
        val network = createNetwork(baseUrl)
        val repository = VoiceRepository(network.voiceApi, network.json)

        val result = repository.transcribeAudio(audio)
        assertEquals(VoiceTranscriptionResult.Success("Cria uma tarefa, titulo: estudar DAM"), result)
        assertTrue(requestBody.contains("name=\"audio\""))
        assertTrue(requestBody.contains("fake-m4a-content"))
    }

    @Test
    fun `maps offline, rate limit 429 and no-speech 400 errors accurately`() = runBlocking {
        var nextStatus = 429
        var nextBody = """{ "codigo": "LIMITE_ATINGIDO", "mensagem": "Limite atingido.", "campos": {} }"""
        server.createContext("/api/voice/transcribe") { exchange ->
            exchange.sendJson(nextStatus, nextBody)
        }
        server.start()

        val audio = File(tempDir, "comando.m4a").apply { writeText("bytes") }
        val network = createNetwork(baseUrl)
        val repository = VoiceRepository(network.voiceApi, network.json)

        assertEquals(VoiceTranscriptionResult.RateLimited, repository.transcribeAudio(audio))

        nextStatus = 400
        nextBody = """{ "codigo": "VALIDACAO", "mensagem": "Sem fala", "campos": { "audio": "Sem fala" } }"""
        assertEquals(VoiceTranscriptionResult.NoSpeechDetected, repository.transcribeAudio(audio))

        val closedPort = ServerSocket(0).use { it.localPort }
        val offlineNet = createNetwork("http://127.0.0.1:$closedPort/")
        val offlineRepo = VoiceRepository(offlineNet.voiceApi, offlineNet.json)
        assertEquals(VoiceTranscriptionResult.NoNetwork, offlineRepo.transcribeAudio(audio))
    }

    @Test
    fun `VoiceViewModel shows transcribed text and cleans up temporary audio file after success`() {
        val audio = File(tempDir, "gravacao.m4a").apply { writeText("audio") }
        val fakeGateway = object : VoiceGateway {
            override suspend fun transcribeAudio(audioFile: File) =
                VoiceTranscriptionResult.Success("Agenda reunião amanhã às 15 horas")
        }
        val viewModel = VoiceViewModel(
            gateway = fakeGateway,
            externalScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )

        viewModel.submitAudio(audio)

        assertEquals(
            VoiceTranscriptionUiState.Transcribed("Agenda reunião amanhã às 15 horas"),
            viewModel.transcriptionState.value,
        )
        assertFalse(audio.exists())
    }

    @Test
    fun `VoiceViewModel exposes Portuguese error resources for offline and rate limit with retry`() {
        val audio = File(tempDir, "gravacao.m4a").apply { writeText("audio") }
        var failFirst = true
        val fakeGateway = object : VoiceGateway {
            override suspend fun transcribeAudio(audioFile: File): VoiceTranscriptionResult =
                if (failFirst) {
                    failFirst = false
                    VoiceTranscriptionResult.NoNetwork
                } else {
                    VoiceTranscriptionResult.Success("Texto recuperado")
                }
        }
        val viewModel = VoiceViewModel(
            gateway = fakeGateway,
            externalScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )

        viewModel.submitAudio(audio)
        val error = viewModel.transcriptionState.value as VoiceTranscriptionUiState.Error
        assertEquals(R.string.voice_upload_error_offline, error.messageRes)
        assertTrue(audio.exists())

        viewModel.retryLastAudio()
        assertEquals(VoiceTranscriptionUiState.Transcribed("Texto recuperado"), viewModel.transcriptionState.value)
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
}
