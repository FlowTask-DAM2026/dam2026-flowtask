package pt.uptomar.dam2026.flowtask.backend.event

import java.time.LocalDate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import pt.uptomar.dam2026.flowtask.backend.error.InvalidFieldException
import pt.uptomar.dam2026.flowtask.backend.error.NotFoundException
import pt.uptomar.dam2026.flowtask.backend.user.UserRepository

/**
 * Regras dos eventos do calendário (ADR-0010). Cada método recebe o id do utilizador autenticado
 * e só trabalha com os eventos dele: um evento de outro utilizador dá 404, como se não existisse.
 */
@Service
@Transactional
class EventService(
    private val events: EventRepository,
    private val users: UserRepository,
) {

    /** Os eventos entre [from] e [to], incluindo os dois dias. */
    @Transactional(readOnly = true)
    fun list(ownerId: Long, from: LocalDate, to: LocalDate): List<EventResponse> {
        if (to.isBefore(from)) {
            throw InvalidFieldException("ate", "A data final não pode ser anterior à data inicial.")
        }
        return events.findAllByOwnerIdAndDateBetweenOrderByDateAscStartTimeAsc(ownerId, from, to).map { it.toResponse() }
    }

    @Transactional(readOnly = true)
    fun get(ownerId: Long, id: Long): EventResponse = findOwned(ownerId, id).toResponse()

    // Nos dois métodos seguintes, os "!!" são seguros: o @Valid do controlador já garantiu que o
    // título (ou o tipo reunião), a data e a hora de início existem.

    fun create(ownerId: Long, request: EventRequest): EventResponse {
        val start = request.horaInicio!!
        val event = Event(
            // getReferenceById não vai à base de dados: só é preciso o id do dono para a chave estrangeira.
            owner = users.getReferenceById(ownerId),
            title = request.titleOrDefault()!!,
            date = request.data!!,
            startTime = start,
            endTime = request.endTimeOrDefault(start),
            location = textOrNull(request.local),
            description = textOrNull(request.descricao),
        )
        return events.save(event).toResponse()
    }

    /** Substitui os dados do evento; os campos opcionais em falta voltam ao valor por omissão. */
    fun update(ownerId: Long, id: Long, request: EventRequest): EventResponse {
        val event = findOwned(ownerId, id)
        val start = request.horaInicio!!
        event.title = request.titleOrDefault()!!
        event.date = request.data!!
        event.startTime = start
        event.endTime = request.endTimeOrDefault(start)
        event.location = textOrNull(request.local)
        event.description = textOrNull(request.descricao)
        // saveAndFlush grava já, para a resposta levar a data de atualização nova.
        return events.saveAndFlush(event).toResponse()
    }

    fun delete(ownerId: Long, id: Long) {
        events.delete(findOwned(ownerId, id))
    }

    private fun findOwned(ownerId: Long, id: Long): Event =
        events.findByIdAndOwnerId(id, ownerId) ?: throw NotFoundException("Evento não encontrado.")

    /** Um texto opcional sem espaços nas pontas; vazio é guardado como inexistente. */
    private fun textOrNull(text: String?): String? = text?.trim()?.ifEmpty { null }
}
