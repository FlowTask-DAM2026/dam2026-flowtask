package pt.uptomar.dam2026.flowtask.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Issue 3.1 (#24): testes instrumentados dos DAOs de boards, tarefas e eventos contra SQLite em
 * memória, verificando fluxos `Flow`, chaves estrangeiras em cascata, filtros por intervalo de
 * datas e limpeza da cache no logout (ADR-0008, ADR-0010).
 */
@RunWith(AndroidJUnit4::class)
class FlowTaskDatabaseTest {

    private lateinit var database: FlowTaskDatabase
    private lateinit var boardDao: BoardDao
    private lateinit var taskDao: TaskDao
    private lateinit var eventDao: EventDao

    private val baseTime: Instant = Instant.parse("2026-12-14T10:00:00Z")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, FlowTaskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        boardDao = database.boardDao()
        taskDao = database.taskDao()
        eventDao = database.eventDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun boardDaoObservesBoardsInCreationOrderAndPreservesExistingBoardTasksOnRefresh() = runBlocking {
        val second = BoardEntity(2L, "Universidade", baseTime.plusSeconds(60), baseTime.plusSeconds(60))
        val first = BoardEntity(1L, "Pessoal", baseTime, baseTime)
        boardDao.upsertAll(listOf(second, first))

        assertEquals(listOf("Pessoal", "Universidade"), boardDao.observeAll().first().map { it.name })

        val keptTask = TaskEntity(
            id = 10L,
            boardId = 1L,
            title = "Estudar DAM",
            createdAt = baseTime,
            updatedAt = baseTime,
        )
        val cascadedTask = TaskEntity(
            id = 20L,
            boardId = 2L,
            title = "Tarefa do board removido",
            createdAt = baseTime,
            updatedAt = baseTime,
        )
        taskDao.upsertAll(listOf(keptTask, cascadedTask))

        // Atualizar a lista de boards mantendo o board 1 (renomeado) e removendo o board 2:
        val refreshedFirst = first.copy(name = "Pessoal e Casa", updatedAt = baseTime.plusSeconds(120))
        boardDao.replaceAll(listOf(refreshedFirst))

        assertEquals(listOf(refreshedFirst), boardDao.observeAll().first())
        assertEquals(listOf(keptTask), taskDao.observeByBoardId(1L).first())
        assertTrue(taskDao.observeByBoardId(2L).first().isEmpty())
    }

    @Test
    fun taskDaoPersistsEnumsDueDateAndCascadesWhenParentBoardIsDeleted() = runBlocking {
        val board = BoardEntity(1L, "Pessoal", baseTime, baseTime)
        boardDao.upsert(board)

        val task = TaskEntity(
            id = 100L,
            boardId = 1L,
            title = "Preparar relatório",
            description = "Rever ADRs e screenshots",
            priority = Priority.ALTA,
            kanbanColumn = KanbanColumn.EM_CURSO,
            dueDate = LocalDate.of(2027, 1, 5),
            createdAt = baseTime,
            updatedAt = baseTime,
        )
        taskDao.upsert(task)

        assertEquals(task, taskDao.observeById(100L).first())

        boardDao.deleteById(1L)

        assertNull(taskDao.observeById(100L).first())
        assertTrue(taskDao.observeByBoardId(1L).first().isEmpty())
    }

    @Test
    fun eventDaoFiltersByDateRangeAndOrdersByDateThenStartTime() = runBlocking {
        val beforeRange = EventEntity(
            id = 1L,
            title = "Antes",
            date = LocalDate.of(2026, 12, 10),
            startTime = LocalTime.of(10, 0),
            endTime = LocalTime.of(11, 0),
            createdAt = baseTime,
            updatedAt = baseTime,
        )
        val afternoon = EventEntity(
            id = 2L,
            title = "Reunião de equipa",
            date = LocalDate.of(2026, 12, 15),
            startTime = LocalTime.of(15, 0),
            endTime = LocalTime.of(16, 0),
            location = "Sala O203",
            createdAt = baseTime,
            updatedAt = baseTime,
        )
        val morning = EventEntity(
            id = 3L,
            title = "Aula de DAM",
            date = LocalDate.of(2026, 12, 15),
            startTime = LocalTime.of(9, 30),
            endTime = LocalTime.of(11, 30),
            createdAt = baseTime,
            updatedAt = baseTime,
        )
        val afterRange = EventEntity(
            id = 4L,
            title = "Depois",
            date = LocalDate.of(2026, 12, 25),
            startTime = LocalTime.of(10, 0),
            endTime = LocalTime.of(11, 0),
            createdAt = baseTime,
            updatedAt = baseTime,
        )
        eventDao.upsertAll(listOf(beforeRange, afternoon, morning, afterRange))

        val inRange = eventDao.observeInRange(
            from = LocalDate.of(2026, 12, 14),
            to = LocalDate.of(2026, 12, 20),
        ).first()

        assertEquals(listOf(morning, afternoon), inRange)
    }

    @Test
    fun clearCacheRemovesBoardsTasksAndEventsOnLogout() = runBlocking {
        boardDao.upsert(BoardEntity(1L, "Pessoal", baseTime, baseTime))
        taskDao.upsert(
            TaskEntity(
                id = 1L,
                boardId = 1L,
                title = "Tarefa",
                createdAt = baseTime,
                updatedAt = baseTime,
            ),
        )
        eventDao.upsert(
            EventEntity(
                id = 1L,
                title = "Evento",
                date = LocalDate.of(2026, 12, 15),
                startTime = LocalTime.of(14, 0),
                endTime = LocalTime.of(15, 0),
                createdAt = baseTime,
                updatedAt = baseTime,
            ),
        )

        database.clearCache()

        assertTrue(boardDao.observeAll().first().isEmpty())
        assertTrue(taskDao.observeByBoardId(1L).first().isEmpty())
        assertTrue(
            eventDao.observeInRange(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)).first().isEmpty(),
        )
    }
}
