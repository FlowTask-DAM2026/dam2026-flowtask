package pt.uptomar.dam2026.flowtask.backend.voice

import org.slf4j.LoggerFactory
import org.springframework.core.io.ByteArrayResource
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import pt.uptomar.dam2026.flowtask.backend.config.FlowTaskProperties
import pt.uptomar.dam2026.flowtask.backend.error.BadGatewayException
import pt.uptomar.dam2026.flowtask.backend.error.TooManyRequestsException
import tools.jackson.databind.ObjectMapper

/** Cliente externo de transcrição de áudio para texto (ADR-0005, issue #35). */
interface SpeechTranscriptionClient {
    fun transcribe(audioBytes: ByteArray, fileName: String, contentType: String): String
}

/**
 * Integração com o endpoint OpenAI-compatible da Groq (`POST /audio/transcriptions`) usando o
 * `RestClient` incluído no Spring Boot (ADR-0005, issue #35).
 *
 * A chave `GROQ_API_KEY` é enviada apenas no cabeçalho `Authorization` para a Groq e nunca é
 * escrita em logs nem devolvida em mensagens de erro.
 */
@Component
class GroqTranscriptionClient(
    private val properties: FlowTaskProperties,
    private val objectMapper: ObjectMapper,
) : SpeechTranscriptionClient {

    private val logger = LoggerFactory.getLogger(javaClass)

    override fun transcribe(audioBytes: ByteArray, fileName: String, contentType: String): String {
        val apiKey = properties.groq.apiKey.trim()
        if (apiKey.isEmpty()) {
            throw BadGatewayException("O serviço de transcrição de voz não está configurado no servidor.")
        }

        val url = properties.groq.baseUrl.trimEnd('/') + "/audio/transcriptions"
        val fileResource = object : ByteArrayResource(audioBytes) {
            override fun getFilename(): String = fileName
        }

        val fileHeaders = HttpHeaders().apply {
            this.contentType = runCatching { MediaType.parseMediaType(contentType) }
                .getOrDefault(MediaType.APPLICATION_OCTET_STREAM)
        }
        val body = LinkedMultiValueMap<String, Any>().apply {
            add("file", HttpEntity(fileResource, fileHeaders))
            add("model", properties.groq.model)
            add("language", DEFAULT_LANGUAGE)
            add("response_format", "json")
        }

        val rawResponse = try {
            RestClient.create()
                .post()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer $apiKey")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(String::class.java)
        } catch (ex: RestClientResponseException) {
            val statusCode = ex.statusCode.value()
            // Regista apenas o código HTTP, nunca o cabeçalho nem a chave da API.
            logger.warn("Transcrição na Groq falhou com HTTP {}", statusCode)
            if (statusCode == 429) {
                throw TooManyRequestsException("Limite de transcrições atingido. Tenta novamente dentro de instantes.")
            }
            throw BadGatewayException("Não foi possível transcrever o áudio neste momento. Tenta novamente.")
        } catch (ex: RestClientException) {
            logger.warn("Erro de rede ao contactar a Groq: {}", ex.javaClass.simpleName)
            throw BadGatewayException("Não foi possível contactar o serviço de transcrição. Tenta novamente.")
        }

        if (rawResponse.isNullOrBlank()) {
            throw BadGatewayException("O serviço de transcrição devolveu uma resposta vazia.")
        }

        return try {
            objectMapper.readTree(rawResponse).path("text").asText("").trim()
        } catch (_: Exception) {
            throw BadGatewayException("Não foi possível ler a resposta do serviço de transcrição.")
        }
    }

    companion object {
        const val DEFAULT_LANGUAGE = "pt"
    }
}
