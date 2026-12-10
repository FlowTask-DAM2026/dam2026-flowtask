package pt.uptomar.dam2026.flowtask.backend.config

import kotlin.test.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration

/**
 * Issue 0.6: o `application.yml` lê a configuração das variáveis de ambiente, sem valores reais
 * no repositório. Só carrega a configuração, sem arrancar o backend nem a base de dados.
 */
class EnvironmentConfigurationTest {

    @Configuration
    @EnableConfigurationProperties(FlowTaskProperties::class)
    class PropertiesOnly

    private val contextRunner = ApplicationContextRunner()
        .withInitializer(ConfigDataApplicationContextInitializer())
        .withUserConfiguration(PropertiesOnly::class.java)

    @Test
    fun `database settings come from DATABASE_URL, DATABASE_USER and DATABASE_PASSWORD`() {
        contextRunner
            .withPropertyValues(
                "DATABASE_URL=jdbc:postgresql://db.example/flowtask",
                "DATABASE_USER=utilizador",
                "DATABASE_PASSWORD=palavra-passe",
            )
            .run { context ->
                val environment = context.environment
                assertEquals("jdbc:postgresql://db.example/flowtask", environment.getProperty("spring.datasource.url"))
                assertEquals("utilizador", environment.getProperty("spring.datasource.username"))
                assertEquals("palavra-passe", environment.getProperty("spring.datasource.password"))
            }
    }

    @Test
    fun `secrets come from JWT_SECRET, GROQ_API_KEY and GOOGLE_CLIENT_ID`() {
        contextRunner
            .withPropertyValues(
                "JWT_SECRET=segredo-de-teste",
                "GROQ_API_KEY=chave-de-teste",
                "GOOGLE_CLIENT_ID=cliente-de-teste",
            )
            .run { context ->
                val properties = context.getBean(FlowTaskProperties::class.java)
                assertEquals("segredo-de-teste", properties.jwt.secret)
                assertEquals("chave-de-teste", properties.groq.apiKey)
                assertEquals("cliente-de-teste", properties.google.clientId)
            }
    }

    @Test
    fun `the Groq model defaults to whisper-large-v3-turbo`() {
        contextRunner.run { context ->
            assertEquals("whisper-large-v3-turbo", context.getBean(FlowTaskProperties::class.java).groq.model)
        }
    }
}
