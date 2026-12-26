package pt.uptomar.dam2026.flowtask.backend

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.MigrationState
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional

/**
 * Issue 1.1: as migrações Flyway criam do zero o esquema do ADR-0010, com as restrições na
 * própria base de dados.
 *
 * Usa SQL direto (sem entidades) para testar o esquema e não o mapeamento. Cada teste corre numa
 * transação desfeita no fim, por isso os dados não passam para o teste seguinte. Tem as mesmas
 * anotações que [HealthAndSecurityTest] para partilharem o mesmo contexto e o mesmo contentor.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
@Transactional
class SchemaMigrationTest(
    @Autowired private val flyway: Flyway,
    @Autowired private val jdbc: JdbcTemplate,
) {

    @Test
    fun `migrations run from scratch on an empty database`() {
        // O Testcontainers cria uma base de dados vazia; o Flyway aplicou tudo no arranque.
        val applied = flyway.info().applied()
        assertTrue(applied.isNotEmpty())
        assertTrue(applied.all { it.state == MigrationState.SUCCESS })
        assertTrue(flyway.info().pending().isEmpty())
    }

    @Test
    fun `the schema has the tables of ADR-0010 and the refresh tokens of ADR-0007`() {
        val tables = jdbc.queryForList(
            "select table_name from information_schema.tables where table_schema = 'public'",
            String::class.java,
        )
        assertTrue(tables.containsAll(listOf("users", "refresh_tokens", "boards", "tasks", "events")))
    }

    @Test
    fun `user email is unique ignoring case`() {
        insertUser("ana@example.pt")
        assertRejected { insertUser("Ana@Example.PT") }
    }

    @Test
    fun `board name is unique per user ignoring case`() {
        val ana = insertUser("ana@example.pt")
        insertBoard(ana, "Escola")
        assertRejected { insertBoard(ana, "escola") }
    }

    @Test
    fun `two users can have boards with the same name`() {
        insertBoard(insertUser("ana@example.pt"), "Pessoal")
        insertBoard(insertUser("rui@example.pt"), "Pessoal")
    }

    @Test
    fun `board name is required and has at most 50 characters`() {
        val ana = insertUser("ana@example.pt")
        insertBoard(ana, "a".repeat(50))
        assertRejected { insertBoard(ana, "b".repeat(51)) }
    }

    @Test
    fun `board name cannot be blank`() {
        val ana = insertUser("ana@example.pt")
        assertRejected { insertBoard(ana, "   ") }
    }

    @Test
    fun `deleting a board deletes its tasks`() {
        val board = insertBoard(insertUser("ana@example.pt"), "Escola")
        insertTask(board, "Estudar para o exame")
        insertTask(board, "Entregar o relatório")

        jdbc.update("delete from boards where id = ?", board)

        assertEquals(0, countTasks(board))
    }

    @Test
    fun `a new task is medium priority and in the to-do column by default`() {
        val board = insertBoard(insertUser("ana@example.pt"), "Escola")
        // Sem as colunas priority e kanban_column, para valerem os defaults do esquema.
        val task = jdbc.queryForObject(
            "insert into tasks (board_id, title) values (?, 'Estudar') returning id",
            Long::class.java, board,
        )

        val row = jdbc.queryForMap("select priority, kanban_column from tasks where id = ?", task)

        assertEquals("MEDIA", row["priority"])
        assertEquals("A_FAZER", row["kanban_column"])
    }

    @Test
    fun `task priority only accepts BAIXA, MEDIA and ALTA`() {
        val board = insertBoard(insertUser("ana@example.pt"), "Escola")
        listOf("BAIXA", "MEDIA", "ALTA").forEach { insertTask(board, "Tarefa $it", priority = it) }
        assertRejected { insertTask(board, "Tarefa urgente", priority = "URGENTE") }
    }

    @Test
    fun `task column only accepts A_FAZER, EM_CURSO and CONCLUIDO`() {
        val board = insertBoard(insertUser("ana@example.pt"), "Escola")
        listOf("A_FAZER", "EM_CURSO", "CONCLUIDO").forEach { insertTask(board, "Tarefa $it", column = it) }
        assertRejected { insertTask(board, "Tarefa arquivada", column = "ARQUIVADO") }
    }

    @Test
    fun `task title is required and has at most 100 characters`() {
        val board = insertBoard(insertUser("ana@example.pt"), "Escola")
        insertTask(board, "t".repeat(100))
        assertRejected { insertTask(board, "t".repeat(101)) }
    }

    @Test
    fun `task description has at most 1000 characters`() {
        val board = insertBoard(insertUser("ana@example.pt"), "Escola")
        insertTask(board, "Estudar", description = "d".repeat(1000))
        assertRejected { insertTask(board, "Rever", description = "d".repeat(1001)) }
    }

    @Test
    fun `event end time must be after the start time`() {
        val ana = insertUser("ana@example.pt")
        insertEvent(ana, start = "15:00", end = "16:00")
        assertRejected { insertEvent(ana, start = "15:00", end = "14:00") }
    }

    @Test
    fun `event end time cannot be equal to the start time`() {
        val ana = insertUser("ana@example.pt")
        assertRejected { insertEvent(ana, start = "15:00", end = "15:00") }
    }

    @Test
    fun `deleting a user deletes their boards, tasks, events and refresh tokens`() {
        val ana = insertUser("ana@example.pt")
        val board = insertBoard(ana, "Escola")
        insertTask(board, "Estudar")
        insertEvent(ana, start = "09:00", end = "10:00")
        jdbc.update(
            "insert into refresh_tokens (user_id, token_hash, expires_at) values (?, 'hash', now() + interval '30 days')",
            ana,
        )

        jdbc.update("delete from users where id = ?", ana)

        listOf("boards", "events", "refresh_tokens").forEach { table ->
            assertEquals(0, jdbc.queryForObject("select count(*) from $table where user_id = ?", Int::class.java, ana))
        }
        assertEquals(0, countTasks(board))
    }

    @Test
    fun `created_at and updated_at are filled in by default`() {
        val ana = insertUser("ana@example.pt")
        val row = jdbc.queryForMap("select created_at, updated_at from users where id = ?", ana)
        assertTrue(row["created_at"] != null && row["updated_at"] != null)
    }

    // --- Ajudas para inserir linhas mínimas em SQL ---

    private fun insertUser(email: String): Long =
        jdbc.queryForObject("insert into users (email) values (?) returning id", Long::class.java, email)!!

    private fun insertBoard(userId: Long, name: String): Long =
        jdbc.queryForObject(
            "insert into boards (user_id, name) values (?, ?) returning id",
            Long::class.java, userId, name,
        )!!

    private fun insertTask(
        boardId: Long,
        title: String,
        description: String? = null,
        priority: String? = null,
        column: String? = null,
    ): Long =
        // coalesce: se o valor não for dado, fica o default da coluna, como num insert sem ela.
        jdbc.queryForObject(
            """
            insert into tasks (board_id, title, description, priority, kanban_column)
            values (?, ?, ?, coalesce(?, 'MEDIA'), coalesce(?, 'A_FAZER'))
            returning id
            """.trimIndent(),
            Long::class.java, boardId, title, description, priority, column,
        )!!

    private fun insertEvent(userId: Long, start: String, end: String): Long =
        jdbc.queryForObject(
            """
            insert into events (user_id, title, event_date, start_time, end_time)
            values (?, 'Reunião de equipa', current_date, ?::time, ?::time)
            returning id
            """.trimIndent(),
            Long::class.java, userId, start, end,
        )!!

    private fun countTasks(boardId: Long): Int =
        jdbc.queryForObject("select count(*) from tasks where board_id = ?", Int::class.java, boardId)!!

    /** A base de dados recusa a operação por violar uma restrição do esquema. */
    private fun assertRejected(block: () -> Unit) {
        assertFailsWith<DataIntegrityViolationException> { block() }
    }
}
