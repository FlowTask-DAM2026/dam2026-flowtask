package pt.uptomar.dam2026.flowtask.data.remote

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import pt.uptomar.dam2026.flowtask.BuildConfig

/**
 * Issue 2.6 (#20): testa a camada de rede Retrofit + OkHttp contra um servidor HTTP local real,
 * verificando a renovação transparente do JWT expirado, o tratamento de falta de rede e a leitura
 * do formato único de erro `{ codigo, mensagem, campos }` do backend.
 */
class NetworkLayerTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        baseUrl = "http://127.0.0.1:${server.address.port}/"
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `default network client uses 60-second timeouts and valid BuildConfig base URL`() {
        val network = FlowTaskNetwork(
            tokenProvider = InMemoryAuthTokenProvider(),
            enableDebugLogging = false,
        )

        assertEquals(60_000, network.okHttpClient.connectTimeoutMillis)
        assertEquals(60_000, network.okHttpClient.readTimeoutMillis)
        assertEquals(60_000, network.okHttpClient.writeTimeoutMillis)
        assertTrue(BuildConfig.API_BASE_URL.startsWith("http"))
        assertTrue(BuildConfig.API_BASE_URL.endsWith("/"))
    }

    @Test
    fun `expired access token is transparently refreshed on 401 and original request succeeds`() = runBlocking {
        val boardCalls = AtomicInteger(0)
        val refreshCalls = AtomicInteger(0)

        server.createContext("/api/boards") { exchange ->
            boardCalls.incrementAndGet()
            val auth = exchange.requestHeaders.getFirst("Authorization")
            if (auth == "Bearer token-novo") {
                exchange.respondJson(
                    200,
                    """[{"id":1,"nome":"Pessoal","criadoEm":"2026-12-14T10:00:00Z","atualizadoEm":"2026-12-14T10:00:00Z"}]""",
                )
            } else {
                exchange.respondJson(
                    401,
                    """{"codigo":"NAO_AUTENTICADO","mensagem":"Token expirado.","campos":{}}""",
                )
            }
        }
        server.createContext("/api/auth/refresh") { exchange ->
            refreshCalls.incrementAndGet()
            // O pedido público de refresh não deve levar o access token expirado.
            assertNull(exchange.requestHeaders.getFirst("Authorization"))
            val body = exchange.requestBody.readBytes().toString(StandardCharsets.UTF_8)
            assertTrue(body.contains("refresh-inicial"))
            exchange.respondJson(
                200,
                """
                {
                  "accessToken": "token-novo",
                  "refreshToken": "refresh-rodado",
                  "expiraEmSegundos": 900,
                  "utilizador": { "id": 7, "email": "ana@example.pt" }
                }
                """.trimIndent(),
            )
        }
        server.start()

        val tokens = InMemoryAuthTokenProvider(
            initialAccessToken = "token-expirado",
            initialRefreshToken = "refresh-inicial",
        )
        val network = FlowTaskNetwork(baseUrl = baseUrl, tokenProvider = tokens, enableDebugLogging = false)

        val boards = executeApiCall { network.boardApi.listBoards() }

        assertEquals(1, boards.size)
        assertEquals("Pessoal", boards.single().nome)
        assertEquals(2, boardCalls.get())
        assertEquals(1, refreshCalls.get())
        assertEquals("token-novo", tokens.accessToken())
        assertEquals("refresh-rodado", tokens.refreshToken())
    }

    @Test
    fun `revoked refresh token clears session and surfaces 401 Portuguese error`() = runBlocking {
        server.createContext("/api/boards") { exchange ->
            exchange.respondJson(
                401,
                """{"codigo":"NAO_AUTENTICADO","mensagem":"Sessão inválida.","campos":{}}""",
            )
        }
        server.createContext("/api/auth/refresh") { exchange ->
            exchange.respondJson(
                401,
                """{"codigo":"NAO_AUTENTICADO","mensagem":"Refresh revogado.","campos":{}}""",
            )
        }
        server.start()

        val tokens = InMemoryAuthTokenProvider(
            initialAccessToken = "token-expirado",
            initialRefreshToken = "refresh-revogado",
        )
        val network = FlowTaskNetwork(baseUrl = baseUrl, tokenProvider = tokens, enableDebugLogging = false)

        try {
            executeApiCall { network.boardApi.listBoards() }
            fail("Devia ter lançado ApiHttpException 401")
        } catch (ex: ApiHttpException) {
            assertEquals(401, ex.statusCode)
            assertEquals("NAO_AUTENTICADO", ex.codigo)
            assertEquals("Sessão inválida.", ex.message)
        }

        assertNull(tokens.accessToken())
        assertNull(tokens.refreshToken())
    }

    @Test
    fun `backend validation error JSON is converted into ApiHttpException with field messages`() = runBlocking {
        server.createContext("/api/boards") { exchange ->
            exchange.respondJson(
                400,
                """
                {
                  "codigo": "VALIDACAO",
                  "mensagem": "Alguns campos não são válidos.",
                  "campos": { "nome": "O nome do board é obrigatório." }
                }
                """.trimIndent(),
            )
        }
        server.start()

        val network = FlowTaskNetwork(
            baseUrl = baseUrl,
            tokenProvider = InMemoryAuthTokenProvider("token-valido", "refresh-valido"),
            enableDebugLogging = false,
        )

        try {
            executeApiCall { network.boardApi.createBoard(BoardRequestDto(nome = "")) }
            fail("Devia ter lançado ApiHttpException 400")
        } catch (ex: ApiHttpException) {
            assertEquals(400, ex.statusCode)
            assertEquals("VALIDACAO", ex.codigo)
            assertEquals("Alguns campos não são válidos.", ex.message)
            assertEquals("O nome do board é obrigatório.", ex.campos["nome"])
        }
    }

    @Test
    fun `offline connection refusal and timeouts return treatable Portuguese errors`() = runBlocking {
        val closedPort = ServerSocket(0).use { it.localPort }
        val offlineNetwork = FlowTaskNetwork(
            baseUrl = "http://127.0.0.1:$closedPort/",
            tokenProvider = InMemoryAuthTokenProvider(),
            enableDebugLogging = false,
            timeoutSeconds = 2,
        )

        try {
            executeApiCall { offlineNetwork.boardApi.listBoards() }
            fail("Sem servidor a escutar devia lançar NoNetworkException")
        } catch (ex: NoNetworkException) {
            assertTrue(ex.message.contains("Sem ligação"))
        }

        try {
            executeApiCall<Unit> { throw SocketTimeoutException("Servidor a acordar") }
            fail("Timeout devia lançar ServerTimeoutException")
        } catch (ex: ServerTimeoutException) {
            assertTrue(ex.message.contains("demorou"))
        }
    }

    private fun HttpExchange.respondJson(statusCode: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
        responseHeaders.set("Content-Type", "application/json; charset=UTF-8")
        sendResponseHeaders(statusCode, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }
}
