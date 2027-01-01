package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.repository.EmptyVoiceGateway
import pt.uptomar.dam2026.flowtask.data.repository.VoiceGateway
import pt.uptomar.dam2026.flowtask.di.appViewModelFactory
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Tags usadas pelos testes de UI da transcrição de voz (issue #38). */
object VoiceUploadTags {
    const val STATUS_CARD = "voice_upload_status_card"
    const val TRANSCRIPT_TEXT = "voice_upload_transcript_text"
    const val CONFIRM_BUTTON = "voice_upload_confirm_button"
    const val RETRY_BUTTON = "voice_upload_retry_button"
    const val RECORD_AGAIN_BUTTON = "voice_upload_record_again_button"
}

/**
 * Ecrã principal de comando de voz: permissão do microfone (#36), gravação de áudio (#37) e envio
 * multipart para `/api/voice/transcribe` com estados de progresso, erro e texto transcrito (#38).
 */
@Composable
fun VoiceScreen(
    onConfirm: () -> Unit,
    onHelp: () -> Unit,
    onBack: () -> Unit,
    voiceGateway: VoiceGateway = EmptyVoiceGateway,
    onTranscribed: (String) -> Unit = { onConfirm() },
    viewModel: VoiceViewModel = viewModel(
        factory = appViewModelFactory { VoiceViewModel(gateway = voiceGateway) },
    ),
) {
    val context = LocalContext.current
    val recorderController = remember(context) {
        VoiceRecorderController(recorder = AndroidVoiceAudioRecorder(context))
    }
    val recordingState by recorderController.state.collectAsStateWithLifecycle()
    val transcriptionState by viewModel.transcriptionState.collectAsStateWithLifecycle()

    LaunchedEffect(recordingState is VoiceRecordingState.Recording) {
        while (recorderController.state.value is VoiceRecordingState.Recording) {
            delay(1000L)
            recorderController.onTickSecond()
        }
    }

    DisposableEffect(recorderController) {
        onDispose { recorderController.discard() }
    }

    VoicePermissionRoute(
        onConfirm = onConfirm,
        onHelp = onHelp,
        onBack = onBack,
        grantedContent = {
            if (transcriptionState is VoiceTranscriptionUiState.Idle) {
                VoiceRecorderPanel(
                    state = recordingState,
                    onStartRecording = recorderController::startRecording,
                    onStopRecording = { recorderController.stopRecording() },
                    onSendAudio = { file ->
                        viewModel.submitAudio(file)
                    },
                    onDiscard = recorderController::discard,
                )
            } else {
                VoiceTranscriptionStatusCard(
                    state = transcriptionState,
                    onConfirmTranscript = onTranscribed,
                    onRetry = viewModel::retryLastAudio,
                    onRecordAgain = {
                        viewModel.reset()
                        recorderController.discard()
                    },
                )
            }
        },
    )
}

/** Cartão de estado do envio e transcrição de áudio (ADR-0005, issue #38). */
@Composable
fun VoiceTranscriptionStatusCard(
    state: VoiceTranscriptionUiState,
    onConfirmTranscript: (String) -> Unit,
    onRetry: () -> Unit,
    onRecordAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag(VoiceUploadTags.STATUS_CARD),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state) {
                VoiceTranscriptionUiState.Idle -> Unit

                is VoiceTranscriptionUiState.Sending -> {
                    VoiceUploadProgressRow(stringResource(R.string.voice_upload_sending))
                }

                is VoiceTranscriptionUiState.Transcribing -> {
                    VoiceUploadProgressRow(stringResource(R.string.voice_upload_transcribing))
                }

                is VoiceTranscriptionUiState.Transcribed -> {
                    Text(
                        text = stringResource(R.string.voice_upload_result_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = state.text,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.testTag(VoiceUploadTags.TRANSCRIPT_TEXT),
                    )
                    Button(
                        onClick = { onConfirmTranscript(state.text) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(VoiceUploadTags.CONFIRM_BUTTON),
                    ) {
                        Text(stringResource(R.string.voice_upload_confirm_action))
                    }
                    OutlinedButton(
                        onClick = onRecordAgain,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(VoiceUploadTags.RECORD_AGAIN_BUTTON),
                    ) {
                        Text(stringResource(R.string.voice_upload_record_again_action))
                    }
                }

                is VoiceTranscriptionUiState.Error -> {
                    val errorText = state.customMessage
                        ?: state.messageRes?.let { stringResource(it) }
                        ?: stringResource(R.string.voice_upload_error_generic)
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    if (state.audioFile != null) {
                        Button(
                            onClick = onRetry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(VoiceUploadTags.RETRY_BUTTON),
                        ) {
                            Text(stringResource(R.string.voice_upload_retry_action))
                        }
                    }
                    OutlinedButton(
                        onClick = onRecordAgain,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(VoiceUploadTags.RECORD_AGAIN_BUTTON),
                    ) {
                        Text(stringResource(R.string.voice_upload_record_again_action))
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceUploadProgressRow(label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Mostra o que foi entendido do comando, editável, antes de executar (ADR-0012, issue #43). */
@Composable
fun ConfirmationScreen(
    onBack: () -> Unit,
    initialTranscript: String = "",
    onRecordAgain: () -> Unit = onBack,
    onCancel: () -> Unit = onBack,
    onTaskCreated: (Long) -> Unit = {},
    onEventCreated: (java.time.LocalDate) -> Unit = {},
    boardGateway: pt.uptomar.dam2026.flowtask.data.repository.BoardGateway =
        pt.uptomar.dam2026.flowtask.ui.boards.SampleBoardGateway,
    taskGateway: pt.uptomar.dam2026.flowtask.data.repository.TaskGateway =
        pt.uptomar.dam2026.flowtask.data.repository.EmptyTaskGateway,
    eventGateway: pt.uptomar.dam2026.flowtask.data.repository.EventGateway =
        pt.uptomar.dam2026.flowtask.data.repository.EmptyEventGateway,
    lastUsedBoardIdFlow: kotlinx.coroutines.flow.Flow<Long?> = kotlinx.coroutines.flow.flowOf(null),
) {
    VoiceConfirmationScreen(
        initialTranscript = initialTranscript,
        onBack = onBack,
        onRecordAgain = onRecordAgain,
        onCancel = onCancel,
        onTaskCreated = onTaskCreated,
        onEventCreated = onEventCreated,
        boardGateway = boardGateway,
        taskGateway = taskGateway,
        eventGateway = eventGateway,
        lastUsedBoardIdFlow = lastUsedBoardIdFlow,
    )
}

@Preview(showBackground = true)
@Composable
private fun VoiceScreenPreview() {
    FlowTaskTheme {
        VoiceTranscriptionStatusCard(
            state = VoiceTranscriptionUiState.Transcribed("Cria uma tarefa, board: Pessoal, titulo: estudar DAM"),
            onConfirmTranscript = {},
            onRetry = {},
            onRecordAgain = {},
        )
    }
}
