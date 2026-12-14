package pt.uptomar.dam2026.flowtask.backend.demo

import java.time.LocalDate
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.FlywayException
import org.hamcrest.Matchers.greaterThanOrEqualTo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import pt.uptomar.dam2026.flowtask.backend.TestcontainersConfiguration
import pt.uptomar.dam2026.flowtask.backend.board.BoardRepository
import pt.uptomar.dam2026.flowtask.backend.event.EventRepository
import pt.uptomar.dam2026.flowtask.backend.task.KanbanColumn
import pt.uptomar.dam2026.flowtask.backend.task.Priority
import pt.uptomar.dam2026.flowtask.backend.task.TaskRepository

/**
 * Issue 1.8: com o perfil demo, os utilizadores de teste têm dados realistas em todos os ecrãs
 * (boards, tarefas e calendário).
 *
 * O perfil diferente faz o Spring criar um contexto e um PostgreSQL só para esta classe, por isso
 * os dados de exemplo não aparecem nos outros testes.
 */
@SpringBootTest(properties = ["DEMO_PASSWORD=${DemoDataTest.PASSWORD}", "DEMO_DATE=2027-01-13"])
@ActiveProfiles("demo")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class DemoDataTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val flyway: Flyway,
    @Autowired private val jdbc: JdbcTemplate,
    @Autowired private val boards: BoardRepository,
    @Autowired private val tasks: TaskRepository,
    @Autowired private val events: EventRepository,
) {

    /** Volta aos dados iniciais, se o teste anterior os tiver criado com outra data ou password. */
    @BeforeEach
    fun resetDemoData() {
        demoFlyway().migrate()
    }

    @Test
    fun `each test user sees boards, tasks and events through the API`() {
        EMAILS.forEach { email ->
            val user = jwt().jwt { it.subject(userId(email).toString()) }

            mockMvc.get("/api/boards") { with(user) }.andExpect {
                status { isOk() }
                jsonPath("$.length()") { value(3) }
                // O primeiro board é o que todos os utilizadores têm (ADR-0010).
                jsonPath("$[0].nome") { value("Pessoal") }
            }
            boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(userId(email)).forEach { board ->
                mockMvc.get("/api/boards/${board.id}/tasks") { with(user) }.andExpect {
                    status { isOk() }
                    jsonPath("$.length()") { value(greaterThanOrEqualTo(3)) }
                }
            }
            // As quatro semanas a seguir à data de referência.
            mockMvc.get("/api/events?de=2027-01-13&ate=2027-02-10") { with(user) }.andExpect {
                status { isOk() }
                jsonPath("$.length()") { value(greaterThanOrEqualTo(5)) }
            }
        }
    }

    @Test
    fun `each test user has tasks in every column and with every priority`() {
        EMAILS.forEach { email ->
            val userTasks = boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(userId(email))
                .flatMap { tasks.findAllByBoardIdAndBoardOwnerIdOrderByCreatedAtAscIdAsc(it.id!!, userId(email)) }
            assertEquals(KanbanColumn.entries.toSet(), userTasks.map { it.kanbanColumn }.toSet())
            assertEquals(Priority.entries.toSet(), userTasks.map { it.priority }.toSet())
        }
    }

    @Test
    fun `the password is saved as a BCrypt hash that Spring Security accepts`() {
        EMAILS.forEach { email ->
            val hash = jdbc.queryForObject("select password_hash from users where email = ?", String::class.java, email)!!
            assertTrue(BCryptPasswordEncoder().matches(PASSWORD, hash))
        }
    }

    @Test
    fun `a new reference date moves the events and resets the data, keeping the users`() {
        val ana = userId("ana.martins@example.com")
        jdbc.update("delete from boards where user_id = ?", ana)

        demoFlyway(date = "2027-03-01").migrate()

        assertEquals(ana, userId("ana.martins@example.com"))
        assertEquals(3, boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(ana).size)
        assertEquals(0, eventsOf(ana, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 28)))
        assertEquals(10, eventsOf(ana, LocalDate.of(2027, 3, 1), LocalDate.of(2027, 4, 4)))
    }

    @Test
    fun `restarting without changes keeps what the test users did`() {
        val ana = userId("ana.martins@example.com")
        jdbc.update("delete from events where user_id = ?", ana)

        demoFlyway().migrate()

        assertEquals(0, jdbc.queryForObject("select count(*) from events where user_id = ?", Int::class.java, ana))
        // Deixa a base de dados como estava para os outros testes.
        demoFlyway(date = "2027-03-01").migrate()
    }

    @Test
    fun `a demo password shorter than 8 characters is refused`() {
        val error = assertFailsWith<FlywayException> { demoFlyway(password = "curta").migrate() }
        assertContains(error.message!!, "A DEMO_PASSWORD tem de ter pelo menos 8 caracteres.")
    }

    @Test
    fun `the backend still starts without the demo profile on the same database`() {
        // Sem a pasta db/demo, a migração dos dados já aplicada não pode contar como um erro.
        Flyway.configure().configuration(flyway.configuration).locations("classpath:db/migration").load().validate()
    }

    /** O Flyway do backend, com a password e a data de referência indicadas. */
    private fun demoFlyway(password: String = PASSWORD, date: String = "2027-01-13"): Flyway =
        Flyway.configure().configuration(flyway.configuration)
            .placeholders(mapOf("demo-password" to password, "demo-date" to date))
            .load()

    private fun userId(email: String): Long =
        jdbc.queryForObject("select id from users where email = ?", Long::class.java, email)!!

    private fun eventsOf(userId: Long, from: LocalDate, to: LocalDate): Int =
        events.findAllByOwnerIdAndDateBetweenOrderByDateAscStartTimeAsc(userId, from, to).size

    companion object {
        /** Só para os testes (a real vem da variável DEMO_PASSWORD); tem plicas, que no SQL são especiais. */
        const val PASSWORD = "password'de'teste"
        private val EMAILS = listOf("ana.martins@example.com", "rui.almeida@example.com")
    }
}
