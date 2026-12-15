package pt.uptomar.dam2026.flowtask.ui.boards

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.uptomar.dam2026.flowtask.R

/** Issue 3.5 (#28): validação de criação e edição de tarefas alinhada com as regras do backend. */
class TaskFormValidationTest {

    private val today = LocalDate.of(2026, 12, 15)

    @Test
    fun `rejects missing board, blank title, overly long fields and past due date on create`() {
        val invalid = TaskFormValues(
            boardId = null,
            title = "   ",
            description = "d".repeat(1001),
            dueDate = today.minusDays(1),
        )

        val errors = TaskFormValidation.validate(invalid, isEditing = false, today = today)

        assertTrue(errors.hasErrors)
        assertEquals(R.string.task_form_error_board_required, errors.boardError)
        assertEquals(R.string.task_form_error_title_required, errors.titleError)
        assertEquals(R.string.task_form_error_description_too_long, errors.descriptionError)
        assertEquals(R.string.task_form_error_due_date_past, errors.dueDateError)
    }

    @Test
    fun `rejects title longer than 100 characters and allows past due date when editing`() {
        val longTitle = TaskFormValues(boardId = 1L, title = "t".repeat(101))
        assertEquals(
            R.string.task_form_error_title_too_long,
            TaskFormValidation.validate(longTitle, isEditing = false, today = today).titleError,
        )

        val editingPastTask = TaskFormValues(
            boardId = 1L,
            title = "Tarefa existente",
            dueDate = today.minusDays(3),
        )
        val editErrors = TaskFormValidation.validate(editingPastTask, isEditing = true, today = today)
        assertFalse(editErrors.hasErrors)
        assertNull(editErrors.dueDateError)
    }

    @Test
    fun `accepts valid task with today due date`() {
        val valid = TaskFormValues(
            boardId = 1L,
            title = "Estudar DAM",
            description = "Rever Room e Compose",
            priority = TaskFormPriority.ALTA,
            column = TaskFormColumn.EM_CURSO,
            dueDate = today,
        )

        val errors = TaskFormValidation.validate(valid, isEditing = false, today = today)
        assertFalse(errors.hasErrors)
    }
}
