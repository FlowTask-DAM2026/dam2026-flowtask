package pt.uptomar.dam2026.flowtask.ui.boards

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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Issue 3.5 (#28): testes de UI do formulário reutilizável de tarefa (criar, editar e validação). */
@RunWith(AndroidJUnit4::class)
class TaskFormTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val boards = listOf(BoardOption(1L, "Pessoal"), BoardOption(2L, "Kanban"))
    private val today = LocalDate.of(2026, 12, 15)

    @Test
    fun disablesSaveUntilValidAndSubmitsTrimmedValues() {
        var submitted: TaskFormValues? = null
        composeRule.setContent {
            FlowTaskTheme {
                TaskForm(
                    boards = boards,
                    today = today,
                    onSubmit = { submitted = it },
                )
            }
        }

        composeRule.onNodeWithTag(TaskFormTags.SAVE_BUTTON).assertIsNotEnabled()
        composeRule.onNodeWithTag(TaskFormTags.TITLE_FIELD).performTextInput("  Preparar apresentação  ")
        composeRule.onNodeWithTag(TaskFormTags.SAVE_BUTTON).assertIsEnabled().performClick()

        assertEquals("Preparar apresentação", submitted?.title)
        assertEquals(1L, submitted?.boardId)
    }

    @Test
    fun showsPastDueDateErrorAndDisablesSaveOnCreate() {
        composeRule.setContent {
            FlowTaskTheme {
                TaskForm(
                    boards = boards,
                    initialValues = TaskFormValues(
                        boardId = 1L,
                        title = "Tarefa",
                        dueDate = today.minusDays(1),
                    ),
                    isEditing = false,
                    today = today,
                    onSubmit = {},
                )
            }
        }

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.task_form_error_due_date_past))
            .assertIsDisplayed()
        composeRule.onNodeWithTag(TaskFormTags.SAVE_BUTTON).assertIsNotEnabled()
    }
}
