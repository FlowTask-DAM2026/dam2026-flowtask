package pt.uptomar.dam2026.flowtask.ui.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.uptomar.dam2026.flowtask.data.local.EventEntity
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult

/**
 * Issue 4.4 (#33): testes unitários do detalhe, edição e remoção com confirmação de eventos.
 */
class EventDetailViewModelTest {

    @Test
    fun `editing updates event and deleting requires explicit confirmation`() {
        val date = LocalDate.of(2026, 12, 20)
        val initial = EventEntity(
            id = 8L,
            title = "Reunião inicial",
            date = date,
            startTime = LocalTime.of(15, 0),
            endTime = LocalTime.of(16, 0),
            location = "Sala B2.05",
            description = "Alinhar calendário",
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH,
        )
        val gateway = FakeEventGateway(listOf(initial))
        val viewModel = CalendarViewModel(
            gateway = gateway,
            todayProvider = { date },
            initialDate = date,
            externalScope = testScope(),
        )

        viewModel.openEventDetail(initial)
        viewModel.startEditingSelectedEvent()
        viewModel.updateEvent(
            EventFormValues(
                title = "Reunião inicial",
                date = date,
                startTime = LocalTime.of(15, 0),
                endTime = LocalTime.of(16, 30),
                location = "Auditório",
                description = "Alinhar calendário",
            ),
        )
        val updated = viewModel.uiState.value.selectedDayEvents.single()
        assertEquals("Auditório", updated.location)

        viewModel.openEventDetail(updated)
        viewModel.requestDeleteSelectedEvent()
        assertNotNull(viewModel.uiState.value.deleteEventDialog)
        viewModel.dismissDeleteEvent()
        assertEquals(0, gateway.deleteCalls)

        viewModel.requestDeleteSelectedEvent()
        viewModel.confirmDeleteEvent()
        assertEquals(1, gateway.deleteCalls)
        assertNull(viewModel.uiState.value.selectedEvent)
        assertTrue(viewModel.uiState.value.selectedDayEvents.isEmpty())
    }

    private fun testScope() = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private class FakeEventGateway(initial: List<EventEntity>) : EventGateway {
        private val flow = MutableStateFlow(initial)
        var deleteCalls = 0
        override fun observeEventsInRange(from: LocalDate, to: LocalDate): Flow<List<EventEntity>> =
            flow.map { list -> list.filter { !it.date.isBefore(from) && !it.date.isAfter(to) } }
        override fun observeEventsForDate(date: LocalDate): Flow<List<EventEntity>> =
            flow.map { list -> list.filter { it.date == date } }
        override fun observeEvent(eventId: Long): Flow<EventEntity?> =
            flow.map { list -> list.find { it.id == eventId } }
        override suspend fun refreshEvents(from: LocalDate, to: LocalDate): RepositoryResult<List<EventEntity>> =
            RepositoryResult.Success(flow.value)
        override suspend fun createEvent(
            title: String,
            date: LocalDate,
            startTime: LocalTime,
            endTime: LocalTime?,
            location: String?,
            description: String?,
            isMeeting: Boolean,
        ): RepositoryResult<EventEntity> = RepositoryResult.Error("Não usado")
        override suspend fun updateEvent(
            eventId: Long,
            title: String,
            date: LocalDate,
            startTime: LocalTime,
            endTime: LocalTime?,
            location: String?,
            description: String?,
        ): RepositoryResult<EventEntity> {
            val updated = flow.value.first { it.id == eventId }.copy(
                title = title,
                date = date,
                startTime = startTime,
                endTime = endTime ?: EventFormValidation.defaultEndTime(startTime),
                location = location,
                description = description,
            )
            flow.value = flow.value.map { if (it.id == eventId) updated else it }
            return RepositoryResult.Success(updated)
        }
        override suspend fun deleteEvent(eventId: Long): RepositoryResult<Unit> {
            deleteCalls++
            flow.value = flow.value.filterNot { it.id == eventId }
            return RepositoryResult.Success(Unit)
        }
    }
}
