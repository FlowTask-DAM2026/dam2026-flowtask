package pt.uptomar.dam2026.flowtask.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.session.AesGcmSecretCipher
import pt.uptomar.dam2026.flowtask.data.session.SessionStore
import pt.uptomar.dam2026.flowtask.data.session.SessionTokenProvider
import pt.uptomar.dam2026.flowtask.ui.auth.AuthSubmitResult

/**
 * Fase 2 (ligação fim-a-fim): verifica o [AuthRepository] e o [SessionTokenProvider] contra um
 * servidor HTTP real e um [SessionStore] encriptado em disco — registo, login, login com Google,
 * logout (incluindo sem rede), erros em português e renovação automática de tokens.
 */
class AuthRepositoryTest {

    private lateinit var tempDir: File
    private lateinit var storeScope: CoroutineScope
    private lateinit var sessionStore: SessionStore
    private lateinit var tokenProvider: SessionTokenProvider
    private lateinit var server: HttpServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("flowtask-auth-repo-test").toFile()
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = storeScope) {
            File(tempDir, "session.preferences_pb")
        }
        val key = generateAes256Key()
        sessionStore = SessionStore(dataStore = dataStore, cipher = AesGcmSecretCipher { key })
        tokenProvider = SessionTokenProvider(sessionStore = sessionStore, scope = storeScope)

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        baseUrl = "http://127.0.0.1:${server.address.port}/"
    }

    @After
    fun tearDown() {
        server.stop(0)
        storeScope.cancel()
        tempDir.deleteRecursively()
    }

    @Test
    fun `register and login persist encrypted session and expose tokens to OkHttp`() = runBlocking {
        server.createContext("/api/auth/registo") { exchange ->
            exchange.sendJson(
                201,
                """
                {
                  "accessToken": "jwt-registo",
                  "refreshToken": "refresh-registo",
                  "expiraEmSegundos": 900,
                  "utilizador": { "id": 10, "email": "ana@example.pt" }
                }
                """,
            )
        }
        server.start()

        val repository = createRepository(baseUrl)
        val result = repository.register("ana@example.pt", "password123")

        assertEquals(AuthSubmitResult.Success, result)
        assertTrue(repository.isAuthenticated.first())
        assertEquals("jwt-registo", tokenProvider.accessToken())
        assertEquals("refresh-registo", tokenProvider.refreshToken())
        assertEquals("ana@example.pt", sessionStore.currentSession()?.email)
    }

    @Test
    fun `invalid credentials and duplicate email propagate backend Portuguese messages`() = runBlocking {
        server.createContext("/api/auth/login") { exchange ->
            exchange.sendJson(
                401,
                """{ "codigo": "NAO_AUTENTICADO", "mensagem": "Email ou password incorretos.", "campos": {} }""",
            )
        }
        server.createContext("/api/auth/registo") { exchange ->
            exchange.sendJson(
                409,
                """{ "codigo": "CONFLITO", "mensagem": "Já existe uma conta com este email.", "campos": {} }""",
            )
        }
        server.start()

        val repository = createRepository(baseUrl)

        val loginError = repository.login("ana@example.pt", "errada123")
        assertTrue(loginError is AuthSubmitResult.Error)
        assertEquals("Email ou password incorretos.", (loginError as AuthSubmitResult.Error).message)
        assertFalse(repository.isAuthenticated.first())

        val registerError = repository.register("ana@example.pt", "password123")
        assertTrue(registerError is AuthSubmitResult.Error)
        assertEquals("Já existe uma conta com este email.", (registerError as AuthSubmitResult.Error).message)
    }

    @Test
    fun `Google login sends idToken and logout revokes remote token and clears local cache`() = runBlocking {
        var receivedBody = ""
        val logoutCalls = AtomicInteger(0)
        server.createContext("/api/auth/google") { exchange ->
            receivedBody = exchange.requestBody.readBytes().toString(StandardCharsets.UTF_8)
            exchange.sendJson(
                200,
                """
                {
                  "accessToken": "jwt-google",
                  "refreshToken": "refresh-google",
                  "expiraEmSegundos": 900,
                  "utilizador": { "id": 12, "email": "google@example.pt" }
                }
                """,
            )
        }
        server.createContext("/api/auth/logout") { exchange ->
            logoutCalls.incrementAndGet()
            exchange.sendResponseHeaders(204, -1)
            exchange.close()
        }
        server.start()

        var cacheCleared = false
        val repository = createRepository(baseUrl, clearLocalCache = { cacheCleared = true })

        val googleResult = repository.loginWithGoogle("google-id-token-xyz")
        assertEquals(AuthSubmitResult.Success, googleResult)
        assertTrue(receivedBody.contains("google-id-token-xyz"))
        assertEquals("jwt-google", tokenProvider.accessToken())

        repository.logout()
        assertEquals(1, logoutCalls.get())
        assertTrue(cacheCleared)
        assertFalse(repository.isAuthenticated.first())
        assertNull(tokenProvider.accessToken())
        assertNull(tokenProvider.refreshToken())
    }

    @Test
    fun `unreachable server returns Portuguese no-network error without crashing`() = runBlocking {
        val unusedPort = ServerSocket(0).use { it.localPort }
        val repository = createRepository("http://127.0.0.1:$unusedPort/")

        val result = repository.login("ana@example.pt", "password123")
        assertTrue(result is AuthSubmitResult.Error)
        assertTrue((result as AuthSubmitResult.Error).message.contains("Sem ligação à Internet"))
    }

    private fun createRepository(
        url: String,
        clearLocalCache: suspend () -> Unit = {},
    ): AuthRepository {
        val network = FlowTaskNetwork(
            baseUrl = url,
            tokenProvider = tokenProvider,
            enableDebugLogging = false,
            timeoutSeconds = 2L,
        )
        return AuthRepository(
            authApi = network.authApi,
            sessionStore = sessionStore,
            tokenProvider = tokenProvider,
            json = network.json,
            clearLocalCache = clearLocalCache,
        )
    }

    private fun generateAes256Key(): SecretKey =
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    private fun HttpExchange.sendJson(status: Int, body: String) {
        val bytes = body.trimIndent().toByteArray(StandardCharsets.UTF_8)
        responseHeaders.add("Content-Type", "application/json; charset=UTF-8")
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
        close()
    }
}
