package pt.uptomar.dam2026.flowtask.data.local

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue 3.1 (#24): os conversores do Room preservam datas, horas, instantes e enums sem perda. */
class FlowTaskConvertersTest {

    private val converters = FlowTaskConverters()

    @Test
    fun `converts LocalDate to ISO string and back`() {
        val date = LocalDate.of(2026, 12, 15)

        val stored = converters.fromLocalDate(date)

        assertEquals("2026-12-15", stored)
        assertEquals(date, converters.toLocalDate(stored))
        assertNull(converters.fromLocalDate(null))
        assertNull(converters.toLocalDate(null))
    }

    @Test
    fun `converts LocalTime with leading zero so lexical order matches chronological order`() {
        val morning = LocalTime.of(9, 5)
        val afternoon = LocalTime.of(15, 30)

        val storedMorning = converters.fromLocalTime(morning)!!
        val storedAfternoon = converters.fromLocalTime(afternoon)!!

        assertEquals("09:05", storedMorning)
        assertEquals("15:30", storedAfternoon)
        assertTrue(storedMorning < storedAfternoon)
        assertEquals(morning, converters.toLocalTime(storedMorning))
        assertEquals(afternoon, converters.toLocalTime(storedAfternoon))
        assertNull(converters.fromLocalTime(null))
        assertNull(converters.toLocalTime(null))
    }

    @Test
    fun `converts Instant to ISO-8601 UTC string and back`() {
        val instant = Instant.parse("2026-12-14T22:30:15.123Z")

        val stored = converters.fromInstant(instant)

        assertEquals("2026-12-14T22:30:15.123Z", stored)
        assertEquals(instant, converters.toInstant(stored))
        assertNull(converters.fromInstant(null))
        assertNull(converters.toInstant(null))
    }

    @Test
    fun `converts Priority and KanbanColumn matching backend schema names`() {
        Priority.entries.forEach { priority ->
            val stored = converters.fromPriority(priority)
            assertEquals(priority.name, stored)
            assertEquals(priority, converters.toPriority(stored))
        }
        KanbanColumn.entries.forEach { column ->
            val stored = converters.fromKanbanColumn(column)
            assertEquals(column.name, stored)
            assertEquals(column, converters.toKanbanColumn(stored))
        }
        assertNull(converters.fromPriority(null))
        assertNull(converters.toPriority(null))
        assertNull(converters.fromKanbanColumn(null))
        assertNull(converters.toKanbanColumn(null))
    }
}
