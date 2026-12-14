package pt.uptomar.dam2026.flowtask.ui.voice

import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue 5.11 (#44): garante que o ecrã de ajuda documenta todas as palavras-chave do ADR-0011 e que
 * cada exemplo mostrado segue a gramática aceite pelo parser (ação válida + palavras-chave com `:`).
 */
class HelpContentTest {

    private val adrKeywords = listOf(
        "board:",
        "titulo:",
        "descricao:",
        "prioridade:",
        "coluna:",
        "data:",
        "hora:",
        "fim:",
        "local:",
    )

    private val acceptedActionPrefixes = listOf(
        "cria uma tarefa",
        "cria tarefa",
        "criar tarefa",
        "nova tarefa",
        "adiciona tarefa",
        "adicionar tarefa",
        "agenda uma reuniao",
        "agenda reuniao",
        "agendar reuniao",
        "agenda um evento",
        "agenda evento",
        "agendar evento",
        "marca um evento",
        "marca evento",
        "marcar evento",
        "marca uma reuniao",
        "marcar reuniao",
        "cria um evento",
        "criar evento",
        "cria uma reuniao",
        "criar reuniao",
    )

    @Test
    fun `documents every keyword defined in ADR-0011`() {
        assertEquals(adrKeywords, HelpContent.keywords.map { it.keyword })
    }

    @Test
    fun `documents both task and event voice actions`() {
        assertEquals(2, HelpContent.actions.size)
    }

    @Test
    fun `every spoken example follows ADR-0011 action and keyword grammar`() {
        assertTrue(HelpContent.examples.isNotEmpty())

        HelpContent.examples.forEach { example ->
            val normalized = normalizeForComparison(example.spokenCommand)

            assertTrue(
                "O exemplo '${example.spokenCommand}' não começa por uma ação do ADR-0011",
                acceptedActionPrefixes.any { normalized.startsWith(it) },
            )
            assertTrue(
                "O exemplo '${example.spokenCommand}' deve incluir a palavra-chave titulo:",
                "titulo:" in normalized,
            )

            val usedTokens = Regex("""\b([a-z]+:)""")
                .findAll(normalized)
                .map { it.groupValues[1] }
                .filterNot { it.all(Char::isDigit) }
                .toList()

            assertTrue(
                "O exemplo '${example.spokenCommand}' não contém palavras-chave do ADR-0011",
                usedTokens.isNotEmpty(),
            )
            usedTokens.forEach { token ->
                assertTrue(
                    "Palavra-chave '$token' fora da tabela do ADR-0011 em '${example.spokenCommand}'",
                    token in adrKeywords,
                )
            }
        }
    }

    private fun normalizeForComparison(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase().trim(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("""\p{Mn}+"""), "")
    }
}
