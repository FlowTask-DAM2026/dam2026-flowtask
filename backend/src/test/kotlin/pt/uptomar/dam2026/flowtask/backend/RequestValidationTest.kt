package pt.uptomar.dam2026.flowtask.backend

import jakarta.validation.Validation
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import pt.uptomar.dam2026.flowtask.backend.board.BoardRequest
import pt.uptomar.dam2026.flowtask.backend.event.EventRequest
import pt.uptomar.dam2026.flowtask.backend.event.EventType
import pt.uptomar.dam2026.flowtask.backend.task.TaskRequest

/**
 * Issues 1.2 e 1.6: os DTOs de pedido têm os limites do ADR-0010, com mensagens em português.
 * Teste unitário, sem Spring nem base de dados: usa o Bean Validation diretamente.
 */
class RequestValidationTest {

    private val validator = Validation.buildDefaultValidatorFactory().validator

    /** Mensagem de erro de cada campo inválido. */
    private fun errorsOf(request: Any): Map<String, String> =
        validator.validate(request).associate { it.propertyPath.toString() to it.message }

    @Test
    fun `a valid board request has no errors`() {
        assertTrue(errorsOf(BoardRequest(nome = "Escola")).isEmpty())
    }

    @Test
    fun `board name is required`() {
        assertEquals(mapOf("nome" to "O nome do board é obrigatório."), errorsOf(BoardRequest(nome = null)))
        assertEquals(mapOf("nome" to "O nome do board é obrigatório."), errorsOf(BoardRequest(nome = "  ")))
    }

    @Test
    fun `board name has at most 50 characters`() {
        assertTrue(errorsOf(BoardRequest(nome = "a".repeat(50))).isEmpty())
        assertEquals(
            mapOf("nome" to "O nome do board tem no máximo 50 caracteres."),
            errorsOf(BoardRequest(nome = "a".repeat(51))),
        )
    }

    @Test
    fun `task title is required and description has at most 1000 characters`() {
        assertEquals(
            mapOf(
                "titulo" to "O título é obrigatório.",
                "descricao" to "A descrição tem no máximo 1000 caracteres.",
            ),
            errorsOf(TaskRequest(titulo = "", descricao = "d".repeat(1001))),
        )
    }

    @Test
    fun `task title has at most 100 characters`() {
        assertEquals(
            mapOf("titulo" to "O título tem no máximo 100 caracteres."),
            errorsOf(TaskRequest(titulo = "t".repeat(101))),
        )
    }

    @Test
    fun `event title, date and start time are required`() {
        assertEquals(
            mapOf(
                "titulo" to "O título é obrigatório.",
                "data" to "A data é obrigatória.",
                "horaInicio" to "A hora de início é obrigatória.",
            ),
            errorsOf(EventRequest()),
        )
    }

    @Test
    fun `only a meeting can have no title`() {
        val meeting = EventRequest(tipo = EventType.REUNIAO, data = LocalDate.of(2026, 12, 15), horaInicio = LocalTime.NOON)
        assertTrue(errorsOf(meeting).isEmpty())
        assertEquals(mapOf("titulo" to "O título é obrigatório."), errorsOf(meeting.copy(tipo = EventType.EVENTO)))
    }

    @Test
    fun `event end time must be after the start time, even when it is the default one`() {
        val event = EventRequest(titulo = "Consulta", data = LocalDate.of(2026, 12, 15), horaInicio = LocalTime.of(15, 0))
        val error = mapOf("horaFim" to "A hora de fim tem de ser posterior à hora de início.")
        assertTrue(errorsOf(event).isEmpty())
        assertEquals(error, errorsOf(event.copy(horaFim = LocalTime.of(15, 0))))
        // Às 23:59 já não há uma hora de fim possível no mesmo dia.
        assertEquals(error, errorsOf(event.copy(horaInicio = LocalTime.of(23, 59))))
    }

    @Test
    fun `event location has at most 100 characters`() {
        val errors = errorsOf(EventRequest(local = "l".repeat(101), horaInicio = LocalTime.NOON))
        assertEquals("O local tem no máximo 100 caracteres.", errors["local"])
    }
}
