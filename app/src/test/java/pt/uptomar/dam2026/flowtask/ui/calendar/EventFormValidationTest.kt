package pt.uptomar.dam2026.flowtask.ui.calendar

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.uptomar.dam2026.flowtask.R

/** Issue 4.3 (#32): validação de datas, horas (fim > início) e limites do formulário de evento. */
class EventFormValidationTest {

    @Test
    fun `default end time adds one hour and caps late-night events at 23-59`() {
        assertEquals(LocalTime.of(16, 0), EventFormValidation.defaultEndTime(LocalTime.of(15, 0)))
        assertEquals(LocalTime.of(23, 59), EventFormValidation.defaultEndTime(LocalTime.of(23, 30)))
    }

    @Test
    fun `rejects end time equal to or before start time`() {
        val equalTimes = EventFormValues(
            title = "Reunião",
            date = LocalDate.of(2026, 12, 16),
            startTime = LocalTime.of(15, 0),
            endTime = LocalTime.of(15, 0),
        )
        assertEquals(R.string.event_form_error_end_before_start, EventFormValidation.validate(equalTimes).endTimeError)

        val endBeforeStart = equalTimes.copy(endTime = LocalTime.of(14, 0))
        val errors = EventFormValidation.validate(endBeforeStart)
        assertTrue(errors.hasErrors)
        assertEquals(R.string.event_form_error_end_before_start, errors.endTimeError)
    }

    @Test
    fun `rejects missing required fields and accepts valid event`() {
        val empty = EventFormValues(title = "  ", date = null, startTime = null, endTime = null)
        val errors = EventFormValidation.validate(empty)
        assertEquals(R.string.event_form_error_title_required, errors.titleError)
        assertEquals(R.string.event_form_error_date_required, errors.dateError)
        assertEquals(R.string.event_form_error_start_time_required, errors.startTimeError)

        val valid = EventFormValues(
            title = "Reunião de equipa",
            date = LocalDate.of(2026, 12, 16),
            startTime = LocalTime.of(15, 0),
            endTime = LocalTime.of(16, 0),
            location = "Sala O203",
        )
        assertFalse(EventFormValidation.validate(valid).hasErrors)
    }
}
