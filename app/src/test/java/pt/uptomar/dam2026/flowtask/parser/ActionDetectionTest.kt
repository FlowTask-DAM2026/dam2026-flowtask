package pt.uptomar.dam2026.flowtask.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue 5.6 (#39): normalização de texto e deteção de todas as expressões de ação do ADR-0011. */
class ActionDetectionTest {

    @Test
    fun `normalizes spoken dois pontos to colon while preserving original accents`() {
        val normalized = TextNormalizer.normalize("Título dois pontos Estudar programação")

        assertEquals("Título: Estudar programação", normalized.originalWithColons)
        assertEquals("titulo: estudar programacao", normalized.comparable)
        assertEquals(normalized.originalWithColons.length, normalized.comparable.length)
    }

    @Test
    fun `recognizes every task creation expression from ADR-0011`() {
        val phrases = listOf(
            "Cria uma tarefa, titulo: ler",
            "Cria tarefa, titulo: ler",
            "Criar tarefa, titulo: ler",
            "Nova tarefa, titulo: ler",
            "Adiciona tarefa, titulo: ler",
            "Adicionar uma tarefa, titulo: ler",
        )

        phrases.forEach { phrase ->
            val normalized = TextNormalizer.normalize(phrase)
            val detected = ActionDetector.detect(normalized.comparable)
            assertEquals("Falhou para: $phrase", VoiceCommandAction.CREATE_TASK, detected?.action)
            assertFalse(detected!!.isMeeting)
        }
    }

    @Test
    fun `recognizes every event and meeting creation expression from ADR-0011`() {
        val eventPhrases = listOf(
            "Agenda um evento amanhã",
            "Agendar evento amanhã",
            "Marca um evento para sexta",
            "Marcar evento para sexta",
            "Cria um evento amanhã",
            "Criar evento amanhã",
        )
        eventPhrases.forEach { phrase ->
            val normalized = TextNormalizer.normalize(phrase)
            val detected = ActionDetector.detect(normalized.comparable)
            assertEquals("Falhou para: $phrase", VoiceCommandAction.CREATE_EVENT, detected?.action)
            assertFalse(detected!!.isMeeting)
        }

        val meetingPhrases = listOf(
            "Agenda uma reunião para amanhã",
            "Agendar reunião",
            "Marca uma reunião",
            "Marcar reunião",
            "Cria uma reunião",
            "Criar reunião",
        )
        meetingPhrases.forEach { phrase ->
            val normalized = TextNormalizer.normalize(phrase)
            val detected = ActionDetector.detect(normalized.comparable)
            assertEquals("Falhou para: $phrase", VoiceCommandAction.CREATE_EVENT, detected?.action)
            assertTrue("Devia identificar reunião em: $phrase", detected!!.isMeeting)
        }
    }

    @Test
    fun `infers action from board when no verb is present`() {
        assertEquals(
            VoiceCommandAction.CREATE_EVENT,
            ActionDetector.detect("", boardValue = "Calendário")?.action,
        )
        assertEquals(
            VoiceCommandAction.CREATE_TASK,
            ActionDetector.detect("", boardValue = "Universidade")?.action,
        )
        assertNull(ActionDetector.detect("frase sem verbo nem board", boardValue = null))
    }
}
