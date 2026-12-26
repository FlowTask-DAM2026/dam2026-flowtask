package pt.uptomar.dam2026.flowtask.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import pt.uptomar.dam2026.flowtask.data.remote.ApiHttpException
import pt.uptomar.dam2026.flowtask.data.remote.AuthApi
import pt.uptomar.dam2026.flowtask.data.remote.AuthResponseDto
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskRemoteException
import pt.uptomar.dam2026.flowtask.data.remote.GoogleLoginRequestDto
import pt.uptomar.dam2026.flowtask.data.remote.LoginRequestDto
import pt.uptomar.dam2026.flowtask.data.remote.RefreshRequestDto
import pt.uptomar.dam2026.flowtask.data.remote.RegisterRequestDto
import pt.uptomar.dam2026.flowtask.data.remote.executeApiCall
import pt.uptomar.dam2026.flowtask.data.remote.requireSuccess
import pt.uptomar.dam2026.flowtask.data.session.SessionStore
import pt.uptomar.dam2026.flowtask.data.session.SessionTokenProvider
import pt.uptomar.dam2026.flowtask.data.session.StoredSession
import pt.uptomar.dam2026.flowtask.ui.auth.AuthGateway
import pt.uptomar.dam2026.flowtask.ui.auth.AuthSubmitResult

/**
 * Repositório de autenticação que liga os ecrãs de login/registo ([AuthGateway]) à API REST
 * ([AuthApi]) e ao armazenamento seguro de sessão ([SessionStore]) (ADR-0007, ADR-0013).
 */
class AuthRepository(
    private val authApi: AuthApi,
    private val sessionStore: SessionStore,
    private val tokenProvider: SessionTokenProvider,
    private val json: Json = FlowTaskNetwork.defaultJson,
    private val clearLocalCache: suspend () -> Unit = {},
) : AuthGateway {

    override val isAuthenticated: Flow<Boolean> = sessionStore.isAuthenticatedFlow

    override suspend fun login(email: String, password: String): AuthSubmitResult =
        authenticate {
            authApi.login(LoginRequestDto(email = email, password = password))
        }

    override suspend fun register(email: String, password: String): AuthSubmitResult =
        authenticate {
            authApi.register(RegisterRequestDto(email = email, password = password))
        }

    override suspend fun loginWithGoogle(idToken: String): AuthSubmitResult =
        authenticate {
            authApi.loginWithGoogle(GoogleLoginRequestDto(idToken = idToken))
        }

    override suspend fun logout() {
        try {
            sessionStore.logout(
                revokeRemote = { refreshToken ->
                    executeApiCall(json) {
                        authApi.logout(RefreshRequestDto(refreshToken = refreshToken)).requireSuccess(json)
                    }
                },
                clearLocalCache = clearLocalCache,
            )
        } finally {
            tokenProvider.clearInMemory()
        }
    }

    private suspend fun authenticate(call: suspend () -> AuthResponseDto): AuthSubmitResult = try {
        val response = executeApiCall(json) { call() }
        val session = StoredSession(
            userId = response.utilizador.id,
            email = response.utilizador.email,
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
        )
        sessionStore.saveSession(session)
        tokenProvider.updateInMemory(session)
        AuthSubmitResult.Success
    } catch (ex: ApiHttpException) {
        AuthSubmitResult.Error(
            message = ex.message,
            fieldErrors = ex.campos,
        )
    } catch (ex: FlowTaskRemoteException) {
        AuthSubmitResult.Error(message = ex.message)
    }
}
