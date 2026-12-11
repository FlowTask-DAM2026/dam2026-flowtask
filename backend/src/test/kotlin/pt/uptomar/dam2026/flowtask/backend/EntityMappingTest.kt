package pt.uptomar.dam2026.flowtask.backend

import jakarta.persistence.EntityManager
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.core.env.Environment
import org.springframework.transaction.annotation.Transactional
import pt.uptomar.dam2026.flowtask.backend.auth.RefreshToken
import pt.uptomar.dam2026.flowtask.backend.auth.RefreshTokenRepository
import pt.uptomar.dam2026.flowtask.backend.board.Board
import pt.uptomar.dam2026.flowtask.backend.board.BoardRepository
import pt.uptomar.dam2026.flowtask.backend.board.toResponse
import pt.uptomar.dam2026.flowtask.backend.event.Event
import pt.uptomar.dam2026.flowtask.backend.event.EventRepository
import pt.uptomar.dam2026.flowtask.backend.event.toResponse
import pt.uptomar.dam2026.flowtask.backend.task.KanbanColumn
import pt.uptomar.dam2026.flowtask.backend.task.Priority
import pt.uptomar.dam2026.flowtask.backend.task.Task
import pt.uptomar.dam2026.flowtask.backend.task.TaskRepository
import pt.uptomar.dam2026.flowtask.backend.task.toResponse
import pt.uptomar.dam2026.flowtask.backend.user.User
import pt.uptomar.dam2026.flowtask.backend.user.UserRepository

