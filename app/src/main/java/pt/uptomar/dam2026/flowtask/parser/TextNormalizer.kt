package pt.uptomar.dam2026.flowtask.parser

import java.text.Normalizer

/**
 * Texto normalizado para comparação em paralelo com o texto preparado que preserva os acentos e as
 * maiúsculas originais para os valores extraídos (ADR-0011, issue #39).
 */
data class NormalizedText(
    /** Texto original após converter apenas "dois pontos" em `:` mantendo acentos e maiúsculas. */
    val originalWithColons: String,
    /** Mesmo comprimento que [originalWithColons], em minúsculas e sem acentos, para pesquisa por índice. */
    val comparable: String,
)

/**
 * Normalização de transcrições do Whisper em português (ADR-0006, ADR-0011, issue #39):
 * - converte `"dois pontos"` (em qualquer capitalização) para `:`;
 * - gera uma versão em minúsculas e sem diacríticos mantendo correspondência 1-para-1 de índices
 *   com o texto original, para que os valores guardados preservem os acentos portugueses.
 */
object TextNormalizer {

    private val SPOKEN_COLON_REGEX = Regex("""\s*\bdois\s+pontos\b\s*""", RegexOption.IGNORE_CASE)
    private val COMBINING_MARKS_REGEX = Regex("""\p{Mn}+""")
    private val TRAILING_PUNCTUATION_REGEX = Regex("""[\s,.;:!?]+$""")
    private val LEADING_PUNCTUATION_REGEX = Regex("""^[\s,.;:!?]+""")
    private val EXTRA_SPACES_REGEX = Regex("""\s+""")

    fun normalize(raw: String): NormalizedText {
        val withColons = SPOKEN_COLON_REGEX.replace(raw, ": ")
        val comparableBuilder = StringBuilder(withColons.length)
        for (ch in withColons) {
            comparableBuilder.append(stripDiacriticsSingleChar(ch.lowercaseChar()))
        }
        return NormalizedText(
            originalWithColons = withColons,
            comparable = comparableBuilder.toString(),
        )
    }

    /** Versão simples para comparar nomes (ex.: nome de board sem acentos nem maiúsculas, ADR-0011). */
    fun toComparableKey(value: String): String {
        val decomposed = Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
        return EXTRA_SPACES_REGEX.replace(COMBINING_MARKS_REGEX.replace(decomposed, ""), " ")
    }

    /** Remove espaços e pontuação solta nas extremidades de um valor extraído (ADR-0011). */
    fun cleanExtractedValue(rawValue: String): String {
        val withoutTrailing = TRAILING_PUNCTUATION_REGEX.replace(rawValue, "")
        val withoutLeading = LEADING_PUNCTUATION_REGEX.replace(withoutTrailing, "")
        return EXTRA_SPACES_REGEX.replace(withoutLeading, " ").trim()
    }

    private fun stripDiacriticsSingleChar(ch: Char): Char {
        val decomposed = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
        val stripped = COMBINING_MARKS_REGEX.replace(decomposed, "")
        return stripped.firstOrNull() ?: ch
    }
}
