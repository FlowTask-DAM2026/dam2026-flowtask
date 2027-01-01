package pt.uptomar.dam2026.flowtask.data.repository

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pt.uptomar.dam2026.flowtask.data.local.EventDao
import pt.uptomar.dam2026.flowtask.data.local.EventEntity
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.remote.InMemoryAuthTokenProvider

/**
 * Issue 4.1 (#30): testa o [EventRepository] online-primeiro contra servidor HTTP real — eventos
 * já carregados mantêm-se visíveis sem rede e criar/editar/apagar sincronizam com o Room.
 */
class EventRepositoryTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private lateinit var eventDao: FakeEventDao

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        baseUrl = "http://127.0.0.1:${server.address.port}/"
        eventDao = FakeEventDao()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `viewed events remain visible offline and mutations follow online-first rule`() = runBlocking {
        val from = LocalDate.of(2026, 12, 1)
        val to = LocalDate.of(2026, 12, 31)

        server.createContext("/api/events") { exchange ->
            when (exchange.requestMethod) {
                "GET" -> exchange.sendJson(
                    200,
                    """
                    [
                      {
                        "id": 1,
                        "titulo": "Reunião de equipa",
                        "data": "2026-12-20",
                        "horaInicio": "15:00:00",
                        "horaFim": "16:00:00",
                        "local": "Sala B2.05",
                        "descricao": "Rever Fase 4",
                        "criadoEm": "2026-12-01T10:00:00Z",
                        "atualizadoEm": "2026-12-01T10:00:00Z"
                      }
                    ]
                    """,
                )

                "POST" -> exchange.sendJson(
                    201,
                    """
                    {
                      "id": 2,
                      "titulo": "Defesa DAM",
                      "data": "2026-12-28",
                      "horaInicio": "10:00:00",
                      "horaFim": "11:00:00",
                      "local": "Auditório",
                      "descricao": null,
                      "criadoEm": "2026-12-10T10:00:00Z",
                      "atualizadoEm": "2026-12-10T10:00:00Z"
                    }
                    """,
                )
            }
        }
        server.createContext("/api/events/2") { exchange ->
            when (exchange.requestMethod) {
                "PUT" -> exchange.sendJson(
                    200,
                    """
                    {
                      "id": 2,
                      "titulo": "Defesa DAM final",
                      "data": "2026-12-28",
                      "horaInicio": "10:00:00",
                      "horaFim": "11:30:00",
                      "local": "Auditório",
                      "descricao": "Com slides",
                      "criadoEm": "2026-12-10T10:00:00Z",
                      "atualizadoEm": "2026-12-10T11:00:00Z"
                    }
                    """,
                )

                "DELETE" -> {
                    exchange.sendResponseHeaders(204, -1)
                    exchange.close()
                }
            }
        }
        server.start()

        val onlineNetwork = createNetwork(baseUrl)
        val onlineRepo = EventRepository(onlineNetwork.eventApi, eventDao, onlineNetwork.json)

        assertTrue(onlineRepo.refreshEvents(from, to) is RepositoryResult.Success)
        assertEquals(listOf("Reunião de equipa"), onlineRepo.observeEventsInRange(from, to).first().map { it.title })

        // Sem rede: refresh devolve erro offline mas os eventos vistos permanecem na cache.
        val closedPort = ServerSocket(0).use { it.localPort }
        val offlineNetwork = createNetwork("http://127.0.0.1:$closedPort/")
        val offlineRepo = EventRepository(offlineNetwork.eventApi, eventDao, offlineNetwork.json)

        val offlineError = offlineRepo.refreshEvents(from, to)
        assertTrue(offlineError is RepositoryResult.Error && offlineError.isOffline)
        assertEquals(
            listOf("Reunião de equipa"),
            offlineRepo.observeEventsForDate(LocalDate.of(2026, 12, 20)).first().map { it.title },
        )

        // Criar, editar e apagar online-primeiro.
        assertTrue(
            onlineRepo.createEvent(
                title = "Defesa DAM",
                date = LocalDate.of(2026, 12, 28),
                startTime = LocalTime.of(10, 0),
                endTime = LocalTime.of(11, 0),
                location = "Auditório",
            ) is RepositoryResult.Success,
        )
        assertEquals(2, onlineRepo.observeEventsInRange(from, to).first().size)

        assertTrue(
            onlineRepo.updateEvent(
                eventId = 2L,
                title = "Defesa DAM final",
                date = LocalDate.of(2026, 12, 28),
                startTime = LocalTime.of(10, 0),
                endTime = LocalTime.of(11, 30),
                location = "Auditório",
                description = "Com slides",
            ) is RepositoryResult.Success,
        )
        assertEquals("Defesa DAM final", onlineRepo.observeEvent(2L).first()?.title)

        assertTrue(onlineRepo.deleteEvent(2L) is RepositoryResult.Success)
        assertEquals(1, onlineRepo.observeEventsInRange(from, to).first().size)
    }

    private fun createNetwork(url: String) = FlowTaskNetwork(
        baseUrl = url,
        tokenProvider = InMemoryAuthTokenProvider(initialAccessToken = "jwt-test"),
        enableDebugLogging = false,
        timeoutSeconds = 2L,
    )

    private fun HttpExchange.sendJson(status: Int, body: String) {
        val bytes = body.trimIndent().toByteArray(StandardCharsets.UTF_8)
        responseHeaders.add("Content-Type", "application/json; charset=UTF-8")
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
        close()
    }

    private class FakeEventDao : EventDao {
        private val items = MutableStateFlow<List<EventEntity>>(emptyList())

        override fun observeInRange(from: LocalDate, to: LocalDate): Flow<List<EventEntity>> =
            items.map { list ->
                list.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
                    .sortedWith(compareBy<EventEntity> { it.date }.thenBy { it.startTime }.thenBy { it.id })
            }

        override fun observeByDate(date: LocalDate): Flow<List<EventEntity>> =
            items.map { list ->
                list.filter { it.date == date }.sortedWith(compareBy<EventEntity> { it.startTime }.thenBy { it.id })
            }

        override fun observeById(id: Long): Flow<EventEntity?> = items.map { list -> list.find { it.id == id } }

        override suspend fun upsert(event: EventEntity) {
            items.value = items.value.filterNot { it.id == event.id } + event
        }

        override suspend fun upsertAll(events: List<EventEntity>) {
            val map = items.value.associateBy { it.id }.toMutableMap()
            events.forEach { map[it.id] = it }
            items.value = map.values.toList()
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun deleteInRangeNotIn(from: LocalDate, to: LocalDate, keepIds: List<Long>) {
            items.value = items.value.filterNot { !it.date.isBefore(from) && !it.date.isAfter(to) && it.id !in keepIds }
        }

        override suspend fun deleteInRange(from: LocalDate, to: LocalDate) {
            items.value = items.value.filterNot { !it.date.isBefore(from) && !it.date.isAfter(to) }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }
}
