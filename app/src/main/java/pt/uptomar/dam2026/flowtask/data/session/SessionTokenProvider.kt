package pt.uptomar.dam2026.flowtask.data.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import pt.uptomar.dam2026.flowtask.data.remote.AuthTokenProvider

/**
 * Ponte entre o [SessionStore] assíncrono (DataStore + Android Keystore) e o [AuthTokenProvider]
 * síncrono usado pelo interceptor e pelo `Authenticator` do OkHttp (ADR-0007, ADR-0013).
 *
 * Mantém os tokens em memória para evitar I/O no interceptor de cada pedido, mas persiste de
 * imediato em disco sempre que o OkHttp renova os tokens ou limpa uma sessão expirada.
 */
class SessionTokenProvider(
    private val sessionStore: SessionStore,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : AuthTokenProvider {

    @Volatile
    private var loadedFromDisk = false

    @Volatile
    private var currentAccessToken: String? = null

    @Volatile
    private var currentRefreshToken: String? = null

    init {
        scope.launch {
            sessionStore.sessionFlow.collect { session ->
                syncFrom(session)
            }
        }
    }

    override fun accessToken(): String? {
        ensureLoaded()
        return currentAccessToken
    }

    override fun refreshToken(): String? {
        ensureLoaded()
        return currentRefreshToken
    }

    override fun onTokensUpdated(accessToken: String, refreshToken: String) {
        synchronized(this) {
            currentAccessToken = accessToken
            currentRefreshToken = refreshToken
            loadedFromDisk = true
        }
        runBlocking(Dispatchers.IO) {
            sessionStore.updateTokens(accessToken = accessToken, refreshToken = refreshToken)
        }
    }

    override fun onSessionExpired() {
        clearInMemory()
        runBlocking(Dispatchers.IO) {
            sessionStore.clear()
        }
    }

    @Synchronized
    fun updateInMemory(session: StoredSession) {
        currentAccessToken = session.accessToken
        currentRefreshToken = session.refreshToken
        loadedFromDisk = true
    }

    @Synchronized
    fun clearInMemory() {
        currentAccessToken = null
        currentRefreshToken = null
        loadedFromDisk = true
    }

    private fun ensureLoaded() {
        if (loadedFromDisk) return
        val persisted = runBlocking(Dispatchers.IO) { sessionStore.currentSession() }
        synchronized(this) {
            if (!loadedFromDisk) {
                currentAccessToken = persisted?.accessToken
                currentRefreshToken = persisted?.refreshToken
                loadedFromDisk = true
            }
        }
    }

    @Synchronized
    private fun syncFrom(session: StoredSession?) {
        currentAccessToken = session?.accessToken
        currentRefreshToken = session?.refreshToken
        loadedFromDisk = true
    }
}
