package pt.uptomar.dam2026.flowtask.parser

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue 5.7 (#40): extração de palavras-chave e exemplos canónicos do ADR-0011. */
class KeywordExtractionAndParserTest {

    private val refDate = LocalDate.of(2026, 12, 15)
    private val parser = VoiceCommandParser { refDate }

    @Test
    fun `canonical ADR-0011 task example produces expected structured command`() {
        val result = parser.parse("Cria uma tarefa, board: Kanban, titulo: estudar arquitetura de software.")

        assertEquals(VoiceCommandAction.CREATE_TASK, result.action)
        assertEquals("Kanban", result.boardName)
        assertEquals("estudar arquitetura de software", result.title)
        assertEquals(ParsedPriority.MEDIA, result.priority)
        assertEquals(ParsedKanbanColumn.A_FAZER, result.column)
        assertTrue(result.missingFields.isEmpty())
    }

    @Test
    fun `canonical ADR-0011 meeting example produces expected event with default 1-hour duration`() {
        val result = parser.parse(
            "Agenda uma reunião para amanhã às 15 horas, titulo: reunião de equipa, board: calendario.",
        )

        assertEquals(VoiceCommandAction.CREATE_EVENT, result.action)
        assertNull(result.boardName)
        assertEquals("reunião de equipa", result.title)
        assertEquals(LocalDate.of(2026, 12, 16), result.date)
        assertEquals(LocalTime.of(15, 0), result.startTime)
        assertEquals(LocalTime.of(16, 0), result.endTime)
        assertTrue(result.missingFields.isEmpty())
    }

    @Test
    fun `extracts all nine ADR-0011 keywords preserving accents and handling spoken dois pontos`() {
        val task = parser.parse(
            "Adiciona tarefa, board dois pontos Educação, título dois pontos Revisão de DAM, " +
                "descrição: Rever capítulos 1 e 2., prioridade: alta, coluna: em curso, data: 20/12.",
        )

        assertEquals(VoiceCommandAction.CREATE_TASK, task.action)
        assertEquals("Educação", task.boardName)
        assertEquals("Revisão de DAM", task.title)
        assertEquals("Rever capítulos 1 e 2", task.description)
        assertEquals(ParsedPriority.ALTA, task.priority)
        assertEquals(ParsedKanbanColumn.EM_CURSO, task.column)
        assertEquals(LocalDate.of(2026, 12, 20), task.date)

        val event = parser.parse(
            "Marca um evento, data: 15/12, hora: 14:30, fim: 16:00, local: Sala O203, titulo: Defesa final.",
        )
        assertEquals(VoiceCommandAction.CREATE_EVENT, event.action)
        assertEquals(LocalDate.of(2026, 12, 15), event.date)
        assertEquals(LocalTime.of(14, 30), event.startTime)
        assertEquals(LocalTime.of(16, 0), event.endTime)
        assertEquals("Sala O203", event.location)
        assertEquals("Defesa final", event.title)
    }

    @Test
    fun `meeting without explicit title defaults to Reuniao and missing fields are reported clearly`() {
        val meeting = parser.parse("Agenda uma reunião para amanhã às 10h")
        assertEquals("Reunião", meeting.title)
        assertTrue(meeting.missingFields.isEmpty())

        val incompleteTask = parser.parse("Cria uma tarefa, board: Pessoal")
        assertEquals(listOf(MissingVoiceField.TITLE), incompleteTask.missingFields)

        val incompleteEvent = parser.parse("Marca um evento")
        assertEquals(
            listOf(MissingVoiceField.TITLE, MissingVoiceField.DATE, MissingVoiceField.START_TIME),
            incompleteEvent.missingFields,
        )
    }

    @Test
    fun `matches existing board names ignoring accents and letter case`() {
        val boards = listOf("Pessoal", "Educação", "Projeto de DAM")

        assertEquals("Educação", parser.matchBoardName("educacao", boards))
        assertEquals("Pessoal", parser.matchBoardName("PESSOAL", boards))
        assertNull(parser.matchBoardName("Inexistente", boards))
    }
}
