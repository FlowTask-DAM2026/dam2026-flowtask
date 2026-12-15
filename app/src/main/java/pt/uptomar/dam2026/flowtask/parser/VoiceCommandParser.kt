package pt.uptomar.dam2026.flowtask.parser

import java.time.LocalDate
import java.time.LocalTime

/**
 * Parser principal de comandos de voz da FlowTask (ADR-0006, ADR-0010, ADR-0011, issues #39–#41).
 *
 * Corre em Kotlin puro, sem dependências do Android, e devolve um [ParsedVoiceCommand] pronto para
 * ser revisto no ecrã de confirmação antes de qualquer escrita no backend (ADR-0012).
 */
class VoiceCommandParser(
    private val referenceDateProvider: () -> LocalDate = { LocalDate.now() },
) {

    fun parse(rawText: String, referenceDate: LocalDate = referenceDateProvider()): ParsedVoiceCommand {
        val normalized = TextNormalizer.normalize(rawText)
        val segments = KeywordFieldExtractor.extract(normalized)
        val rawBoard = segments.fields[VoiceFieldKey.BOARD]

        val detected = ActionDetector.detect(
            comparablePreamble = segments.preambleComparable,
            boardValue = rawBoard,
        )
        val action = detected?.action

        val dateFromField = segments.fields[VoiceFieldKey.DATE]
            ?.let { PortugueseDateTimeParser.parseDate(it, referenceDate) }
        val date = dateFromField ?: PortugueseDateTimeParser.parseDate(segments.preambleComparable, referenceDate)

        val startTimeFromField = segments.fields[VoiceFieldKey.START_TIME]
            ?.let(PortugueseDateTimeParser::parseTime)
        val startTime = startTimeFromField ?: PortugueseDateTimeParser.parseTime(segments.preambleComparable)

        val explicitEndTime = segments.fields[VoiceFieldKey.END_TIME]
            ?.let(PortugueseDateTimeParser::parseTime)
        val endTime = when {
            explicitEndTime != null -> explicitEndTime
            action == VoiceCommandAction.CREATE_EVENT && startTime != null -> defaultEndTime(startTime)
            else -> null
        }

        val explicitTitle = segments.fields[VoiceFieldKey.TITLE]
        val title = when {
            !explicitTitle.isNullOrBlank() -> explicitTitle
            action == VoiceCommandAction.CREATE_EVENT && detected.isMeeting -> DEFAULT_MEETING_TITLE
            else -> null
        }

        val priority = parsePriority(segments.fields[VoiceFieldKey.PRIORITY])
        val column = parseColumn(segments.fields[VoiceFieldKey.COLUMN])

        val boardName = rawBoard?.takeUnless {
            action == VoiceCommandAction.CREATE_EVENT &&
                TextNormalizer.toComparableKey(it) == ActionDetector.CALENDAR_BOARD_KEY
        }

        val missing = buildList {
            if (action == null) add(MissingVoiceField.ACTION)
            if (title.isNullOrBlank()) add(MissingVoiceField.TITLE)
            if (action == VoiceCommandAction.CREATE_EVENT) {
                if (date == null) add(MissingVoiceField.DATE)
                if (startTime == null) add(MissingVoiceField.START_TIME)
            }
        }

        return ParsedVoiceCommand(
            rawText = rawText,
            action = action,
            boardName = boardName,
            title = title,
            description = segments.fields[VoiceFieldKey.DESCRIPTION],
            priority = priority,
            column = column,
            date = date,
            startTime = startTime,
            endTime = endTime,
            location = segments.fields[VoiceFieldKey.LOCATION],
            missingFields = missing,
        )
    }

    /**
     * Procura um board existente ignorando maiúsculas e acentos, conforme definido no ADR-0011.
     */
    fun matchBoardName(spokenBoard: String?, existingBoardNames: List<String>): String? {
        val target = spokenBoard?.let(TextNormalizer::toComparableKey)?.takeIf { it.isNotEmpty() } ?: return null
        return existingBoardNames.firstOrNull { TextNormalizer.toComparableKey(it) == target }
    }

    private fun parsePriority(raw: String?): ParsedPriority = when (raw?.let(TextNormalizer::toComparableKey)) {
        "baixa" -> ParsedPriority.BAIXA
        "alta" -> ParsedPriority.ALTA
        else -> ParsedPriority.MEDIA
    }

    private fun parseColumn(raw: String?): ParsedKanbanColumn = when (raw?.let(TextNormalizer::toComparableKey)) {
        "em curso", "em_curso" -> ParsedKanbanColumn.EM_CURSO
        "concluido", "concluida" -> ParsedKanbanColumn.CONCLUIDO
        else -> ParsedKanbanColumn.A_FAZER
    }

    private fun defaultEndTime(startTime: LocalTime): LocalTime =
        if (startTime >= LocalTime.of(23, 0)) LocalTime.of(23, 59) else startTime.plusHours(1)

    companion object {
        const val DEFAULT_MEETING_TITLE = "Reunião"
    }
}
