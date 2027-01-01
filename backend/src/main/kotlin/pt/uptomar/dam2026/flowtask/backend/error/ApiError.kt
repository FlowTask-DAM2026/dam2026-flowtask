package pt.uptomar.dam2026.flowtask.backend.error

/**
 * Formato único de todas as respostas de erro da API, para a app mostrar mensagens claras.
 *
 * ```json
 * { "codigo": "VALIDACAO", "mensagem": "Alguns campos não são válidos.",
 *   "campos": { "nome": "O nome do board é obrigatório." } }
 * ```
 *
 * @property codigo tipo do erro, para a app decidir o que fazer sem ler a mensagem.
 * @property mensagem texto em português que pode ser mostrado ao utilizador.
 * @property campos mensagem de cada campo inválido, pelo nome do campo no JSON; vazio quando o
 * erro não é de um campo.
 */
data class ApiError(
    val codigo: ErrorCode,
    val mensagem: String,
    val campos: Map<String, String> = emptyMap(),
)

/** Tipos de erro da API. O nome é o valor enviado em `codigo`. */
enum class ErrorCode {
    /** 400: um ou mais campos não passaram na validação (ver `campos`). */
    VALIDACAO,

    /** 400: o pedido está mal formado (JSON inválido, parâmetro com tipo errado...). */
    PEDIDO_INVALIDO,

    /** 401: credenciais inválidas ou sessão expirada/revogada. */
    NAO_AUTENTICADO,

    /** 403: o utilizador não pode fazer esta operação. */
    PROIBIDO,

    /** 404: o recurso não existe ou pertence a outro utilizador. */
    NAO_ENCONTRADO,

    /** 405: o endereço existe, mas não aceita este método HTTP. */
    METODO_NAO_PERMITIDO,

    /** 409: a operação entra em conflito com dados que já existem (por exemplo, um nome repetido). */
    CONFLITO,

    /** 429: limite de utilização de um serviço externo atingido (por exemplo, Groq). */
    LIMITE_ATINGIDO,

    /** 502: falha ao comunicar com um serviço externo (por exemplo, Groq). */
    SERVICO_INDISPONIVEL,

    /** 500: erro inesperado no servidor. */
    ERRO_INTERNO,
}
