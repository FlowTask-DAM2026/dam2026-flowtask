package pt.uptomar.dam2026.flowtask.ui.about

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Garante que o ecrã Sobre está sempre atualizado (issue 0.4, regras de DAM): cada biblioteca
 * de `app/build.gradle.kts` tem de aparecer em [AboutContent], tal como os serviços externos.
 */
class AboutLibrariesTest {

    // Os testes unitários correm com a pasta do módulo (app/) como diretório de trabalho.
    private val buildFile = File("build.gradle.kts")
    private val versionCatalog = File("../gradle/libs.versions.toml")

    @Test
    fun `every app dependency is credited on the About screen`() {
        val coordinates = appDependencyCoordinates()
        assertTrue("Não foram encontradas dependências em ${buildFile.absolutePath}", coordinates.isNotEmpty())

        val covered = AboutContent.appLibraries.flatMap { it.coordinates }
        val missing = coordinates.filterNot { coordinate -> covered.any { coordinate.startsWith(it) } }

        assertEquals("Dependências sem entrada no ecrã Sobre (AboutContent)", emptyList<String>(), missing)
    }

    @Test
    fun `external services Groq, Azure and Neon are credited`() {
        val names = AboutContent.services.map { it.name }
        listOf("Groq", "Microsoft Azure", "Neon").forEach { service ->
            assertTrue("Falta o serviço $service no ecrã Sobre", service in names)
        }
    }

    @Test
    fun `every credit links to an https page`() {
        AboutContent.allCredits.forEach { credit ->
            assertTrue("${credit.name}: ${credit.url}", credit.url.startsWith("https://"))
        }
    }

    @Test
    fun `the About screen lists both authors`() {
        assertEquals(2, AboutContent.authors.size)
    }

    /**
     * Lê os `implementation(libs.xxx)` e `ksp(libs.xxx)` do build da app e traduz cada alias
     * para `grupo:artefacto` através do version catalog.
     */
    private fun appDependencyCoordinates(): List<String> {
        val catalog = versionCatalog.readLines()
            .mapNotNull { CATALOG_ENTRY.find(it) }
            .associate { match ->
                val (alias, group, name) = match.destructured
                alias.replace('-', '.').replace('_', '.') to "$group:$name"
            }

        return buildFile.readLines()
            .mapNotNull { BUILD_DEPENDENCY.find(it)?.groupValues?.get(1) }
            .map { accessor -> catalog[accessor] ?: error("Alias libs.$accessor não existe no version catalog") }
    }

    private companion object {
        val CATALOG_ENTRY = Regex("""^([\w-]+)\s*=\s*\{\s*group\s*=\s*"([^"]+)",\s*name\s*=\s*"([^"]+)"""")
        val BUILD_DEPENDENCY = Regex("""^\s*(?:implementation|ksp)\((?:platform\()?libs\.([\w.]+)\)""")
    }
}
