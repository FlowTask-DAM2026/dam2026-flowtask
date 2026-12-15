package pt.uptomar.dam2026.flowtask.parser

import java.time.LocalDate
import java.time.LocalTime

/** Ação reconhecida num comando de voz (ADR-0011, issue #39). */
enum class VoiceCommandAction {
    CREATE_TASK,
    CREATE_EVENT,
}

/** Prioridade extraída do comando (valores alinhados com o ADR-0010). */
enum class ParsedPriority {
    BAIXA,
    MEDIA,
    ALTA,
}

/** Coluna Kanban extraída do comando (valores alinhados com o ADR-0010). */
enum class ParsedKanbanColumn {
    A_FAZER,
    EM_CURSO,
    CONCLUIDO,
}

/** Campos obrigatórios ou críticos em falta após a interpretação (ADR-0006, ADR-0012). */
enum class MissingVoiceField {
    ACTION,
    TITLE,
    DATE,
    START_TIME,
}

/**
 * Palavras-chave estruturadas suportadas pelo parser (ADR-0011, issue #40).
 *
 * A tabela é declarativa para permitir acrescentar sinónimos ou campos novos sem mudar a estrutura
 * de segmentação.
 */
enum class VoiceFieldKey(val aliases: List<String>) {
    BOARD(listOf("board")),
    TITLE(listOf("titulo")),
    DESCRIPTION(listOf("descricao")),
    PRIORITY(listOf("prioridade")),
    COLUMN(listOf("coluna")),
    DATE(listOf("data")),
    START_TIME(listOf("hora")),
    END_TIME(listOf("fim")),
    LOCATION(listOf("local")),
}

/** Resultado completo da interpretação de um comando de voz (ADR-0006, ADR-0011, issues #39–#41). */
data class ParsedVoiceCommand(
    val rawText: String,
    val action: VoiceCommandAction?,
    val boardName: String? = null,
    val title: String? = null,
    val description: String? = null,
    val priority: ParsedPriority = ParsedPriority.MEDIA,
    val column: ParsedKanbanColumn = ParsedKanbanColumn.A_FAZER,
    val date: LocalDate? = null,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val location: String? = null,
    val missingFields: List<MissingVoiceField> = emptyList(),
)
