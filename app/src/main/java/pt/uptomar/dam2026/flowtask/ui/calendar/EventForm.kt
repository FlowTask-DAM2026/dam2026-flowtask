package pt.uptomar.dam2026.flowtask.ui.calendar

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import pt.uptomar.dam2026.flowtask.R

/** Tags de teste do formulário reutilizável de evento (issue #32). */
object EventFormTags {
    const val TITLE_FIELD = "event_form_title"
    const val DATE_BUTTON = "event_form_date"
    const val START_TIME_BUTTON = "event_form_start_time"
    const val END_TIME_BUTTON = "event_form_end_time"
    const val LOCATION_FIELD = "event_form_location"
    const val DESCRIPTION_FIELD = "event_form_description"
    const val SAVE_BUTTON = "event_form_save"
}

/** Valores do formulário de evento, aceites como valores iniciais na edição ou na voz (ADR-0012). */
data class EventFormValues(
    val title: String = "",
    val date: LocalDate? = LocalDate.now(),
    val startTime: LocalTime? = LocalTime.of(9, 0),
    val endTime: LocalTime? = startTime?.let(EventFormValidation::defaultEndTime),
    val location: String = "",
    val description: String = "",
)

data class EventFormErrors(
    @StringRes val titleError: Int? = null,
    @StringRes val dateError: Int? = null,
    @StringRes val startTimeError: Int? = null,
    @StringRes val endTimeError: Int? = null,
    @StringRes val locationError: Int? = null,
    @StringRes val descriptionError: Int? = null,
) {
    val hasErrors: Boolean
        get() = titleError != null ||
            dateError != null ||
            startTimeError != null ||
            endTimeError != null ||
            locationError != null ||
            descriptionError != null
}

/**
 * Regras de validação e valores por omissão do formulário de evento, alinhados com o backend
 * (ADR-0010, issue #32).
 */
object EventFormValidation {

    const val MAX_TITLE_LENGTH = 100
    const val MAX_LOCATION_LENGTH = 100
    const val MAX_DESCRIPTION_LENGTH = 1000

    /** Hora de fim por omissão = início + 1 hora (limitada a 23:59 no próprio dia). */
    fun defaultEndTime(startTime: LocalTime): LocalTime =
        if (startTime >= LocalTime.of(23, 0)) LocalTime.of(23, 59) else startTime.plusHours(1)

    fun validate(values: EventFormValues): EventFormErrors {
        val trimmedTitle = values.title.trim()
        val titleError = when {
            trimmedTitle.isEmpty() -> R.string.event_form_error_title_required
            trimmedTitle.length > MAX_TITLE_LENGTH -> R.string.event_form_error_title_too_long
            else -> null
        }
        val dateError = if (values.date == null) R.string.event_form_error_date_required else null
        val startTimeError = if (values.startTime == null) R.string.event_form_error_start_time_required else null
        val effectiveEnd = values.endTime ?: values.startTime?.let(::defaultEndTime)
        val endTimeError = if (values.startTime != null && effectiveEnd != null && !effectiveEnd.isAfter(values.startTime)) {
            R.string.event_form_error_end_before_start
        } else {
            null
        }
        val locationError = if (values.location.trim().length > MAX_LOCATION_LENGTH) {
            R.string.event_form_error_location_too_long
        } else {
            null
        }
        val descriptionError = if (values.description.length > MAX_DESCRIPTION_LENGTH) {
            R.string.event_form_error_description_too_long
        } else {
            null
        }
        return EventFormErrors(
            titleError = titleError,
            dateError = dateError,
            startTimeError = startTimeError,
            endTimeError = endTimeError,
            locationError = locationError,
            descriptionError = descriptionError,
        )
    }
}

