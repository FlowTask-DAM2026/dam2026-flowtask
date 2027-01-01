package pt.uptomar.dam2026.flowtask.ui.calendar

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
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
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.local.EventEntity
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/**
 * Issue 4.4 (#33): testes de UI da folha de detalhe e do diálogo de confirmação de remoção de evento.
 */
@RunWith(AndroidJUnit4::class)
class EventDetailSheetTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun deletingEventRequiresConfirmationAndRemovesEventFromCalendar() {
        val date = LocalDate.of(2026, 12, 20)
        val gateway = InMemoryEventGateway(
            listOf(
                EventEntity(
                    id = 33L,
                    title = "Defesa intermédia",
                    date = date,
                    startTime = LocalTime.of(14, 0),
                    endTime = LocalTime.of(15, 0),
                    location = "Sala B2.05",
                    description = "Apresentar calendário",
                    createdAt = Instant.EPOCH,
                    updatedAt = Instant.EPOCH,
                ),
            ),
        )

        composeRule.setContent {
            FlowTaskTheme {
                CalendarScreen(eventGateway = gateway, initialDate = date)
            }
        }

        composeRule.onNodeWithTag(CalendarScreenTags.eventCard(33L)).performClick()
        composeRule.onNodeWithText("Apresentar calendário").assertIsDisplayed()

        composeRule.onNodeWithTag(CalendarScreenTags.DETAIL_DELETE_BUTTON).performClick()
        composeRule.onNodeWithText(text(R.string.event_delete_title)).assertIsDisplayed()
        composeRule.onNodeWithTag(CalendarScreenTags.DELETE_CANCEL_BUTTON).performClick()
        composeRule.onNodeWithText("Apresentar calendário").assertIsDisplayed()

        composeRule.onNodeWithTag(CalendarScreenTags.DETAIL_DELETE_BUTTON).performClick()
        composeRule.onNodeWithTag(CalendarScreenTags.DELETE_CONFIRM_BUTTON).performClick()
        composeRule.onNodeWithText("Defesa intermédia").assertDoesNotExist()
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)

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
        override suspend fun deleteEvent(eventId: Long): RepositoryResult<Unit> {
            flow.value = flow.value.filterNot { it.id == eventId }
            return RepositoryResult.Success(Unit)
        }
    }
}
