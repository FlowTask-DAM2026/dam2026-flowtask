package pt.uptomar.dam2026.flowtask.data.remote

/**
 * Ponte síncrona e segura entre múltiplas threads para fornecer e atualizar tokens no interceptor
 * e no `Authenticator` do OkHttp (ADR-0007, issue #20).
 *
 * A implementação definitiva com DataStore e Android Keystore (`SessionStore`, issue #21) mantém
 * estes valores atualizados em memória e persiste cada renovação em disco.
 */
interface AuthTokenProvider {

    fun accessToken(): String?

    fun refreshToken(): String?

    fun onTokensUpdated(accessToken: String, refreshToken: String)

    fun onSessionExpired()
}

/** Implementação em memória, segura para concorrência, útil para testes e arranque inicial. */
class InMemoryAuthTokenProvider(
    initialAccessToken: String? = null,
    initialRefreshToken: String? = null,
) : AuthTokenProvider {

    @Volatile
    private var currentAccessToken: String? = initialAccessToken

    @Volatile
    private var currentRefreshToken: String? = initialRefreshToken

    override fun accessToken(): String? = currentAccessToken

    override fun refreshToken(): String? = currentRefreshToken

    @Synchronized
    override fun onTokensUpdated(accessToken: String, refreshToken: String) {
        currentAccessToken = accessToken
        currentRefreshToken = refreshToken
    }

    @Synchronized
    override fun onSessionExpired() {
        currentAccessToken = null
        currentRefreshToken = null
    }
}
