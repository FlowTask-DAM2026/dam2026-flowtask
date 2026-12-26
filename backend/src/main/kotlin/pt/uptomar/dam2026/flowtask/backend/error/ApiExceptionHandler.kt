package pt.uptomar.dam2026.flowtask.backend.error

import org.slf4j.LoggerFactory
import org.springframework.beans.TypeMismatchException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler
import org.springframework.web.servlet.resource.NoResourceFoundException

/**
 * Converte todos os erros dos controladores no formato único [ApiError], com mensagens em
 * português.
 *
 * Estende o [ResponseEntityExceptionHandler] do Spring, que já sabe o estado HTTP certo de cada
 * erro do Spring MVC (corpo inválido, método não suportado, endereço inexistente...). Todos esses
 * erros passam por [handleExceptionInternal], onde se troca o corpo por um [ApiError]. Os erros
 * da própria API ([ApiException]), o acesso negado e os erros inesperados têm métodos próprios.
 *
 * Os erros do Spring Security antes de chegar a um controlador (pedido sem token) não passam por
 * aqui; a fase 2 trata deles na configuração de segurança.
 *
 * Referência: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html
 */
@RestControllerAdvice
class ApiExceptionHandler : ResponseEntityExceptionHandler() {

    private val log = LoggerFactory.getLogger(javaClass)

    /** Erros esperados lançados pelos serviços: 400 de um campo, 404, 409... */
    @ExceptionHandler(ApiException::class)
    fun handleApiException(ex: ApiException): ResponseEntity<ApiError> =
        ResponseEntity.status(ex.status).body(ApiError(ex.codigo, ex.message, ex.campos))

    /** 403: o Spring Security recusou a operação. A mensagem original (em inglês) não é mostrada. */
    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException): ResponseEntity<ApiError> =
        ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(ApiError(ErrorCode.PROIBIDO, "Não tens permissão para fazer esta operação."))

    /**
     * 500: qualquer outro erro é uma falha do servidor. O detalhe fica só no log, para não
     * revelar o funcionamento interno na resposta.
     */
    @ExceptionHandler(Exception::class)
    fun handleUnexpected(ex: Exception): ResponseEntity<ApiError> {
        log.error("Erro inesperado ao tratar o pedido", ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiError(ErrorCode.ERRO_INTERNO, "Ocorreu um erro inesperado. Tenta novamente mais tarde."))
    }

    /** Erros do Spring MVC: mantém o estado HTTP escolhido pelo Spring e troca o corpo. */
    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? = super.handleExceptionInternal(ex, toApiError(ex, statusCode), headers, statusCode, request)

    private fun toApiError(ex: Exception, statusCode: HttpStatusCode): ApiError = when (ex) {
        // @Valid num @RequestBody: uma mensagem por campo, pelo nome do campo no JSON.
        is MethodArgumentNotValidException -> {
            val fields = linkedMapOf<String, String>()
            // Se um campo falhar mais do que uma regra, fica a primeira mensagem.
            ex.bindingResult.fieldErrors.forEach { fields.putIfAbsent(it.field, it.defaultMessage ?: INVALID_VALUE) }
            // Regras sobre o objeto inteiro (não de um campo) passam a ser a mensagem principal.
            val message = ex.bindingResult.globalErrors.firstOrNull()?.defaultMessage ?: INVALID_FIELDS
            ApiError(ErrorCode.VALIDACAO, message, fields)
        }

        // Regras em parâmetros do método (@PathVariable, @RequestParam com @Positive, por exemplo).
        is HandlerMethodValidationException -> {
            val fields = linkedMapOf<String, String>()
            ex.parameterValidationResults.forEach { result ->
                val name = result.methodParameter.parameterName ?: "parametro"
                fields.putIfAbsent(name, result.resolvableErrors.firstOrNull()?.defaultMessage ?: INVALID_VALUE)
            }
            ApiError(ErrorCode.VALIDACAO, INVALID_FIELDS, fields)
        }

        is MissingServletRequestParameterException ->
            ApiError(ErrorCode.VALIDACAO, INVALID_FIELDS, mapOf(ex.parameterName to "Este parâmetro é obrigatório."))

        // Um valor com o tipo errado no endereço, como /api/boards/abc.
        is TypeMismatchException ->
            ApiError(ErrorCode.VALIDACAO, INVALID_FIELDS, mapOf((ex.propertyName ?: "parametro") to INVALID_VALUE))

        // Corpo que não é JSON, ou com um valor que não se converte (por exemplo, prioridade "URGENTE").
        is HttpMessageNotReadableException ->
            ApiError(ErrorCode.PEDIDO_INVALIDO, "O corpo do pedido não é válido.")

        is NoResourceFoundException ->
            ApiError(ErrorCode.NAO_ENCONTRADO, "O endereço pedido não existe.")

        is HttpRequestMethodNotSupportedException ->
            ApiError(ErrorCode.METODO_NAO_PERMITIDO, "Este endereço não aceita o método ${ex.method}.")

        else ->
            if (statusCode.is5xxServerError) {
                log.error("Erro do servidor ao tratar o pedido", ex)
                ApiError(ErrorCode.ERRO_INTERNO, "Ocorreu um erro inesperado. Tenta novamente mais tarde.")
            } else {
                ApiError(ErrorCode.PEDIDO_INVALIDO, "O pedido não é válido.")
            }
    }

    private companion object {
        const val INVALID_FIELDS = "Alguns campos não são válidos."
        const val INVALID_VALUE = "Valor inválido."
    }
}
