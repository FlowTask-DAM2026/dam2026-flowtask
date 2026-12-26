package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.repository.VoiceGateway
import pt.uptomar.dam2026.flowtask.data.repository.VoiceTranscriptionResult

/** Estado do envio e transcrição do áudio gravado (ADR-0005, issue #38). */
sealed interface VoiceTranscriptionUiState {
    data object Idle : VoiceTranscriptionUiState
    data class Sending(val audioFile: File) : VoiceTranscriptionUiState
    data class Transcribing(val audioFile: File) : VoiceTranscriptionUiState
    data class Transcribed(val text: String) : VoiceTranscriptionUiState
    data class Error(
        val audioFile: File?,
        @StringRes val messageRes: Int? = null,
        val customMessage: String? = null,
    ) : VoiceTranscriptionUiState
}

/**
 * ViewModel do ecrã de voz: envia o áudio gravado ao [VoiceGateway], expõe os estados
 * "a enviar", "a transcrever", sucesso e erro (sem rede, limite atingido, áudio sem fala) e apaga
 * o ficheiro temporário após uma transcrição bem-sucedida (issue #38).
 */
class VoiceViewModel(
    private val gateway: VoiceGateway,
    private val deleteFile: (File) -> Unit = { file -> runCatching { file.delete() } },
    private val externalScope: CoroutineScope? = null,
) : ViewModel() {

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _transcriptionState = MutableStateFlow<VoiceTranscriptionUiState>(VoiceTranscriptionUiState.Idle)
    val transcriptionState: StateFlow<VoiceTranscriptionUiState> = _transcriptionState.asStateFlow()

    fun submitAudio(audioFile: File) {
        if (_transcriptionState.value is VoiceTranscriptionUiState.Sending ||
            _transcriptionState.value is VoiceTranscriptionUiState.Transcribing
        ) {
            return
        }

        _transcriptionState.value = VoiceTranscriptionUiState.Sending(audioFile)
        scope.launch {
            _transcriptionState.value = VoiceTranscriptionUiState.Transcribing(audioFile)
            when (val result = gateway.transcribeAudio(audioFile)) {
                is VoiceTranscriptionResult.Success -> {
                    deleteFile(audioFile)
                    _transcriptionState.value = VoiceTranscriptionUiState.Transcribed(result.text)
                }

                VoiceTranscriptionResult.NoNetwork -> {
                    _transcriptionState.value = VoiceTranscriptionUiState.Error(
                        audioFile = audioFile,
                        messageRes = R.string.voice_upload_error_offline,
                    )
                }

                VoiceTranscriptionResult.RateLimited -> {
                    _transcriptionState.value = VoiceTranscriptionUiState.Error(
                        audioFile = audioFile,
                        messageRes = R.string.voice_upload_error_rate_limit,
                    )
                }

                VoiceTranscriptionResult.NoSpeechDetected -> {
                    deleteFile(audioFile)
                    _transcriptionState.value = VoiceTranscriptionUiState.Error(
                        audioFile = null,
                        messageRes = R.string.voice_upload_error_no_speech,
                    )
                }

                is VoiceTranscriptionResult.Error -> {
                    _transcriptionState.value = VoiceTranscriptionUiState.Error(
                        audioFile = audioFile,
                        customMessage = result.message,
                    )
                }
            }
        }
    }

    fun retryLastAudio() {
        val current = _transcriptionState.value as? VoiceTranscriptionUiState.Error ?: return
        val file = current.audioFile ?: return
        submitAudio(file)
    }

    fun reset() {
        val errorFile = (_transcriptionState.value as? VoiceTranscriptionUiState.Error)?.audioFile
        if (errorFile != null) {
            deleteFile(errorFile)
        }
        _transcriptionState.value = VoiceTranscriptionUiState.Idle
    }
}
