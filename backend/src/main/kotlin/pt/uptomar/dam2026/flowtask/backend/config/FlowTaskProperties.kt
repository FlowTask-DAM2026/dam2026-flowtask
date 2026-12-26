package pt.uptomar.dam2026.flowtask.backend.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Configuração própria da FlowTask, lida da secção `flowtask` do `application.yml`, que por sua
 * vez a lê das variáveis de ambiente (JWT_SECRET, GROQ_API_KEY, GOOGLE_CLIENT_ID).
 *
 * As classes que precisam destes valores recebem esta classe no construtor, em vez de lerem
 * variáveis de ambiente diretamente.
 */
@ConfigurationProperties(prefix = "flowtask")
data class FlowTaskProperties(
    val jwt: Jwt = Jwt(),
    val groq: Groq = Groq(),
    val google: Google = Google(),
) {
    /** Assinatura dos tokens JWT emitidos pelo backend (ADR-0007). */
    data class Jwt(val secret: String = "")

    /** Transcrição de voz na Groq (ADR-0005). O modelo pode trocar-se sem mudar código. */
    data class Groq(
        val apiKey: String = "",
        val model: String = "whisper-large-v3-turbo",
        val baseUrl: String = "https://api.groq.com/openai/v1",
    )

    /** Validação dos ID tokens do login com Google (ADR-0007). */
    data class Google(val clientId: String = "")
}
