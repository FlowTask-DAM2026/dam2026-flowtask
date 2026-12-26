package pt.uptomar.dam2026.flowtask.parser

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Issue 5.8 (#41): reconhecimento de todos os formatos de datas e horas em português do ADR-0011. */
class PortugueseDateTimeParserTest {

    // Terça-feira, 15 de dezembro de 2026.
    private val ref = LocalDate.of(2026, 12, 15)

    @Test
    fun `parses relative Portuguese dates`() {
        assertEquals(LocalDate.of(2026, 12, 15), PortugueseDateTimeParser.parseDate("hoje", ref))
        assertEquals(LocalDate.of(2026, 12, 16), PortugueseDateTimeParser.parseDate("amanhã", ref))
        assertEquals(LocalDate.of(2026, 12, 17), PortugueseDateTimeParser.parseDate("depois de amanhã", ref))
    }

    @Test
    fun `parses explicit day, month name and slash dates rolling to next year when already passed`() {
        assertEquals(LocalDate.of(2026, 12, 20), PortugueseDateTimeParser.parseDate("dia 20", ref))
        assertEquals(LocalDate.of(2027, 1, 5), PortugueseDateTimeParser.parseDate("dia 5", ref))
        assertEquals(LocalDate.of(2026, 12, 25), PortugueseDateTimeParser.parseDate("25 de dezembro", ref))
        assertEquals(LocalDate.of(2027, 1, 10), PortugueseDateTimeParser.parseDate("10 de janeiro", ref))
        assertEquals(LocalDate.of(2026, 12, 18), PortugueseDateTimeParser.parseDate("18/12", ref))
        assertEquals(LocalDate.of(2027, 1, 6), PortugueseDateTimeParser.parseDate("06/01", ref))
        assertEquals(LocalDate.of(2027, 3, 2), PortugueseDateTimeParser.parseDate("02/03/2027", ref))
    }

    @Test
    fun `parses Portuguese weekdays to the next occurrence`() {
        // 2026-12-15 é terça-feira -> sexta = 18/12, segunda = 21/12, terça = 22/12.
        assertEquals(LocalDate.of(2026, 12, 18), PortugueseDateTimeParser.parseDate("na sexta", ref))
        assertEquals(LocalDate.of(2026, 12, 21), PortugueseDateTimeParser.parseDate("segunda-feira", ref))
        assertEquals(LocalDate.of(2026, 12, 22), PortugueseDateTimeParser.parseDate("terça", ref))
        assertEquals(LocalDate.of(2026, 12, 20), PortugueseDateTimeParser.parseDate("no domingo", ref))
    }

    @Test
    fun `parses every Portuguese time format from ADR-0011`() {
        assertEquals(LocalTime.of(15, 0), PortugueseDateTimeParser.parseTime("às 15 horas"))
        assertEquals(LocalTime.of(15, 0), PortugueseDateTimeParser.parseTime("15h"))
        assertEquals(LocalTime.of(15, 30), PortugueseDateTimeParser.parseTime("15h30"))
        assertEquals(LocalTime.of(15, 30), PortugueseDateTimeParser.parseTime("15:30"))
        assertEquals(LocalTime.of(15, 0), PortugueseDateTimeParser.parseTime("às 3 da tarde"))
        assertEquals(LocalTime.of(15, 30), PortugueseDateTimeParser.parseTime("3h30 da tarde"))
        assertEquals(LocalTime.of(21, 0), PortugueseDateTimeParser.parseTime("às 9 da noite"))
        assertEquals(LocalTime.of(9, 0), PortugueseDateTimeParser.parseTime("às 9 da manhã"))
        assertEquals(LocalTime.of(12, 0), PortugueseDateTimeParser.parseTime("meio-dia"))
        assertNull(PortugueseDateTimeParser.parseTime("sem hora válida"))
    }

    @Test
    fun `parses 12 at night as midnight and 12 in the afternoon as noon`() {
        assertEquals(LocalTime.of(0, 0), PortugueseDateTimeParser.parseTime("às 12 da noite"))
        assertEquals(LocalTime.of(0, 30), PortugueseDateTimeParser.parseTime("12h30 da noite"))
        assertEquals(LocalTime.of(12, 0), PortugueseDateTimeParser.parseTime("às 12 da tarde"))
        assertEquals(LocalTime.of(0, 0), PortugueseDateTimeParser.parseTime("meia-noite"))
    }
}
