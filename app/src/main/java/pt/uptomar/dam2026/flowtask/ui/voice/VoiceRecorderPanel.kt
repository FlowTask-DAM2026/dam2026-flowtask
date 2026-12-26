package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pt.uptomar.dam2026.flowtask.R

/** Tags usadas pelos testes de UI da gravação de áudio (issue #37). */
object VoiceRecorderTags {
    const val START_BUTTON = "voice_recorder_start"
    const val STOP_BUTTON = "voice_recorder_stop"
    const val SEND_BUTTON = "voice_recorder_send"
    const val DISCARD_BUTTON = "voice_recorder_discard"
    const val TIMER_TEXT = "voice_recorder_timer"
}

/** Estado da gravação de um comando de voz (ADR-0005, issue #37). */
sealed interface VoiceRecordingState {
    data object Idle : VoiceRecordingState

    data class Recording(
        val elapsedSeconds: Int,
        val maxSeconds: Int = VoiceAudioRecorder.MAX_DURATION_SECONDS,
    ) : VoiceRecordingState

    data class Recorded(
        val audioFile: File,
        val durationSeconds: Int,
        val reachedMaxDuration: Boolean = false,
    ) : VoiceRecordingState

    data class Error(@StringRes val messageRes: Int) : VoiceRecordingState
}

/**
 * Controlador da gravação de voz: coordena arranque, contagem até ao limite de 30 segundos,
 * paragem automática e limpeza do ficheiro temporário da cache após envio ou descarte (issue #37).
 */
class VoiceRecorderController(
    private val recorder: VoiceAudioRecorder,
    private val maxDurationSeconds: Int = VoiceAudioRecorder.MAX_DURATION_SECONDS,
) {

    private val _state = MutableStateFlow<VoiceRecordingState>(VoiceRecordingState.Idle)
    val state: StateFlow<VoiceRecordingState> = _state.asStateFlow()

    fun startRecording() {
        discardPreviousIfRecorded()
        try {
            recorder.start(
                maxDurationMs = maxDurationSeconds * 1000,
                onMaxDurationReached = { stopRecording(reachedMaxDuration = true) },
            )
            _state.value = VoiceRecordingState.Recording(elapsedSeconds = 0, maxSeconds = maxDurationSeconds)
        } catch (_: IOException) {
            _state.value = VoiceRecordingState.Error(R.string.voice_recorder_error_start)
        }
    }

    /** Deve ser chamado a cada segundo enquanto o estado for [VoiceRecordingState.Recording]. */
    fun onTickSecond() {
        val current = _state.value as? VoiceRecordingState.Recording ?: return
        val nextSecond = current.elapsedSeconds + 1
        if (nextSecond >= maxDurationSeconds) {
            stopRecording(reachedMaxDuration = true)
        } else {
            _state.value = current.copy(elapsedSeconds = nextSecond)
        }
    }

    fun stopRecording(reachedMaxDuration: Boolean = false) {
        val current = _state.value as? VoiceRecordingState.Recording ?: return
        val file = recorder.stop()
        val duration = if (reachedMaxDuration) maxDurationSeconds else maxOf(1, current.elapsedSeconds)
        if (file == null || !file.exists() || file.length() == 0L) {
            recorder.deleteCachedAudio(file)
            _state.value = VoiceRecordingState.Error(R.string.voice_recorder_error_empty)
            return
        }
        _state.value = VoiceRecordingState.Recorded(
            audioFile = file,
            durationSeconds = duration,
            reachedMaxDuration = reachedMaxDuration,
        )
    }

    /** Descarta a gravação atual (ou cancela se estiver a gravar) e apaga o ficheiro temporário. */
    fun discard() {
        when (val current = _state.value) {
            is VoiceRecordingState.Recording -> recorder.cancel()
            is VoiceRecordingState.Recorded -> recorder.deleteCachedAudio(current.audioFile)
            else -> Unit
        }
        _state.value = VoiceRecordingState.Idle
    }

    /** Apaga o ficheiro temporário da cache após envio bem-sucedido para o backend (issue #37). */
    fun onAudioSent(file: File) {
        recorder.deleteCachedAudio(file)
        if ((_state.value as? VoiceRecordingState.Recorded)?.audioFile == file) {
            _state.value = VoiceRecordingState.Idle
        }
    }

    private fun discardPreviousIfRecorded() {
        val current = _state.value as? VoiceRecordingState.Recorded ?: return
        recorder.deleteCachedAudio(current.audioFile)
    }
}

/** Formata segundos no formato `MM:SS` (ex.: `00:15`). */
fun formatRecordingDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
}

/**
 * Painel reutilizável de gravação de comando de voz com indicador visual, temporizador até 30 s e
 * ações de gravar, parar, enviar e descartar (ADR-0005, issue #37).
 */
@Composable
fun VoiceRecorderPanel(
    state: VoiceRecordingState,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onSendAudio: (File) -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state) {
                VoiceRecordingState.Idle -> {
                    Text(
                        text = stringResource(R.string.voice_recorder_ready_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.voice_recorder_ready_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onStartRecording,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(VoiceRecorderTags.START_BUTTON),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mic),
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(18.dp),
                        )
                        Text(stringResource(R.string.voice_recorder_start))
                    }
                }

                is VoiceRecordingState.Recording -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mic),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = stringResource(R.string.voice_recorder_recording_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.voice_recorder_timer_format,
                            formatRecordingDuration(state.elapsedSeconds),
                            formatRecordingDuration(state.maxSeconds),
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.testTag(VoiceRecorderTags.TIMER_TEXT),
                    )
                    LinearProgressIndicator(
                        progress = { (state.elapsedSeconds.toFloat() / state.maxSeconds.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = onStopRecording,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(VoiceRecorderTags.STOP_BUTTON),
                    ) {
                        Text(stringResource(R.string.voice_recorder_stop))
                    }
                }

                is VoiceRecordingState.Recorded -> {
                    Text(
                        text = stringResource(R.string.voice_recorder_recorded_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(
                            R.string.voice_recorder_recorded_duration,
                            formatRecordingDuration(state.durationSeconds),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (state.reachedMaxDuration) {
                        Text(
                            text = stringResource(R.string.voice_recorder_max_reached),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDiscard,
                            modifier = Modifier
                                .weight(1f)
                                .testTag(VoiceRecorderTags.DISCARD_BUTTON),
                        ) {
                            Text(stringResource(R.string.voice_recorder_discard))
                        }
                        Button(
                            onClick = { onSendAudio(state.audioFile) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(VoiceRecorderTags.SEND_BUTTON),
                        ) {
                            Text(stringResource(R.string.voice_recorder_send))
                        }
                    }
                }

                is VoiceRecordingState.Error -> {
                    Text(
                        text = stringResource(state.messageRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(
                        onClick = onStartRecording,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(VoiceRecorderTags.START_BUTTON),
                    ) {
                        Text(stringResource(R.string.voice_recorder_start))
                    }
                }
            }
        }
    }
}
