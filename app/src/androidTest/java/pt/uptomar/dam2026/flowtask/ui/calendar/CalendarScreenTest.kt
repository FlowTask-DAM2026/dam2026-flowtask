package pt.uptomar.dam2026.flowtask.ui.calendar

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.data.local.EventEntity
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/**
 * Issue 4.2 (#31): testes de UI do ecrã mensal de calendário — eventos aparecem marcados e listados
 * no dia exato ao tocar na respetiva célula.
 */
@RunWith(AndroidJUnit4::class)
class CalendarScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun eventsAppearOnTheirSelectedDayWithMarkerInMonthGrid() {
        val day15 = LocalDate.of(2026, 12, 15)
        val day20 = LocalDate.of(2026, 12, 20)
        val gateway = InMemoryEventGateway(
            listOf(
                EventEntity(
                    id = 1L,
                    title = "Aula DAM",
                    date = day15,
                    startTime = LocalTime.of(14, 0),
                    endTime = LocalTime.of(16, 0),
                    location = "Lab 2",
                    createdAt = Instant.EPOCH,
                    updatedAt = Instant.EPOCH,
                ),
                EventEntity(
                    id = 2L,
                    title = "Reunião final",
                    date = day20,
                    startTime = LocalTime.of(15, 0),
                    endTime = LocalTime.of(16, 0),
                    createdAt = Instant.EPOCH,
                    updatedAt = Instant.EPOCH,
                ),
            ),
        )

        composeRule.setContent {
            FlowTaskTheme {
                CalendarScreen(eventGateway = gateway, initialDate = day15)
            }
        }

        composeRule.onNodeWithTag(CalendarScreenTags.dayMarker(day15)).assertIsDisplayed()
        composeRule.onNodeWithTag(CalendarScreenTags.dayMarker(day20)).assertIsDisplayed()
        composeRule.onNodeWithText("Aula DAM").assertIsDisplayed()
        composeRule.onNodeWithText("Reunião final").assertDoesNotExist()

        composeRule.onNodeWithTag(CalendarScreenTags.dayCell(day20)).performClick()
        composeRule.onNodeWithText("Reunião final").assertIsDisplayed()
        composeRule.onNodeWithText("Aula DAM").assertDoesNotExist()
    }

    private class InMemoryEventGateway(initial: List<EventEntity>) : EventGateway {
        private val flow = MutableStateFlow(initial)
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
        ): RepositoryResult<EventEntity> = RepositoryResult.Error("Não usado")
        override suspend fun deleteEvent(eventId: Long): RepositoryResult<Unit> = RepositoryResult.Success(Unit)
    }
}
