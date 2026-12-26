package pt.uptomar.dam2026.flowtask.backend.event

import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

// DTOs da API de eventos, separados da entidade [Event].

/**
 * Tipo de evento indicado no pedido. Só serve para escolher o título por omissão e não é guardado:
 * uma reunião é um evento como os outros (ADR-0010).
 */
enum class EventType { EVENTO, REUNIAO }

/**
 * Corpo de `POST /api/events` e `PUT /api/events/{id}`. As regras que dependem de dois campos
 * (título obrigatório exceto numa reunião, fim posterior ao início) estão no [ValidEventRequest].
 */
@ValidEventRequest
data class EventRequest(
    /** Opcional; com `REUNIAO`, o título pode faltar e fica "Reunião". */
    val tipo: EventType? = null,

    @Size(max = 100, message = "O título tem no máximo 100 caracteres.")
    val titulo: String? = null,

    @NotNull(message = "A data é obrigatória.")
    val data: LocalDate? = null,

    @NotNull(message = "A hora de início é obrigatória.")
    val horaInicio: LocalTime? = null,

    /** Opcional: por omissão, uma hora depois do início (ver [endTimeOrDefault]). */
    val horaFim: LocalTime? = null,

    @Size(max = 100, message = "O local tem no máximo 100 caracteres.")
    val local: String? = null,

    @Size(max = 1000, message = "A descrição tem no máximo 1000 caracteres.")
    val descricao: String? = null,
) {
    /** O título a guardar, sem espaços nas pontas; `null` se faltar e o evento não for uma reunião. */
    fun titleOrDefault(): String? = when {
        !titulo.isNullOrBlank() -> titulo.trim()
        tipo == EventType.REUNIAO -> "Reunião"
        else -> null
    }

    /**
     * A hora de fim a guardar: a do pedido ou, se faltar, uma hora depois de [start]. Um evento
     * acaba no próprio dia, por isso a partir das 23:00 o fim por omissão é às 23:59.
     */
    fun endTimeOrDefault(start: LocalTime): LocalTime = when {
        horaFim != null -> horaFim
        start >= LocalTime.of(23, 0) -> LocalTime.of(23, 59)
        else -> start.plusHours(1)
    }
}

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
