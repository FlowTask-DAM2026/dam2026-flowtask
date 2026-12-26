package pt.uptomar.dam2026.flowtask.ui.boards

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import pt.uptomar.dam2026.flowtask.R

/** Tags de teste do formulário reutilizável de tarefa (issue #28). */
object TaskFormTags {
    const val TITLE_FIELD = "task_form_title"
    const val DESCRIPTION_FIELD = "task_form_description"
    const val PICK_DATE_BUTTON = "task_form_pick_date"
    const val CLEAR_DATE_BUTTON = "task_form_clear_date"
    const val SAVE_BUTTON = "task_form_save"
}

/** Opção simplificada de board apresentada no seletor do formulário. */
data class BoardOption(
    val id: Long,
    val name: String,
)

enum class TaskFormPriority(@StringRes val labelRes: Int) {
    BAIXA(R.string.task_form_priority_low),
    MEDIA(R.string.task_form_priority_medium),
    ALTA(R.string.task_form_priority_high),
}

enum class TaskFormColumn(@StringRes val labelRes: Int) {
    A_FAZER(R.string.task_form_column_todo),
    EM_CURSO(R.string.task_form_column_in_progress),
    CONCLUIDO(R.string.task_form_column_done),
}

/** Valores do formulário de tarefa, aceites como valores iniciais na edição ou na voz (ADR-0012). */
data class TaskFormValues(
    val boardId: Long? = null,
    val title: String = "",
    val description: String = "",
    val priority: TaskFormPriority = TaskFormPriority.MEDIA,
    val column: TaskFormColumn = TaskFormColumn.A_FAZER,
    val dueDate: LocalDate? = null,
)

data class TaskFormErrors(
    @StringRes val boardError: Int? = null,
    @StringRes val titleError: Int? = null,
    @StringRes val descriptionError: Int? = null,
    @StringRes val dueDateError: Int? = null,
) {
    val hasErrors: Boolean
        get() = boardError != null || titleError != null || descriptionError != null || dueDateError != null
}

/**
 * Regras de validação do formulário de tarefa, idênticas às do backend (ADR-0010, issue #28).
 */
object TaskFormValidation {

    const val MAX_TITLE_LENGTH = 100
    const val MAX_DESCRIPTION_LENGTH = 1000

    fun validate(
        values: TaskFormValues,
        isEditing: Boolean,
        today: LocalDate = LocalDate.now(),
    ): TaskFormErrors {
        val trimmedTitle = values.title.trim()
        val boardError = if (values.boardId == null) R.string.task_form_error_board_required else null
        val titleError = when {
            trimmedTitle.isEmpty() -> R.string.task_form_error_title_required
            trimmedTitle.length > MAX_TITLE_LENGTH -> R.string.task_form_error_title_too_long
            else -> null
        }
        val descriptionError = if (values.description.length > MAX_DESCRIPTION_LENGTH) {
            R.string.task_form_error_description_too_long
        } else {
            null
        }
        val dueDateError = if (!isEditing && values.dueDate != null && values.dueDate.isBefore(today)) {
            R.string.task_form_error_due_date_past
        } else {
            null
        }
        return TaskFormErrors(
            boardError = boardError,
            titleError = titleError,
            descriptionError = descriptionError,
            dueDateError = dueDateError,
        )
    }
}

/**
 * Formulário reutilizável para criar/editar tarefas e confirmar comandos de voz (ADR-0010,
 * ADR-0012, issue #28).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskForm(
    boards: List<BoardOption>,
    initialValues: TaskFormValues = TaskFormValues(boardId = boards.firstOrNull()?.id),
    isEditing: Boolean = false,
    today: LocalDate = LocalDate.now(),
    isSaving: Boolean = false,
    submitLabel: String = stringResource(
        if (isEditing) R.string.task_form_save_edit else R.string.task_form_save_create,
    ),
    onSubmit: (TaskFormValues) -> Unit,
    modifier: Modifier = Modifier,
) {
    var values by remember(initialValues) { mutableStateOf(initialValues) }
    var titleTouched by remember(initialValues) { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val errors = TaskFormValidation.validate(values, isEditing = isEditing, today = today)
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }

    if (showDatePicker) {
        val initialMillis = (values.dueDate ?: today)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            values = values.copy(dueDate = picked)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.task_form_date_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.task_form_date_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = stringResource(R.string.task_form_board_label), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            boards.forEach { board ->
                FilterChip(
                    selected = values.boardId == board.id,
                    onClick = { values = values.copy(boardId = board.id) },
                    enabled = !isSaving,
                    label = { Text(board.name) },
                )
            }
        }
        errors.boardError?.let { errorRes ->
            Text(
                text = stringResource(errorRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        val visibleTitleError = errors.titleError?.takeIf { titleTouched || values.title.isNotEmpty() }
        OutlinedTextField(
            value = values.title,
            onValueChange = {
                titleTouched = true
                values = values.copy(title = it)
            },
            label = { Text(stringResource(R.string.task_form_title_label)) },
            singleLine = true,
            enabled = !isSaving,
            isError = visibleTitleError != null,
            supportingText = visibleTitleError?.let { res -> { Text(stringResource(res)) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TaskFormTags.TITLE_FIELD),
        )

        OutlinedTextField(
            value = values.description,
            onValueChange = { values = values.copy(description = it) },
            label = { Text(stringResource(R.string.task_form_description_label)) },
            minLines = 3,
            enabled = !isSaving,
            isError = errors.descriptionError != null,
            supportingText = errors.descriptionError?.let { res -> { Text(stringResource(res)) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TaskFormTags.DESCRIPTION_FIELD),
        )

        Text(text = stringResource(R.string.task_form_priority_label), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TaskFormPriority.entries.forEach { priority ->
                FilterChip(
                    selected = values.priority == priority,
                    onClick = { values = values.copy(priority = priority) },
                    enabled = !isSaving,
                    label = { Text(stringResource(priority.labelRes)) },
                )
            }
        }

        Text(text = stringResource(R.string.task_form_column_label), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TaskFormColumn.entries.forEach { column ->
                FilterChip(
                    selected = values.column == column,
                    onClick = { values = values.copy(column = column) },
                    enabled = !isSaving,
                    label = { Text(stringResource(column.labelRes)) },
                )
            }
        }

        Text(text = stringResource(R.string.task_form_due_date_label), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { showDatePicker = true },
                enabled = !isSaving,
                modifier = Modifier.testTag(TaskFormTags.PICK_DATE_BUTTON),
            ) {
                val label = values.dueDate?.format(dateFormatter)
                    ?: stringResource(R.string.task_form_due_date_pick)
                Text(label)
            }
            if (values.dueDate != null) {
                TextButton(
                    onClick = { values = values.copy(dueDate = null) },
                    enabled = !isSaving,
                    modifier = Modifier.testTag(TaskFormTags.CLEAR_DATE_BUTTON),
                ) {
                    Text(stringResource(R.string.task_form_due_date_clear))
                }
            }
        }
        if (values.dueDate == null) {
            Text(
                text = stringResource(R.string.task_form_due_date_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        errors.dueDateError?.let { errorRes ->
            Text(
                text = stringResource(errorRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            onClick = {
                titleTouched = true
                if (!errors.hasErrors) {
                    onSubmit(
                        values.copy(
                            title = values.title.trim(),
                            description = values.description.trim(),
                        ),
                    )
                }
            },
            enabled = !isSaving && !errors.hasErrors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TaskFormTags.SAVE_BUTTON),
        ) {
            Text(submitLabel)
        }
    }
}
