package pt.uptomar.dam2026.flowtask.data.repository

import java.io.File
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import pt.uptomar.dam2026.flowtask.data.remote.ApiHttpException
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskRemoteException
import pt.uptomar.dam2026.flowtask.data.remote.NoNetworkException
import pt.uptomar.dam2026.flowtask.data.remote.VoiceApi
import pt.uptomar.dam2026.flowtask.data.remote.executeApiCall

/** Resultado tipado da transcrição de áudio no backend (ADR-0005, issue #38). */
sealed interface VoiceTranscriptionResult {
    data class Success(val text: String) : VoiceTranscriptionResult
    data object NoNetwork : VoiceTranscriptionResult
    data object RateLimited : VoiceTranscriptionResult
    data object NoSpeechDetected : VoiceTranscriptionResult
    data class Error(val message: String) : VoiceTranscriptionResult
}

/** Contrato de envio de áudio e receção de texto consumido pelo [pt.uptomar.dam2026.flowtask.ui.voice.VoiceViewModel]. */
interface VoiceGateway {
    suspend fun transcribeAudio(audioFile: File): VoiceTranscriptionResult
}

/**
 * Repositório de voz que envia o ficheiro gravado em `multipart/form-data` para
 * `POST /api/voice/transcribe` e traduz os erros de rede, quota (429) e áudio sem fala (ADR-0005,
 * issue #38).
 */
class VoiceRepository(
    private val voiceApi: VoiceApi,
    private val json: Json = FlowTaskNetwork.defaultJson,
) : VoiceGateway {

    override suspend fun transcribeAudio(audioFile: File): VoiceTranscriptionResult {
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return VoiceTranscriptionResult.NoSpeechDetected
        }

        val mediaType = mediaTypeFor(audioFile.name).toMediaType()
        val part = MultipartBody.Part.createFormData(
            name = AUDIO_PART_NAME,
            filename = audioFile.name,
            body = audioFile.asRequestBody(mediaType),
        )

        return try {
            val response = executeApiCall(json) { voiceApi.transcribe(part) }
            val text = response.texto.trim()
            if (text.isEmpty()) {
                VoiceTranscriptionResult.NoSpeechDetected
            } else {
                VoiceTranscriptionResult.Success(text)
            }
        } catch (_: NoNetworkException) {
            VoiceTranscriptionResult.NoNetwork
        } catch (ex: ApiHttpException) {
            when {
                ex.statusCode == 429 || ex.codigo == "LIMITE_ATINGIDO" -> VoiceTranscriptionResult.RateLimited
                ex.statusCode == 400 && ex.campos.containsKey(AUDIO_PART_NAME) -> VoiceTranscriptionResult.NoSpeechDetected
                else -> VoiceTranscriptionResult.Error(ex.message)
            }
        } catch (ex: FlowTaskRemoteException) {
            VoiceTranscriptionResult.Error(ex.message)
        }
    }

    private fun mediaTypeFor(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "wav" -> "audio/wav"
        "webm" -> "audio/webm"
        else -> "audio/mp4"
    }

    companion object {
        const val AUDIO_PART_NAME = "audio"
    }
}

/** Implementação provisória sem rede usada em pré-visualizações e testes de navegação. */
object EmptyVoiceGateway : VoiceGateway {
    override suspend fun transcribeAudio(audioFile: File): VoiceTranscriptionResult =
        VoiceTranscriptionResult.NoNetwork
}
