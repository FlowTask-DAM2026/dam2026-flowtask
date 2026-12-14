package pt.uptomar.dam2026.flowtask.backend.board

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant

// DTOs da API de boards: o JSON que a app envia e recebe, separado da entidade [Board].
// Os nomes das propriedades são os do JSON, em português como o resto da API.

/** Corpo de `POST /api/boards` e `PUT /api/boards/{id}`. */
data class BoardRequest(
    // Nullable para um campo em falta chegar à validação, com mensagem própria, em vez de
    // falhar na leitura do JSON. Depois de validado nunca é null.
    @NotBlank(message = "O nome do board é obrigatório.")
    @Size(max = 50, message = "O nome do board tem no máximo 50 caracteres.")
    val nome: String? = null,
)

/** Um board, tal como a API o devolve. */
data class BoardResponse(
    val id: Long,
    val nome: String,
    val criadoEm: Instant,
    val atualizadoEm: Instant,
)

/** Converte um board já gravado (com id e datas preenchidos) na resposta da API. */
fun Board.toResponse() = BoardResponse(
    id = id!!,
    nome = name,
    criadoEm = createdAt!!,
    atualizadoEm = updatedAt!!,
)
