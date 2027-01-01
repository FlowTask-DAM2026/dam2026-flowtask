package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.EmptyEventGateway
import pt.uptomar.dam2026.flowtask.data.repository.EmptyTaskGateway
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway
import pt.uptomar.dam2026.flowtask.di.appViewModelFactory
import pt.uptomar.dam2026.flowtask.parser.VoiceCommandAction
import pt.uptomar.dam2026.flowtask.ui.boards.SampleBoardGateway
import pt.uptomar.dam2026.flowtask.ui.boards.TaskForm
import pt.uptomar.dam2026.flowtask.ui.boards.TaskFormValues
import pt.uptomar.dam2026.flowtask.ui.calendar.EventForm
import pt.uptomar.dam2026.flowtask.ui.calendar.EventFormValues

/** Tags usadas pelos testes de UI do ecrã de confirmação de comando de voz (issue #43). */
object ConfirmationScreenTags {
    const val TRANSCRIPT_FIELD = "confirmation_transcript_field"
    const val REPARSE_BUTTON = "confirmation_reparse_button"
    const val ACTION_TASK_CHIP = "confirmation_action_task"
    const val ACTION_EVENT_CHIP = "confirmation_action_event"
    const val CREATE_MISSING_BOARD_BUTTON = "confirmation_create_missing_board"
    const val CANCEL_BUTTON = "confirmation_cancel_button"
    const val RECORD_AGAIN_BUTTON = "confirmation_record_again_button"
}

/**
 * Ecrã obrigatório de confirmação de comando de voz (ADR-0012, issue #43): apresenta o texto
 * transcrito editável, botão "Interpretar de novo", formulário de tarefa (#28) ou evento (#32)
 * pré-preenchido e só executa a criação quando o utilizador toca explicitamente em "Criar".
 */
@Composable
fun VoiceConfirmationScreen(
    initialTranscript: String,
    onBack: () -> Unit,
    onRecordAgain: () -> Unit = onBack,
    onCancel: () -> Unit = onBack,
    onTaskCreated: (Long) -> Unit = {},
    onEventCreated: (LocalDate) -> Unit = {},
    boardGateway: BoardGateway = SampleBoardGateway,
    taskGateway: TaskGateway = EmptyTaskGateway,
    eventGateway: EventGateway = EmptyEventGateway,
    lastUsedBoardIdFlow: Flow<Long?> = flowOf(null),
    viewModel: ConfirmationViewModel = viewModel(
        key = "voice_confirmation_$initialTranscript",
        factory = appViewModelFactory {
            ConfirmationViewModel(
                initialTranscript = initialTranscript,
                boardGateway = boardGateway,
                taskGateway = taskGateway,
                eventGateway = eventGateway,
                lastUsedBoardIdFlow = lastUsedBoardIdFlow,
            )
        },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.createdDestination) {
        when (val destination = uiState.createdDestination) {
            is VoiceCreatedDestination.OpenBoard -> onTaskCreated(destination.boardId)
            is VoiceCreatedDestination.OpenCalendar -> onEventCreated(destination.date)
            null -> Unit
        }
    }

    VoiceConfirmationScreenContent(
        uiState = uiState,
        onTranscriptChanged = viewModel::onTranscriptChanged,
        onReparse = viewModel::reparse,
        onSelectAction = viewModel::selectAction,
        onCreateMissingBoard = viewModel::createMissingBoard,
        onConfirmTask = viewModel::confirmTask,
        onConfirmEvent = viewModel::confirmEvent,
        onCancel = onCancel,
        onRecordAgain = onRecordAgain,
        onBack = onBack,
        onSnackbarDismissed = viewModel::onSnackbarDismissed,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceConfirmationScreenContent(
    uiState: ConfirmationUiState,
    onTranscriptChanged: (String) -> Unit,
    onReparse: () -> Unit,
    onSelectAction: (VoiceCommandAction) -> Unit,
    onCreateMissingBoard: () -> Unit,
    onConfirmTask: (TaskFormValues) -> Unit,
    onConfirmEvent: (EventFormValues) -> Unit,
    onCancel: () -> Unit,
    onRecordAgain: () -> Unit,
    onBack: () -> Unit,
    onSnackbarDismissed: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onSnackbarDismissed()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.confirmation_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !uiState.isSubmitting) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = uiState.transcript,
                onValueChange = onTranscriptChanged,
                label = { Text(stringResource(R.string.confirmation_transcript_label)) },
                maxLines = 3,
                enabled = !uiState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ConfirmationScreenTags.TRANSCRIPT_FIELD),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onReparse,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.testTag(ConfirmationScreenTags.REPARSE_BUTTON),
                ) {
                    Text(stringResource(R.string.confirmation_reparse_action))
                }
                TextButton(
                    onClick = onRecordAgain,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.testTag(ConfirmationScreenTags.RECORD_AGAIN_BUTTON),
                ) {
                    Text(stringResource(R.string.confirmation_record_again_action))
                }
                TextButton(
                    onClick = onCancel,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.testTag(ConfirmationScreenTags.CANCEL_BUTTON),
                ) {
                    Text(stringResource(R.string.confirmation_cancel_action))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = uiState.selectedAction == VoiceCommandAction.CREATE_TASK,
                    onClick = { onSelectAction(VoiceCommandAction.CREATE_TASK) },
                    enabled = !uiState.isSubmitting,
                    label = { Text(stringResource(R.string.confirmation_action_create_task)) },
                    modifier = Modifier.testTag(ConfirmationScreenTags.ACTION_TASK_CHIP),
                )
                FilterChip(
                    selected = uiState.selectedAction == VoiceCommandAction.CREATE_EVENT,
                    onClick = { onSelectAction(VoiceCommandAction.CREATE_EVENT) },
                    enabled = !uiState.isSubmitting,
                    label = { Text(stringResource(R.string.confirmation_action_create_event)) },
                    modifier = Modifier.testTag(ConfirmationScreenTags.ACTION_EVENT_CHIP),
                )
            }

            if (uiState.selectedAction == VoiceCommandAction.CREATE_TASK && uiState.unmatchedBoardName != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.confirmation_unmatched_board_message,
                                uiState.unmatchedBoardName,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(
                            onClick = onCreateMissingBoard,
                            enabled = !uiState.isCreatingBoard && !uiState.isSubmitting,
                            modifier = Modifier.testTag(ConfirmationScreenTags.CREATE_MISSING_BOARD_BUTTON),
                        ) {
                            Text(
                                stringResource(
                                    R.string.confirmation_create_board_action,
                                    uiState.unmatchedBoardName,
                                ),
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                key(uiState.parseVersion, uiState.selectedAction) {
                    when (uiState.selectedAction) {
                        VoiceCommandAction.CREATE_TASK -> {
                            TaskForm(
                                boards = uiState.boards,
                                initialValues = uiState.taskInitialValues,
                                isEditing = false,
                                isSaving = uiState.isSubmitting,
                                submitLabel = stringResource(R.string.confirmation_create_button),
                                onSubmit = onConfirmTask,
                            )
                        }

                        VoiceCommandAction.CREATE_EVENT -> {
                            EventForm(
                                initialValues = uiState.eventInitialValues,
                                isEditing = false,
                                isSaving = uiState.isSubmitting,
                                submitLabel = stringResource(R.string.confirmation_create_button),
                                onSubmit = onConfirmEvent,
                            )
                        }
                    }
                }
            }
        }
    }
}