/**
 * Formulário reutilizável para criar/editar eventos e confirmar comandos de voz (ADR-0010,
 * ADR-0012, issue #32).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventForm(
    initialValues: EventFormValues = EventFormValues(),
    isEditing: Boolean = false,
    isSaving: Boolean = false,
    submitLabel: String = stringResource(
        if (isEditing) R.string.event_form_save_edit else R.string.event_form_save_create,
    ),
    onSubmit: (EventFormValues) -> Unit,
    modifier: Modifier = Modifier,
) {
    var values by remember(initialValues) {
        val resolvedEnd = initialValues.endTime ?: initialValues.startTime?.let(EventFormValidation::defaultEndTime)
        mutableStateOf(initialValues.copy(endTime = resolvedEnd))
    }
    var titleTouched by remember(initialValues) { mutableStateOf(false) }
    var endTimeCustomized by remember(initialValues) { mutableStateOf(initialValues.endTime != null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    val errors = EventFormValidation.validate(values)
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }

    if (showDatePicker) {
        val initialMillis = (values.date ?: LocalDate.now())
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
                            values = values.copy(date = picked)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.event_form_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.event_form_dialog_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showStartTimePicker) {
        val base = values.startTime ?: LocalTime.of(9, 0)
        EventTimePickerDialog(
            title = stringResource(R.string.event_form_start_time_label),
            initialTime = base,
            onDismiss = { showStartTimePicker = false },
            onConfirm = { picked ->
                val updatedEnd = if (!endTimeCustomized) {
                    EventFormValidation.defaultEndTime(picked)
                } else {
                    values.endTime
                }
                values = values.copy(startTime = picked, endTime = updatedEnd)
                showStartTimePicker = false
            },
        )
    }

    if (showEndTimePicker) {
        val base = values.endTime
            ?: values.startTime?.let(EventFormValidation::defaultEndTime)
            ?: LocalTime.of(10, 0)
        EventTimePickerDialog(
            title = stringResource(R.string.event_form_end_time_label),
            initialTime = base,
            onDismiss = { showEndTimePicker = false },
            onConfirm = { picked ->
                endTimeCustomized = true
                values = values.copy(endTime = picked)
                showEndTimePicker = false
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val visibleTitleError = errors.titleError?.takeIf { titleTouched || values.title.isNotEmpty() }
        OutlinedTextField(
            value = values.title,
            onValueChange = {
                titleTouched = true
                values = values.copy(title = it)
            },
            label = { Text(stringResource(R.string.event_form_title_label)) },
            singleLine = true,
            enabled = !isSaving,
            isError = visibleTitleError != null,
            supportingText = visibleTitleError?.let { res -> { Text(stringResource(res)) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(EventFormTags.TITLE_FIELD),
        )

        Text(text = stringResource(R.string.event_form_date_label), style = MaterialTheme.typography.labelLarge)
        OutlinedButton(
            onClick = { showDatePicker = true },
            enabled = !isSaving,
            modifier = Modifier.testTag(EventFormTags.DATE_BUTTON),
        ) {
            Text(values.date?.format(dateFormatter) ?: stringResource(R.string.event_form_pick_date))
        }
        errors.dateError?.let { res ->
            Text(
                text = stringResource(res),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.event_form_start_time_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                OutlinedButton(
                    onClick = { showStartTimePicker = true },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(EventFormTags.START_TIME_BUTTON),
                ) {
                    Text(values.startTime?.format(timeFormatter) ?: stringResource(R.string.event_form_pick_time))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.event_form_end_time_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                OutlinedButton(
                    onClick = { showEndTimePicker = true },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(EventFormTags.END_TIME_BUTTON),
                ) {
                    Text(values.endTime?.format(timeFormatter) ?: stringResource(R.string.event_form_pick_time))
                }
            }
        }
        errors.startTimeError?.let { res ->
            Text(
                text = stringResource(res),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        errors.endTimeError?.let { res ->
            Text(
                text = stringResource(res),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        OutlinedTextField(
            value = values.location,
            onValueChange = { values = values.copy(location = it) },
            label = { Text(stringResource(R.string.event_form_location_label)) },
            singleLine = true,
            enabled = !isSaving,
            isError = errors.locationError != null,
            supportingText = errors.locationError?.let { res -> { Text(stringResource(res)) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(EventFormTags.LOCATION_FIELD),
        )

        OutlinedTextField(
            value = values.description,
            onValueChange = { values = values.copy(description = it) },
            label = { Text(stringResource(R.string.event_form_description_label)) },
            minLines = 3,
            enabled = !isSaving,
            isError = errors.descriptionError != null,
            supportingText = errors.descriptionError?.let { res -> { Text(stringResource(res)) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(EventFormTags.DESCRIPTION_FIELD),
        )

        Button(
            onClick = {
                titleTouched = true
                if (!errors.hasErrors) {
                    val effectiveEnd = values.endTime ?: values.startTime?.let(EventFormValidation::defaultEndTime)
                    onSubmit(
                        values.copy(
                            title = values.title.trim(),
                            endTime = effectiveEnd,
                            location = values.location.trim(),
                            description = values.description.trim(),
                        ),
                    )
                }
            },
            enabled = !isSaving && !errors.hasErrors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(EventFormTags.SAVE_BUTTON),
        ) {
            Text(submitLabel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventTimePickerDialog(
    title: String,
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.event_form_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.event_form_dialog_cancel))
            }
        },
    )
}
