package pt.uptomar.dam2026.flowtask.backend.event

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

// DTOs da API de eventos, separados da entidade [Event]. A API de eventos (issue 1.6) acrescenta
// as regras entre campos: fim posterior ao início e fim por omissão uma hora depois.

/** Corpo do pedido para criar ou editar um evento. */
data class EventRequest(
    @NotBlank(message = "O título é obrigatório.")
    @Size(max = 100, message = "O título tem no máximo 100 caracteres.")
    val titulo: String? = null,

    @NotNull(message = "A data é obrigatória.")
    val data: LocalDate? = null,

    @NotNull(message = "A hora de início é obrigatória.")
    val horaInicio: LocalTime? = null,

    /** Opcional: por omissão, uma hora depois do início. */
    val horaFim: LocalTime? = null,

    @Size(max = 100, message = "O local tem no máximo 100 caracteres.")
    val local: String? = null,

    @Size(max = 1000, message = "A descrição tem no máximo 1000 caracteres.")
    val descricao: String? = null,
)

/** Um evento, tal como a API o devolve. */
data class EventResponse(
    val id: Long,
    val titulo: String,
    val data: LocalDate,
    val horaInicio: LocalTime,
    val horaFim: LocalTime,
    val local: String?,
    val descricao: String?,
    val criadoEm: Instant,
    val atualizadoEm: Instant,
)

/** Converte um evento já gravado na resposta da API. */
fun Event.toResponse() = EventResponse(
    id = id!!,
    titulo = title,
    data = date,
    horaInicio = startTime,
    horaFim = endTime,
    local = location,
    descricao = description,
    criadoEm = createdAt!!,
    atualizadoEm = updatedAt!!,
)
