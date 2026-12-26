package pt.uptomar.dam2026.flowtask.backend.error

import org.springframework.http.HttpStatus

/**
 * Erro esperado da API, lançado pelos serviços e convertido em [ApiError] pelo
 * [ApiExceptionHandler]. A [message] é mostrada ao utilizador, por isso é escrita em português.
 */
open class ApiException(
    val status: HttpStatus,
    val codigo: ErrorCode,
    override val message: String,
    /** Mensagem de cada campo inválido, pelo nome do campo no JSON. */
    val campos: Map<String, String> = emptyMap(),
) : RuntimeException(message)

/** 401: credenciais incorretas ou token expirado/revogado. */
class UnauthorizedException(message: String) :
    ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.NAO_AUTENTICADO, message)

/**
 * 400: um campo não cumpre uma regra que as anotações do Bean Validation não exprimem, por exemplo
 * por só valer ao criar. A resposta é igual à de um campo recusado pelo `@Valid`.
 */
class InvalidFieldException(campo: String, mensagem: String) :
    ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDACAO, "Alguns campos não são válidos.", mapOf(campo to mensagem))

/**
 * 404: o recurso não existe. Também se usa quando pertence a outro utilizador, para não revelar
 * que existe (ADR-0007).
 */
class NotFoundException(message: String) : ApiException(HttpStatus.NOT_FOUND, ErrorCode.NAO_ENCONTRADO, message)

/** 409: a operação entra em conflito com dados existentes, como um nome de board repetido. */
class ConflictException(message: String) : ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLITO, message)

/** 413: o ficheiro enviado excede o tamanho máximo aceite pelo endpoint. */
class PayloadTooLargeException(message: String) :
    ApiException(HttpStatus.valueOf(413), ErrorCode.PEDIDO_INVALIDO, message)

/** 429: limite de pedidos atingido num serviço externo (ex.: quota da Groq, ADR-0005). */
class TooManyRequestsException(message: String) :
    ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.LIMITE_ATINGIDO, message)

/** 502: falha ou indisponibilidade ao contactar um serviço externo (ex.: Groq, ADR-0005). */
class BadGatewayException(message: String) :
    ApiException(HttpStatus.BAD_GATEWAY, ErrorCode.SERVICO_INDISPONIVEL, message)
