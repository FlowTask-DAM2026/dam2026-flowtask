package pt.uptomar.dam2026.flowtask.data.repository

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json
import pt.uptomar.dam2026.flowtask.data.local.EventDao
import pt.uptomar.dam2026.flowtask.data.local.EventEntity
import pt.uptomar.dam2026.flowtask.data.remote.EventApi
import pt.uptomar.dam2026.flowtask.data.remote.EventRequestDto
import pt.uptomar.dam2026.flowtask.data.remote.EventResponseDto
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.remote.RemoteEventType
import pt.uptomar.dam2026.flowtask.data.remote.requireSuccess

/**
 * Contrato de acesso aos eventos do calendário consumido pelos ViewModels (ADR-0008, ADR-0010,
 * ADR-0013, issue #30).
 */
interface EventGateway {
    fun observeEventsInRange(from: LocalDate, to: LocalDate): Flow<List<EventEntity>>

    fun observeEventsForDate(date: LocalDate): Flow<List<EventEntity>>

    fun observeEvent(eventId: Long): Flow<EventEntity?>

    suspend fun refreshEvents(from: LocalDate, to: LocalDate): RepositoryResult<List<EventEntity>>

    suspend fun createEvent(
        title: String,
        date: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime? = null,
        location: String? = null,
        description: String? = null,
        isMeeting: Boolean = false,
    ): RepositoryResult<EventEntity>

    suspend fun updateEvent(
        eventId: Long,
        title: String,
        date: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime? = null,
        location: String? = null,
        description: String? = null,
    ): RepositoryResult<EventEntity>

    suspend fun deleteEvent(eventId: Long): RepositoryResult<Unit>
}

/**
 * Repositório de eventos segundo a abordagem **online primeiro** com cache Room (ADR-0008,
 * issue #30): carrega eventos por intervalo (mês visível), executa criações/edições/remoções
 * primeiro no backend e preserva os eventos em cache quando o dispositivo está sem rede.
 */
class EventRepository(
    private val eventApi: EventApi,
    private val eventDao: EventDao,
    private val json: Json = FlowTaskNetwork.defaultJson,
) : EventGateway {

    override fun observeEventsInRange(from: LocalDate, to: LocalDate): Flow<List<EventEntity>> =
        eventDao.observeInRange(from, to)

    override fun observeEventsForDate(date: LocalDate): Flow<List<EventEntity>> =
        eventDao.observeByDate(date)

    override fun observeEvent(eventId: Long): Flow<EventEntity?> = eventDao.observeById(eventId)

    override suspend fun refreshEvents(
        from: LocalDate,
        to: LocalDate,
    ): RepositoryResult<List<EventEntity>> = runRepositoryCall(json) {
        val entities = eventApi.listEvents(from.toString(), to.toString()).map { it.toEntity() }
        eventDao.replaceInRange(from, to, entities)
        entities
    }

    override suspend fun createEvent(
        title: String,
        date: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime?,
        location: String?,
        description: String?,
        isMeeting: Boolean,
    ): RepositoryResult<EventEntity> = runRepositoryCall(json) {
        val request = EventRequestDto(
            tipo = if (isMeeting) RemoteEventType.REUNIAO else RemoteEventType.EVENTO,
            titulo = title.trim().takeIf { it.isNotEmpty() },
            data = date.toString(),
            horaInicio = startTime.format(TIME_FORMATTER),
            horaFim = endTime?.format(TIME_FORMATTER),
            local = location?.trim()?.takeIf { it.isNotEmpty() },
            descricao = description?.trim()?.takeIf { it.isNotEmpty() },
        )
        val created = eventApi.createEvent(request).toEntity()
        eventDao.upsert(created)
        created
    }

    override suspend fun updateEvent(
        eventId: Long,
        title: String,
        date: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime?,
        location: String?,
        description: String?,
    ): RepositoryResult<EventEntity> = runRepositoryCall(json) {
        val request = EventRequestDto(
            titulo = title.trim(),
            data = date.toString(),
            horaInicio = startTime.format(TIME_FORMATTER),
            horaFim = endTime?.format(TIME_FORMATTER),
            local = location?.trim()?.takeIf { it.isNotEmpty() },
            descricao = description?.trim()?.takeIf { it.isNotEmpty() },
        )
        val updated = eventApi.updateEvent(eventId, request).toEntity()
        eventDao.upsert(updated)
        updated
    }

    override suspend fun deleteEvent(eventId: Long): RepositoryResult<Unit> =
        runRepositoryCall(json) {
            eventApi.deleteEvent(eventId).requireSuccess(json)
            eventDao.deleteById(eventId)
        }

    companion object {
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

/** Implementação provisória sem rede usada em pré-visualizações e testes de navegação. */
object EmptyEventGateway : EventGateway {
    override fun observeEventsInRange(from: LocalDate, to: LocalDate): Flow<List<EventEntity>> = flowOf(emptyList())
    override fun observeEventsForDate(date: LocalDate): Flow<List<EventEntity>> = flowOf(emptyList())
    override fun observeEvent(eventId: Long): Flow<EventEntity?> = flowOf(null)
    override suspend fun refreshEvents(from: LocalDate, to: LocalDate): RepositoryResult<List<EventEntity>> =
        RepositoryResult.Success(emptyList())
    override suspend fun createEvent(
        title: String,
        date: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime?,
        location: String?,
        description: String?,
        isMeeting: Boolean,
    ): RepositoryResult<EventEntity> = RepositoryResult.Error("Sem ligação ao servidor.")
    override suspend fun updateEvent(
        eventId: Long,
        title: String,
        date: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime?,
        location: String?,
        description: String?,
    ): RepositoryResult<EventEntity> = RepositoryResult.Error("Sem ligação ao servidor.")
    override suspend fun deleteEvent(eventId: Long): RepositoryResult<Unit> =
        RepositoryResult.Error("Sem ligação ao servidor.")
}

internal fun EventResponseDto.toEntity(): EventEntity = EventEntity(
    id = id,
    title = titulo,
    date = LocalDate.parse(data),
    startTime = LocalTime.parse(horaInicio),
    endTime = LocalTime.parse(horaFim),
    location = local,
    description = descricao,
    createdAt = Instant.parse(criadoEm),
    updatedAt = Instant.parse(atualizadoEm),
)
