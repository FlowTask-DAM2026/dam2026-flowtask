package pt.uptomar.dam2026.flowtask.parser

/** Resultado da segmentação de um comando pelas palavras-chave da tabela do ADR-0011 (issue #40). */
data class ExtractedSegments(
    /** Texto livre antes da primeira palavra-chave (onde estão o verbo e eventuais datas/horas). */
    val preambleComparable: String,
    /** Mapa de cada palavra-chave encontrada para o respetivo valor com acentos originais preservados. */
    val fields: Map<VoiceFieldKey, String>,
)

/**
 * Segmenta o comando de voz pelas palavras-chave conhecidas seguidas de `:` (ADR-0011, issue #40).
 *
 * Cada valor vai até à palavra-chave seguinte ou ao fim da frase, preservando os acentos originais
 * e removendo vírgulas/ponto final no fim. Horas como `15:30` não são confundidas com palavras-chave
 * porque o scanner só reconhece entradas explícitas de [VoiceFieldKey].
 */
object KeywordFieldExtractor {

    private val aliasToField: Map<String, VoiceFieldKey> = buildMap {
        VoiceFieldKey.entries.forEach { key ->
            key.aliases.forEach { alias -> put(alias, key) }
        }
    }

    private val KEYWORD_REGEX: Regex = Regex(
        """\b(${aliasToField.keys.sortedByDescending { it.length }.joinToString("|")})\s*:""",
    )

    fun extract(normalized: NormalizedText): ExtractedSegments {
        val matches = KEYWORD_REGEX.findAll(normalized.comparable).toList()
        if (matches.isEmpty()) {
            return ExtractedSegments(
                preambleComparable = normalized.comparable,
                fields = emptyMap(),
            )
        }

        val preamble = normalized.comparable.substring(0, matches.first().range.first)
        val extracted = linkedMapOf<VoiceFieldKey, String>()

        matches.forEachIndexed { index, match ->
            val key = aliasToField[match.groupValues[1]] ?: return@forEachIndexed
            val valueStart = match.range.last + 1
            val valueEnd = if (index + 1 < matches.size) {
                matches[index + 1].range.first
            } else {
                normalized.originalWithColons.length
            }
            val rawSlice = normalized.originalWithColons.substring(valueStart, valueEnd)
            val cleaned = TextNormalizer.cleanExtractedValue(rawSlice)
            if (cleaned.isNotEmpty()) {
                extracted[key] = cleaned
            }
        }

        return ExtractedSegments(
            preambleComparable = preamble,
            fields = extracted,
        )
    }
}
