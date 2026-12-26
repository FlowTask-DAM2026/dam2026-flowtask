package pt.uptomar.dam2026.flowtask.ui.calendar

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Issue 4.3 (#32): testes de UI do formulário reutilizável de evento. */
@RunWith(AndroidJUnit4::class)
class EventFormTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun blocksSavingWhenEndTimeIsBeforeStartTime() {
        composeRule.setContent {
            FlowTaskTheme {
                EventForm(
                    initialValues = EventFormValues(
                        title = "Reunião",
                        date = LocalDate.of(2026, 12, 16),
                        startTime = LocalTime.of(15, 0),
                        endTime = LocalTime.of(14, 0),
                    ),
                    onSubmit = {},
                )
            }
        }

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.event_form_error_end_before_start))
            .assertIsDisplayed()
        composeRule.onNodeWithTag(EventFormTags.SAVE_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun defaultsEndTimeOneHourAfterStartAndSubmitsValidEvent() {
        var submitted: EventFormValues? = null
        composeRule.setContent {
            FlowTaskTheme {
                EventForm(
                    initialValues = EventFormValues(
                        title = "",
                        date = LocalDate.of(2026, 12, 16),
                        startTime = LocalTime.of(15, 0),
                        endTime = null,
                    ),
                    onSubmit = { submitted = it },
                )
            }
        }

        composeRule.onNodeWithTag(EventFormTags.SAVE_BUTTON).assertIsNotEnabled()
        composeRule.onNodeWithTag(EventFormTags.TITLE_FIELD).performTextInput("Reunião de equipa")
        composeRule.onNodeWithTag(EventFormTags.SAVE_BUTTON).assertIsEnabled().performClick()

        assertEquals("Reunião de equipa", submitted?.title)
        assertEquals(LocalTime.of(16, 0), submitted?.endTime)
    }
}
