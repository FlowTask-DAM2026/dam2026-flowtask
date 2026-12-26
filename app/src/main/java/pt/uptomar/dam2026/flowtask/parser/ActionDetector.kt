package pt.uptomar.dam2026.flowtask.parser

/** Resultado da deteção de ação no início do comando (ADR-0011, issue #39). */
data class DetectedAction(
    val action: VoiceCommandAction,
    /** Verdadeiro quando o utilizador disse "reunião", para aplicar o título por omissão "Reunião" (ADR-0010). */
    val isMeeting: Boolean = false,
)

/**
 * Deteta a intenção de criar tarefa ou criar evento a partir da tabela do ADR-0011 (issue #39).
 *
 * Quando não existe verbo explícito no início da frase, infere a ação a partir do `board:`:
 * `board: calendario` → [VoiceCommandAction.CREATE_EVENT]; outro board → [VoiceCommandAction.CREATE_TASK].
 */
object ActionDetector {

    private val TASK_ACTION_REGEX = Regex(
        """^\s*(?:(?:cria|criar|adiciona|adicionar)(?:\s+(?:uma|a|nova))?|nova)\s+tarefa\b""",
    )

    private val EVENT_ACTION_REGEX = Regex(
        """^\s*(?:agenda|agendar|marca|marcar|cria|criar)(?:\s+(?:um|uma|o|a|novo|nova))?\s+(evento|reuniao)\b""",
    )

    fun detect(comparablePreamble: String, boardValue: String? = null): DetectedAction? {
        val cleanedPreamble = comparablePreamble.trimStart { it.isWhitespace() || it in ",.;:!?" }

        EVENT_ACTION_REGEX.find(cleanedPreamble)?.let { match ->
            val noun = match.groupValues[1]
            return DetectedAction(
                action = VoiceCommandAction.CREATE_EVENT,
                isMeeting = noun == "reuniao",
            )
        }

        if (TASK_ACTION_REGEX.containsMatchIn(cleanedPreamble)) {
            return DetectedAction(action = VoiceCommandAction.CREATE_TASK, isMeeting = false)
        }

        val normalizedBoard = boardValue?.let(TextNormalizer::toComparableKey)?.takeIf { it.isNotEmpty() }
            ?: return null

        return if (normalizedBoard == CALENDAR_BOARD_KEY) {
            DetectedAction(action = VoiceCommandAction.CREATE_EVENT, isMeeting = false)
        } else {
            DetectedAction(action = VoiceCommandAction.CREATE_TASK, isMeeting = false)
        }
    }

    const val CALENDAR_BOARD_KEY = "calendario"
}
