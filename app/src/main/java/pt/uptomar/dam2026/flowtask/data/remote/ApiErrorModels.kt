package pt.uptomar.dam2026.flowtask.data.remote

import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import retrofit2.Response

/**
 * Formato único de erro JSON devolvido pelo backend da FlowTask (`ApiError` do backend, issue #9).
 */
@Serializable
data class ApiErrorDto(
    val codigo: String = "",
    val mensagem: String = "",
    val campos: Map<String, String> = emptyMap(),
)

/**
 * Erros tipados da camada remota, sempre com mensagens em português prontas a apresentar ou tratar
 * nos repositórios e ViewModels (ADR-0013, issue #20).
 */
sealed class FlowTaskRemoteException(
    override val message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

/** Resposta HTTP de erro (4xx ou 5xx), com a mensagem e os erros por campo vindos do backend. */
class ApiHttpException(
    val statusCode: Int,
    val codigo: String?,
    override val message: String,
    val campos: Map<String, String> = emptyMap(),
    cause: Throwable? = null,
) : FlowTaskRemoteException(message, cause)

/** Dispositivo sem ligação à Internet ou servidor inalcançável. */
class NoNetworkException(
    override val message: String = "Sem ligação à Internet. Verifica a tua ligação e tenta novamente.",
    cause: Throwable? = null,
) : FlowTaskRemoteException(message, cause)

/** Tempo limite esgotado (por exemplo, quando o servidor demora mais do que o esperado a acordar). */
class ServerTimeoutException(
    override val message: String = "O servidor demorou demasiado tempo a responder. Tenta novamente.",
    cause: Throwable? = null,
) : FlowTaskRemoteException(message, cause)

/**
 * Executa uma chamada Retrofit e traduz falhas HTTP, falta de rede e timeouts em
 * [FlowTaskRemoteException] com mensagens em português.
 */
suspend fun <T> executeApiCall(
    json: Json = FlowTaskNetwork.defaultJson,
    block: suspend () -> T,
): T = try {
    block()
} catch (ex: FlowTaskRemoteException) {
    throw ex
} catch (ex: HttpException) {
    throw ex.toApiHttpException(json)
} catch (ex: SocketTimeoutException) {
    throw ServerTimeoutException(cause = ex)
} catch (ex: InterruptedIOException) {
    throw ServerTimeoutException(cause = ex)
} catch (ex: IOException) {
    throw NoNetworkException(cause = ex)
}

/** Valida uma resposta sem corpo (`204 No Content`, como `DELETE` ou `logout`), lançando erro se falhar. */
fun Response<Unit>.requireSuccess(json: Json = FlowTaskNetwork.defaultJson) {
    if (!isSuccessful) {
        throw parseErrorBody(code(), errorBody()?.string(), json)
    }
}

internal fun HttpException.toApiHttpException(json: Json): ApiHttpException {
    val rawBody = try {
        response()?.errorBody()?.string()
    } catch (_: IOException) {
        null
    }
    return parseErrorBody(code(), rawBody, json, this)
}

internal fun parseErrorBody(
    statusCode: Int,
    rawBody: String?,
    json: Json,
    cause: Throwable? = null,
): ApiHttpException {
    val parsed = rawBody
        ?.takeIf { it.isNotBlank() }
        ?.let { body ->
            runCatching { json.decodeFromString<ApiErrorDto>(body) }.getOrNull()
        }

    val message = parsed?.mensagem?.takeIf { it.isNotBlank() } ?: defaultPortugueseMessage(statusCode)
    val code = parsed?.codigo?.takeIf { it.isNotBlank() }
    return ApiHttpException(
        statusCode = statusCode,
        codigo = code,
        message = message,
        campos = parsed?.campos.orEmpty(),
        cause = cause,
    )
}

private fun defaultPortugueseMessage(statusCode: Int): String = when (statusCode) {
    400 -> "O pedido enviado não é válido."
    401 -> "Sessão expirada. Inicia sessão novamente."
    403 -> "Não tens permissão para fazer esta operação."
    404 -> "O recurso pedido não foi encontrado."
    409 -> "A operação entrou em conflito com dados existentes."
    in 500..599 -> "Ocorreu um erro no servidor. Tenta novamente mais tarde."
    else -> "Erro ao comunicar com o servidor (HTTP $statusCode)."
}