/**
 * Issue 1.2: as entidades JPA batem certo com o esquema do Flyway e os repositórios só devolvem
 * dados do próprio utilizador. Corre contra PostgreSQL real; cada teste é desfeito no fim.
 *
 * Depois de gravar, [reload] esvazia a cache do Hibernate, para a leitura vir mesmo da base de
 * dados e não dos objetos que já estão em memória.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
@Transactional
class EntityMappingTest(
    @Autowired private val environment: Environment,
    @Autowired private val entityManager: EntityManager,
    @Autowired private val users: UserRepository,
    @Autowired private val refreshTokens: RefreshTokenRepository,
    @Autowired private val boards: BoardRepository,
    @Autowired private val tasks: TaskRepository,
    @Autowired private val events: EventRepository,
) {

    @Test
    fun `entities validate against the schema (ddl-auto=validate)`() {
        // Se uma entidade não batesse certo com uma tabela, o contexto nem arrancava.
        assertEquals("validate", environment.getProperty("spring.jpa.hibernate.ddl-auto"))
        val mapped = entityManager.metamodel.entities.map { it.javaType }.toSet()
        assertEquals(
            setOf(User::class.java, RefreshToken::class.java, Board::class.java, Task::class.java, Event::class.java),
            mapped,
        )
    }

    @Test
    fun `a user is saved and read back with timestamps`() {
        val id = users.save(User("ana@example.pt", passwordHash = "\$2a\$10\$hash")).id!!
        reload()

        val user = users.findById(id).orElseThrow()
        assertEquals("ana@example.pt", user.email)
        assertEquals("\$2a\$10\$hash", user.passwordHash)
        assertNotNull(user.createdAt)
        assertNotNull(user.updatedAt)
    }

    @Test
    fun `a refresh token is saved and read back`() {
        val ana = users.save(User("ana@example.pt"))
        val expiresAt = Instant.now().plus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MICROS)
        val id = refreshTokens.save(RefreshToken(ana, tokenHash = "abc123", expiresAt = expiresAt)).id!!
        reload()

        val token = refreshTokens.findById(id).orElseThrow()
        assertEquals(ana.id, token.user.id)
        assertEquals("abc123", token.tokenHash)
        assertEquals(expiresAt, token.expiresAt)
        assertNull(token.revokedAt)
    }

    @Test
    fun `a task keeps its board, priority, column and due date`() {
        val board = boards.save(Board(users.save(User("ana@example.pt")), "Escola"))
        val id = tasks.save(
            Task(
                board,
                title = "Estudar arquitetura de software",
                description = "Capítulos 1 a 3",
                priority = Priority.ALTA,
                kanbanColumn = KanbanColumn.EM_CURSO,
                dueDate = LocalDate.of(2027, 1, 8),
            ),
        ).id!!
        reload()

        val response = tasks.findById(id).orElseThrow().toResponse()
        assertEquals(board.id, response.boardId)
        assertEquals("Estudar arquitetura de software", response.titulo)
        assertEquals("Capítulos 1 a 3", response.descricao)
        assertEquals(Priority.ALTA, response.prioridade)
        assertEquals(KanbanColumn.EM_CURSO, response.coluna)
        assertEquals(LocalDate.of(2027, 1, 8), response.dataLimite)
    }

    @Test
    fun `a new task defaults to medium priority in the to-do column`() {
        val board = boards.save(Board(users.save(User("ana@example.pt")), "Escola"))
        val id = tasks.save(Task(board, title = "Rever apontamentos")).id!!
        reload()

        val task = tasks.findById(id).orElseThrow()
        assertEquals(Priority.MEDIA, task.priority)
        assertEquals(KanbanColumn.A_FAZER, task.kanbanColumn)
    }

    @Test
    fun `an event keeps its date, times and location`() {
        val ana = users.save(User("ana@example.pt"))
        val id = events.save(
            Event(
                ana,
                title = "Reunião de equipa",
                date = LocalDate.of(2026, 12, 15),
                startTime = LocalTime.of(15, 0),
                endTime = LocalTime.of(16, 0),
                location = "Sala B2.05",
            ),
        ).id!!
        reload()

        val response = events.findById(id).orElseThrow().toResponse()
        assertEquals("Reunião de equipa", response.titulo)
        assertEquals(LocalDate.of(2026, 12, 15), response.data)
        assertEquals(LocalTime.of(15, 0), response.horaInicio)
        assertEquals(LocalTime.of(16, 0), response.horaFim)
        assertEquals("Sala B2.05", response.local)
    }

    @Test
    fun `boards are only returned to their owner`() {
        val ana = users.save(User("ana@example.pt"))
        val rui = users.save(User("rui@example.pt"))
        val pessoal = boards.save(Board(ana, "Pessoal"))
        val escola = boards.save(Board(ana, "Escola"))
        val ruiBoard = boards.save(Board(rui, "Trabalho"))
        reload()

        assertEquals(listOf("Pessoal", "Escola"), boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(ana.id!!).map { it.name })
        assertEquals("Escola", boards.findByIdAndOwnerId(escola.id!!, ana.id!!)?.name)
        assertNull(boards.findByIdAndOwnerId(ruiBoard.id!!, ana.id!!))
        assertNull(boards.findByIdAndOwnerId(pessoal.id!!, rui.id!!))
    }

    @Test
    fun `tasks are only returned to the owner of their board`() {
        val ana = users.save(User("ana@example.pt"))
        val rui = users.save(User("rui@example.pt"))
        val board = boards.save(Board(ana, "Escola"))
        val task = tasks.save(Task(board, title = "Estudar"))
        reload()

        assertEquals(listOf("Estudar"), tasks.findAllByBoardIdAndBoardOwnerIdOrderByCreatedAtAscIdAsc(board.id!!, ana.id!!).map { it.title })
        assertTrue(tasks.findAllByBoardIdAndBoardOwnerIdOrderByCreatedAtAscIdAsc(board.id!!, rui.id!!).isEmpty())
        assertNotNull(tasks.findByIdAndBoardOwnerId(task.id!!, ana.id!!))
        assertNull(tasks.findByIdAndBoardOwnerId(task.id!!, rui.id!!))
    }

    @Test
    fun `events are filtered by owner and date range, ordered by date and time`() {
        val ana = users.save(User("ana@example.pt"))
        val rui = users.save(User("rui@example.pt"))
        fun event(owner: User, title: String, day: Int, hour: Int) = events.save(
            Event(owner, title, LocalDate.of(2026, 12, day), LocalTime.of(hour, 0), LocalTime.of(hour + 1, 0)),
        )
        event(ana, "Fora do intervalo", day = 1, hour = 9)
        event(ana, "Tarde", day = 15, hour = 15)
        event(ana, "Manhã", day = 15, hour = 9)
        event(ana, "Último dia", day = 20, hour = 10)
        val ruiEvent = event(rui, "Do Rui", day = 15, hour = 11)
        reload()

        val found = events.findAllByOwnerIdAndDateBetweenOrderByDateAscStartTimeAsc(
            ana.id!!, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 20),
        )
        assertEquals(listOf("Manhã", "Tarde", "Último dia"), found.map { it.title })
        assertNull(events.findByIdAndOwnerId(ruiEvent.id!!, ana.id!!))
    }

    @Test
    fun `a board response has the name and timestamps but not the owner`() {
        val board = boards.save(Board(users.save(User("ana@example.pt")), "Pessoal"))
        reload()

        val response = boards.findById(board.id!!).orElseThrow().toResponse()
        assertEquals(board.id, response.id)
        assertEquals("Pessoal", response.nome)
        assertNotNull(response.criadoEm)
        assertNotNull(response.atualizadoEm)
    }

    /** Grava o que está pendente e esvazia a cache, para a próxima leitura ir à base de dados. */
    private fun reload() {
        entityManager.flush()
        entityManager.clear()
    }
}
