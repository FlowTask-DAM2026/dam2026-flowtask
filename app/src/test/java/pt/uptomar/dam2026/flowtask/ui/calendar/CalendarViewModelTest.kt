package pt.uptomar.dam2026.flowtask.ui.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.uptomar.dam2026.flowtask.data.local.EventEntity
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult

/**
 * Issue 4.2 (#31): testes unitários do [CalendarViewModel] e da grelha mensal — os eventos
 * aparecem no dia certo, e a navegação entre meses e o regresso a "Hoje" funcionam corretamente.
 */
class CalendarViewModelTest {

    @Test
    fun `events appear only on their exact date and month navigation returns to today`() {
        val today = LocalDate.of(2026, 12, 15)
        val day15Event = EventEntity(
            id = 1L,
            title = "Reunião DAM",
            date = LocalDate.of(2026, 12, 15),
            startTime = LocalTime.of(15, 0),
            endTime = LocalTime.of(16, 0),
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
        )
        val day20Event = EventEntity(
            id = 2L,
            title = "Entrega fase 4",
            date = LocalDate.of(2026, 12, 20),
            startTime = LocalTime.of(10, 0),
            endTime = LocalTime.of(11, 0),
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
        )
        val janEvent = EventEntity(
            id = 3L,
            title = "Defesa final",
            date = LocalDate.of(2027, 1, 10),
            startTime = LocalTime.of(14, 0),
            endTime = LocalTime.of(15, 0),
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
        )
        val gateway = FakeEventGateway(listOf(day15Event, day20Event, janEvent))
        val viewModel = CalendarViewModel(
            gateway = gateway,
            todayProvider = { today },
            initialDate = today,
            externalScope = testScope(),
        )

        assertEquals(setOf(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 20)), viewModel.uiState.value.datesWithEvents)
        assertEquals(listOf("Reunião DAM"), viewModel.uiState.value.selectedDayEvents.map { it.title })

        viewModel.selectDate(LocalDate.of(2026, 12, 20))
        assertEquals(listOf("Entrega fase 4"), viewModel.uiState.value.selectedDayEvents.map { it.title })

        viewModel.nextMonth()
        assertEquals(YearMonth.of(2027, 1), viewModel.uiState.value.visibleMonth)
        assertEquals(setOf(LocalDate.of(2027, 1, 10)), viewModel.uiState.value.datesWithEvents)

        viewModel.goToToday()
        assertEquals(YearMonth.of(2026, 12), viewModel.uiState.value.visibleMonth)
        assertEquals(today, viewModel.uiState.value.selectedDate)
    }

    @Test
    fun `month grid aligns Monday to Sunday with complete 7-day rows`() {
        val cells = buildMonthCalendarCells(YearMonth.of(2026, 12))
        assertEquals(0, cells.size % 7)
        // 1 de dezembro de 2026 é terça-feira -> 1 espaço vazio antes (segunda-feira).
        assertEquals(null, cells[0])
        assertEquals(LocalDate.of(2026, 12, 1), cells[1])
        assertTrue(cells.contains(LocalDate.of(2026, 12, 31)))
    }

    private fun testScope() = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private class FakeEventGateway(initial: List<EventEntity>) : EventGateway {
        private val flow = MutableStateFlow(initial)
        override fun observeEventsInRange(from: LocalDate, to: LocalDate): Flow<List<EventEntity>> =
            flow.map { list -> list.filter { !it.date.isBefore(from) && !it.date.isAfter(to) } }
        override fun observeEventsForDate(date: LocalDate): Flow<List<EventEntity>> =
            flow.map { list -> list.filter { it.date == date } }
        override fun observeEvent(eventId: Long): Flow<EventEntity?> =
            flow.map { list -> list.find { it.id == eventId } }
        override suspend fun refreshEvents(from: LocalDate, to: LocalDate): RepositoryResult<List<EventEntity>> =
            RepositoryResult.Success(flow.value.filter { !it.date.isBefore(from) && !it.date.isAfter(to) })
        override suspend fun createEvent(
            title: String,
            date: LocalDate,
            startTime: LocalTime,
            endTime: LocalTime?,
            location: String?,
            description: String?,
            isMeeting: Boolean,
        ): RepositoryResult<EventEntity> {
            val entity = EventEntity(
                id = 99L,
                title = title,
                date = date,
                startTime = startTime,
                endTime = endTime ?: EventFormValidation.defaultEndTime(startTime),
                location = location,
                description = description,
                createdAt = Instant.EPOCH,
                updatedAt = Instant.EPOCH,
            )
            flow.value = flow.value + entity
            return RepositoryResult.Success(entity)
        }
        override suspend fun updateEvent(
            eventId: Long,
            title: String,
            date: LocalDate,
            startTime: LocalTime,
            endTime: LocalTime?,
            location: String?,
            description: String?,
        ): RepositoryResult<EventEntity> = RepositoryResult.Error("Não usado")
        override suspend fun deleteEvent(eventId: Long): RepositoryResult<Unit> = RepositoryResult.Success(Unit)
    }
}
