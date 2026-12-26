package pt.uptomar.dam2026.flowtask.backend.voice

import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import pt.uptomar.dam2026.flowtask.backend.error.InvalidFieldException
import pt.uptomar.dam2026.flowtask.backend.error.PayloadTooLargeException

/**
 * Validação de tamanho/formato de áudio e encaminhamento para o serviço de transcrição
 * (ADR-0005, issue #35).
 */
@Service
class VoiceService(
    private val transcriptionClient: SpeechTranscriptionClient,
) {

    fun transcribe(audio: MultipartFile): VoiceTranscriptionResponse {
        if (audio.isEmpty) {
            throw InvalidFieldException("audio", "O ficheiro de áudio está vazio.")
        }
        if (audio.size > MAX_AUDIO_BYTES) {
            throw PayloadTooLargeException("O ficheiro de áudio excede o limite máximo de 5 MB.")
        }

        val fileName = audio.originalFilename?.trim()?.takeIf { it.isNotEmpty() } ?: "comando.m4a"
        val normalizedContentType = audio.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val extension = fileName.substringAfterLast('.', "").lowercase()

        if (!isSupportedFormat(extension, normalizedContentType)) {
            throw InvalidFieldException("audio", "Formato de áudio não suportado. Usa m4a, webm ou wav.")
        }

        val resolvedContentType = normalizedContentType.takeIf { it.isNotEmpty() && it != "application/octet-stream" }
            ?: defaultContentTypeFor(extension)

        val text = transcriptionClient.transcribe(
            audioBytes = audio.bytes,
            fileName = fileName,
            contentType = resolvedContentType,
        ).trim()

        if (text.isEmpty()) {
            throw InvalidFieldException("audio", "Não foi possível detetar fala no áudio. Tenta gravar novamente.")
        }

        return VoiceTranscriptionResponse(texto = text)
    }

    private fun isSupportedFormat(extension: String, contentType: String): Boolean {
        if (extension in SUPPORTED_EXTENSIONS) return true
        if (contentType in SUPPORTED_CONTENT_TYPES) return true
        return false
    }

    private fun defaultContentTypeFor(extension: String): String = when (extension) {
        "m4a", "mp4" -> "audio/mp4"
        "webm" -> "audio/webm"
        "wav" -> "audio/wav"
        else -> "audio/mp4"
    }

    companion object {
        const val MAX_AUDIO_BYTES: Long = 5L * 1024L * 1024L
        val SUPPORTED_EXTENSIONS = setOf("m4a", "mp4", "webm", "wav")
        val SUPPORTED_CONTENT_TYPES = setOf(
            "audio/mp4",
            "audio/m4a",
            "audio/x-m4a",
            "audio/webm",
            "audio/wav",
            "audio/x-wav",
            "audio/wave",
            "video/mp4",
            "video/webm",
        )
    }
}
