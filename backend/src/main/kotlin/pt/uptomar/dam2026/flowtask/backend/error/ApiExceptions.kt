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
