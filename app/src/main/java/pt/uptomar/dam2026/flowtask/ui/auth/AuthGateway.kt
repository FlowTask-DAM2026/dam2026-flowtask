package pt.uptomar.dam2026.flowtask.ui.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Resultado de uma tentativa de login ou registo apresentada pelos ecrãs de autenticação. */
sealed interface AuthSubmitResult {
    data object Success : AuthSubmitResult

    /**
     * Erro devolvido pelo backend ou pela camada de rede, em português.
     *
     * @property message mensagem geral a apresentar numa snackbar quando não é específica de um campo.
     * @property fieldErrors erros por nome de campo no JSON do backend (`email`, `password`).
     */
    data class Error(
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
    ) : AuthSubmitResult
}

/**
 * Contrato mínimo de autenticação consumido por [LoginViewModel] e [RegisterViewModel] (ADR-0013).
 *
 * Mantém a camada de UI desacoplada de Retrofit/DataStore, facilitando os testes de UI e a ligação
 * ao `AuthRepository` definitivo no `AppContainer`.
 */
interface AuthGateway {
    val isAuthenticated: Flow<Boolean>

    suspend fun login(email: String, password: String): AuthSubmitResult

    suspend fun loginWithGoogle(idToken: String): AuthSubmitResult

    suspend fun register(email: String, password: String): AuthSubmitResult

    suspend fun logout() = Unit
}

/** Implementação provisória sem rede usada em pré-visualizações e testes de navegação. */
object LocalAuthGateway : AuthGateway {
    override val isAuthenticated: Flow<Boolean> = flowOf(false)

    override suspend fun login(email: String, password: String): AuthSubmitResult = AuthSubmitResult.Success

    override suspend fun loginWithGoogle(idToken: String): AuthSubmitResult = AuthSubmitResult.Success

    override suspend fun register(email: String, password: String): AuthSubmitResult = AuthSubmitResult.Success
}
