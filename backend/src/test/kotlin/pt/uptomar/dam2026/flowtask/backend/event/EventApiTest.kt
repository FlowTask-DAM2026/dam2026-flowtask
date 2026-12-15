package pt.uptomar.dam2026.flowtask.backend.event

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.hamcrest.Matchers.endsWith
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.web.servlet.MockHttpServletRequestDsl
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import pt.uptomar.dam2026.flowtask.backend.TestcontainersConfiguration
import pt.uptomar.dam2026.flowtask.backend.user.User
import pt.uptomar.dam2026.flowtask.backend.user.UserRepository

/**
 * Issue 1.6: API REST de eventos. Os eventos são filtrados por intervalo de datas e por
 * utilizador.
 *
 * Corre contra PostgreSQL real e sem transação à volta do teste, como o `BoardApiTest`; os dados
 * são apagados depois de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class EventApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val users: UserRepository,
    @Autowired private val events: EventRepository,
    @Autowired private val jdbc: JdbcTemplate,
) {

    private lateinit var ana: User
    private lateinit var rui: User

    @BeforeEach
    fun createUsers() {
        ana = users.save(User("ana.events@example.pt"))
        rui = users.save(User("rui.events@example.pt"))
    }

    @AfterEach
    fun deleteData() {
        // Apagar os utilizadores apaga em cascata os eventos.
        jdbc.update("delete from users")
    }

    // --- Filtro por intervalo de datas e por utilizador (critério de aceitação) ---

    @Test
    fun `listing returns only the user's events inside the date range, ordered by date and time`() {
        saveEvent(ana, "Véspera", day = 9)
        saveEvent(ana, "Último dia", day = 20)
        saveEvent(ana, "Primeiro dia, tarde", day = 10, hour = 15)
        saveEvent(ana, "Primeiro dia, manhã", day = 10, hour = 9)
        saveEvent(ana, "Dia seguinte", day = 21)
        saveEvent(rui, "Do Rui", day = 15)

        mockMvc.get("/api/events?de=2026-12-10&ate=2026-12-20") { with(asUser(ana)) }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(3) }
            jsonPath("$[0].titulo") { value("Primeiro dia, manhã") }
            jsonPath("$[1].titulo") { value("Primeiro dia, tarde") }
            jsonPath("$[2].titulo") { value("Último dia") }
        }
    }

    @Test
    fun `a single day can be requested`() {
        saveEvent(ana, "Consulta", day = 10)

        mockMvc.get("/api/events?de=2026-12-10&ate=2026-12-10") { with(asUser(ana)) }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
        }
    }

    @Test
    fun `missing, malformed or reversed dates return 400 naming the parameter`() {
        mockMvc.get("/api/events?de=2026-12-10") { with(asUser(ana)) }
            .andExpectFieldError("ate", "Este parâmetro é obrigatório.")
        mockMvc.get("/api/events?de=10/12/2026&ate=2026-12-20") { with(asUser(ana)) }
            .andExpectFieldError("de", "Valor inválido.")
        mockMvc.get("/api/events?de=2026-12-20&ate=2026-12-10") { with(asUser(ana)) }
            .andExpectFieldError("ate", "A data final não pode ser anterior à data inicial.")
    }

    @Test
    fun `a user cannot read, edit or delete another user's event`() {
        val id = saveEvent(rui, "Do Rui", day = 15)

        mockMvc.get("/api/events/$id") { with(asUser(ana)) }.andExpectEventNotFound()
        mockMvc.put("/api/events/$id") {
            with(asUser(ana)); jsonBody("""{ "titulo": "Meu", "data": "2026-12-15", "horaInicio": "10:00" }""")
        }.andExpectEventNotFound()
        mockMvc.delete("/api/events/$id") { with(asUser(ana)) }.andExpectEventNotFound()

        assertEquals("Do Rui", events.findById(id).orElseThrow().title)
    }

    @Test
    fun `an event that does not exist returns 404`() {
        mockMvc.get("/api/events/999999") { with(asUser(ana)) }.andExpectEventNotFound()
    }

    @Test
    fun `requests without authentication are refused`() {
        mockMvc.get("/api/events?de=2026-12-10&ate=2026-12-20").andExpect { status { isUnauthorized() } }
    }

    // --- Criar ---

    @Test
    fun `creating an event returns 201 with the event and its location`() {
        createEvent(
            """
            { "titulo": " Reunião de equipa ", "data": "2026-12-15", "horaInicio": "15:00", "horaFim": "16:30",
              "local": "Sala B2.05", "descricao": "Rever o plano" }
            """,
        ).andExpect {
            status { isCreated() }
            header { string("Location", endsWith("/api/events/${events.findAll().single().id}")) }
            jsonPath("$.titulo") { value("Reunião de equipa") }
            jsonPath("$.data") { value("2026-12-15") }
            jsonPath("$.horaInicio") { value("15:00:00") }
            jsonPath("$.horaFim") { value("16:30:00") }
            jsonPath("$.local") { value("Sala B2.05") }
            jsonPath("$.descricao") { value("Rever o plano") }
            jsonPath("$.criadoEm") { isString() }
            // A resposta não expõe o dono nem outros dados internos.
            jsonPath("$.owner") { doesNotExist() }
        }
    }

    @Test
    fun `without an end time the event lasts one hour`() {
        createEvent("""{ "titulo": "Consulta", "data": "2026-12-15", "horaInicio": "15:00" }""").andExpect {
            status { isCreated() }
            jsonPath("$.horaFim") { value("16:00:00") }
        }
    }

    @Test
    fun `without an end time a late event ends before midnight`() {
        createEvent("""{ "titulo": "Passagem de ano", "data": "2026-12-31", "horaInicio": "23:30" }""").andExpect {
            status { isCreated() }
            jsonPath("$.horaFim") { value("23:59:00") }
        }
    }

    @Test
    fun `a meeting without a title is called Reunião`() {
        createEvent("""{ "tipo": "REUNIAO", "data": "2026-12-15", "horaInicio": "15:00" }""").andExpect {
            status { isCreated() }
            jsonPath("$.titulo") { value("Reunião") }
        }
        createEvent("""{ "tipo": "REUNIAO", "titulo": "Reunião de equipa", "data": "2026-12-15", "horaInicio": "15:00" }""")
            .andExpect {
                status { isCreated() }
                jsonPath("$.titulo") { value("Reunião de equipa") }
            }
    }

    @Test
    fun `other events without a title, and events without date or start time, return 400`() {
        createEvent("""{ "tipo": "EVENTO", "titulo": " " }""").andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.mensagem") { value("Alguns campos não são válidos.") }
            jsonPath("$.campos.titulo") { value("O título é obrigatório.") }
            jsonPath("$.campos.data") { value("A data é obrigatória.") }
            jsonPath("$.campos.horaInicio") { value("A hora de início é obrigatória.") }
        }
    }

    @Test
    fun `an end time equal to or before the start time returns 400 on that field`() {
        listOf("15:00", "14:00").forEach { end ->
            createEvent("""{ "titulo": "Consulta", "data": "2026-12-15", "horaInicio": "15:00", "horaFim": "$end" }""")
                .andExpectFieldError("horaFim", "A hora de fim tem de ser posterior à hora de início.")
        }
        assertEquals(0, events.count())
    }

    // --- Ler, editar e apagar ---

    @Test
    fun `reading an event returns it`() {
        val id = saveEvent(ana, "Consulta", day = 15)

        mockMvc.get("/api/events/$id") { with(asUser(ana)) }.andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id) }
            jsonPath("$.titulo") { value("Consulta") }
        }
    }

    @Test
    fun `editing an event replaces its data`() {
        val id = events.save(
            Event(ana, "Consulta", LocalDate.of(2026, 12, 15), LocalTime.of(9, 0), LocalTime.of(9, 30), "Clínica", "Levar exames"),
        ).id!!

        mockMvc.put("/api/events/$id") {
            with(asUser(ana))
            jsonBody("""{ "titulo": "Dentista", "data": "2026-12-16", "horaInicio": "11:00", "local": " " }""")
        }.andExpect {
            status { isOk() }
            jsonPath("$.titulo") { value("Dentista") }
            jsonPath("$.data") { value("2026-12-16") }
            jsonPath("$.horaInicio") { value("11:00:00") }
            jsonPath("$.horaFim") { value("12:00:00") }
            // Os textos opcionais em branco ou em falta limpam os valores anteriores.
            jsonPath("$.local") { value(null) }
            jsonPath("$.descricao") { value(null) }
        }
    }

    @Test
    fun `editing with an end before the start returns 400 and changes nothing`() {
        val id = saveEvent(ana, "Consulta", day = 15)

        mockMvc.put("/api/events/$id") {
            with(asUser(ana))
            jsonBody("""{ "titulo": "Dentista", "data": "2026-12-16", "horaInicio": "11:00", "horaFim": "10:00" }""")
        }.andExpectFieldError("horaFim", "A hora de fim tem de ser posterior à hora de início.")

        assertEquals("Consulta", events.findById(id).orElseThrow().title)
    }

    @Test
    fun `deleting an event returns 204`() {
        val id = saveEvent(ana, "Consulta", day = 15)

        mockMvc.delete("/api/events/$id") { with(asUser(ana)) }.andExpect { status { isNoContent() } }

        assertTrue(events.findById(id).isEmpty)
    }

    // --- Ajudas ---

    /** Grava um evento de uma hora em dezembro de 2026 e devolve o id. */
    private fun saveEvent(owner: User, title: String, day: Int, hour: Int = 9): Long = events.save(
        Event(owner, title, LocalDate.of(2026, 12, day), LocalTime.of(hour, 0), LocalTime.of(hour + 1, 0)),
    ).id!!

    /** Cria um evento pela API, como a Ana. */
    private fun createEvent(json: String): ResultActionsDsl =
        mockMvc.post("/api/events") { with(asUser(ana)); jsonBody(json) }

    /** JWT simulado do utilizador [user], como o que a fase 2 vai emitir (`sub` = id). */
    private fun asUser(user: User) = jwt().jwt { it.subject(user.id.toString()) }

    private fun MockHttpServletRequestDsl.jsonBody(json: String) {
        contentType = MediaType.APPLICATION_JSON
        content = json
    }

    private fun ResultActionsDsl.andExpectFieldError(field: String, message: String) = andExpect {
        status { isBadRequest() }
        jsonPath("$.codigo") { value("VALIDACAO") }
        jsonPath("$.campos.$field") { value(message) }
    }

    private fun ResultActionsDsl.andExpectEventNotFound() = andExpect {
        status { isNotFound() }
        jsonPath("$.codigo") { value("NAO_ENCONTRADO") }
        jsonPath("$.mensagem") { value("Evento não encontrado.") }
    }
}
