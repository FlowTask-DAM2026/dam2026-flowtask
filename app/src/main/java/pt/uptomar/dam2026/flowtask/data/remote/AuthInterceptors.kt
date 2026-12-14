package pt.uptomar.dam2026.flowtask.data.remote

import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * Junta `Authorization: Bearer <token>` a todos os pedidos autenticados da API (ADR-0007, issue #20).
 *
 * As rotas públicas `/api/auth/...` não levam o cabeçalho para que um access token expirado nunca
 * interfira com o login, o registo ou a renovação da sessão.
 */
class AuthHeaderInterceptor(
    private val tokenProvider: AuthTokenProvider,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.isPublicAuthEndpoint() || original.header(AUTHORIZATION_HEADER) != null) {
            return chain.proceed(original)
        }

        val token = tokenProvider.accessToken()?.takeIf { it.isNotBlank() }
            ?: return chain.proceed(original)

        val authenticated = original.newBuilder()
            .header(AUTHORIZATION_HEADER, "$BEARER_PREFIX$token")
            .build()
        return chain.proceed(authenticated)
    }
}

/**
 * Renova automaticamente o access token expirado quando o backend responde `401 Unauthorized`,
 * usando o refresh token em `POST /api/auth/refresh` (ADR-0007, issue #20).
 *
 * É sincronizado para que dois pedidos em paralelo que recebam 401 não tentem rodar o mesmo
 * refresh token duas vezes (o segundo reutiliza logo o access token acabado de renovar).
 */
class TokenRefreshAuthenticator(
    private val tokenProvider: AuthTokenProvider,
    private val refreshTokens: (refreshToken: String) -> AuthResponseDto,
) : Authenticator {

    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.isPublicAuthEndpoint() || response.priorResponseCount() >= MAX_AUTH_ATTEMPTS) {
            return null
        }

        synchronized(lock) {
            val failedHeader = response.request.header(AUTHORIZATION_HEADER)
            val failedToken = failedHeader?.removePrefix(BEARER_PREFIX)
            val latestAccessToken = tokenProvider.accessToken()

            // Outra thread já renovou o token enquanto este pedido aguardava pelo lock.
            if (!latestAccessToken.isNullOrBlank() && latestAccessToken != failedToken) {
                return response.request.withBearerToken(latestAccessToken)
            }

            val refreshToken = tokenProvider.refreshToken()?.takeIf { it.isNotBlank() } ?: run {
                tokenProvider.onSessionExpired()
                return null
            }

            val refreshed = try {
                refreshTokens(refreshToken)
            } catch (ex: ApiHttpException) {
                if (ex.statusCode == 401 || ex.statusCode == 403) {
                    tokenProvider.onSessionExpired()
                }
                return null
            }

            tokenProvider.onTokensUpdated(
                accessToken = refreshed.accessToken,
                refreshToken = refreshed.refreshToken,
            )
            return response.request.withBearerToken(refreshed.accessToken)
        }
    }

    private fun Response.priorResponseCount(): Int {
        var count = 1
        var current = priorResponse
        while (current != null) {
            count++
            current = current.priorResponse
        }
        return count
    }
}

private const val AUTHORIZATION_HEADER = "Authorization"
private const val BEARER_PREFIX = "Bearer "
private const val MAX_AUTH_ATTEMPTS = 2

private fun Request.isPublicAuthEndpoint(): Boolean =
    url.encodedPath.contains("/api/auth/")

private fun Request.withBearerToken(token: String): Request =
    newBuilder().header(AUTHORIZATION_HEADER, "$BEARER_PREFIX$token").build()
