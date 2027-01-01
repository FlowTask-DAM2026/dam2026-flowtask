package pt.uptomar.dam2026.flowtask.data.repository

import kotlinx.serialization.json.Json
import pt.uptomar.dam2026.flowtask.data.remote.ApiHttpException
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskRemoteException
import pt.uptomar.dam2026.flowtask.data.remote.NoNetworkException
import pt.uptomar.dam2026.flowtask.data.remote.ServerTimeoutException
import pt.uptomar.dam2026.flowtask.data.remote.executeApiCall

/**
 * Resultado uniforme das operações dos repositórios online-primeiro (ADR-0008, ADR-0013).
 *
 * Permite aos ViewModels distinguir sucesso, erros por campo vindos do backend, falta de ligação à
 * Internet e timeouts sem perder o estado escrito pelo utilizador nos formulários.
 */
sealed interface RepositoryResult<out T> {
    data class Success<T>(val data: T) : RepositoryResult<T>

    data class Error(
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
        val isOffline: Boolean = false,
        val isTimeout: Boolean = false,
        val statusCode: Int? = null,
    ) : RepositoryResult<Nothing>
}

/**
 * Executa uma chamada remota e traduz exceções da camada Retrofit/OkHttp num [RepositoryResult]
 * com mensagens em português (PT-PT).
 */
internal suspend inline fun <T> runRepositoryCall(
    json: Json = FlowTaskNetwork.defaultJson,
    crossinline block: suspend () -> T,
): RepositoryResult<T> = try {
    RepositoryResult.Success(executeApiCall(json) { block() })
} catch (ex: ApiHttpException) {
    RepositoryResult.Error(
        message = ex.message,
        fieldErrors = ex.campos,
        statusCode = ex.statusCode,
    )
} catch (ex: NoNetworkException) {
    RepositoryResult.Error(
        message = ex.message,
        isOffline = true,
    )
} catch (ex: ServerTimeoutException) {
    RepositoryResult.Error(
        message = ex.message,
        isTimeout = true,
    )
} catch (ex: FlowTaskRemoteException) {
    RepositoryResult.Error(message = ex.message)
}
