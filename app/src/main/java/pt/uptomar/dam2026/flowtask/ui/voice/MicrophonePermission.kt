package pt.uptomar.dam2026.flowtask.ui.voice

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskScaffold

/** Tags usadas pelos testes de UI do fluxo de permissão do microfone (issue #36). */
object VoicePermissionTags {
    const val STATUS_CARD = "voice_permission_card"
    const val REQUEST_BUTTON = "voice_permission_request"
    const val OPEN_SETTINGS_BUTTON = "voice_permission_open_settings"
}

/**
 * Estado da permissão `RECORD_AUDIO` no ecrã de voz (ADR-0005, issue #36).
 */
enum class MicrophonePermissionState {
    /** Antes do primeiro pedido: mostra a explicação e a nota de privacidade antes de abrir o diálogo do Android. */
    NEEDS_EXPLANATION,

    /** O utilizador recusou uma vez, mas o Android ainda permite voltar a pedir. */
    DENIED_CAN_RETRY,

    /** O utilizador recusou permanentemente ("Não voltar a perguntar"): orienta para as definições da app. */
    DENIED_PERMANENTLY,

    /** Permissão concedida: pronto para gravar comandos de voz. */
    GRANTED,
}

/**
 * Calcula o estado inicial da permissão ao abrir ou retomar o ecrã de voz.
 *
 * Se o utilizador entretanto ativou o microfone nas definições do sistema, passa imediatamente a
 * [MicrophonePermissionState.GRANTED]. Se já estava num estado de recusa e continua sem permissão,
 * preserva esse estado para não esconder as instruções de recuperação.
 */
fun resolveInitialMicrophonePermissionState(
    hasPermission: Boolean,
    previousState: MicrophonePermissionState? = null,
): MicrophonePermissionState = when {
    hasPermission -> MicrophonePermissionState.GRANTED
    previousState == MicrophonePermissionState.DENIED_CAN_RETRY -> MicrophonePermissionState.DENIED_CAN_RETRY
    previousState == MicrophonePermissionState.DENIED_PERMANENTLY -> MicrophonePermissionState.DENIED_PERMANENTLY
    else -> MicrophonePermissionState.NEEDS_EXPLANATION
}

/**
 * Traduz a resposta do diálogo do sistema Android num [MicrophonePermissionState].
 *
 * Quando `granted == false` e `shouldShowRationale == false` após um pedido explícito, o Android
 * bloqueou novos diálogos automáticos, pelo que o único caminho é abrir as definições da aplicação.
 */
fun resolveMicrophonePermissionResult(
    granted: Boolean,
    shouldShowRationale: Boolean,
): MicrophonePermissionState = when {
    granted -> MicrophonePermissionState.GRANTED
    shouldShowRationale -> MicrophonePermissionState.DENIED_CAN_RETRY
    else -> MicrophonePermissionState.DENIED_PERMANENTLY
}

/** Ecrã de voz com gestão completa da permissão `RECORD_AUDIO` em tempo de execução. */
@Composable
fun VoicePermissionRoute(
    onConfirm: () -> Unit,
    onHelp: () -> Unit,
    onBack: () -> Unit,
    grantedContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var permissionState by rememberSaveable {
        mutableStateOf(
            resolveInitialMicrophonePermissionState(
                hasPermission = context.hasRecordAudioPermission(),
            ),
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        val shouldShowRationale = context.findActivity()?.let { activity ->
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
        } ?: false
        permissionState = resolveMicrophonePermissionResult(
            granted = isGranted,
            shouldShowRationale = shouldShowRationale,
        )
    }

    // Ao regressar das definições do Android, revalida a permissão sem exigir reiniciar o ecrã.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionState = resolveInitialMicrophonePermissionState(
                    hasPermission = context.hasRecordAudioPermission(),
                    previousState = permissionState,
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    VoiceScreenContent(
        permissionState = permissionState,
        onRequestPermission = { launcher.launch(Manifest.permission.RECORD_AUDIO) },
        onOpenSettings = { context.openApplicationDetailsSettings() },
        onConfirm = onConfirm,
        onHelp = onHelp,
        onBack = onBack,
        grantedContent = grantedContent,
    )
}

/**
 * Conteúdo sem estado interno de sistema do ecrã de voz, reutilizado diretamente nos testes de UI
 * e nas pré-visualizações para validar cada estado da permissão.
 */
@Composable
fun VoiceScreenContent(
    permissionState: MicrophonePermissionState,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onConfirm: () -> Unit,
    onHelp: () -> Unit,
    onBack: () -> Unit,
    grantedContent: (@Composable () -> Unit)? = null,
) {
    FlowTaskScaffold(title = stringResource(R.string.voice_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MicrophonePermissionCard(
                permissionState = permissionState,
                onRequestPermission = onRequestPermission,
                onOpenSettings = onOpenSettings,
            )

            if (permissionState == MicrophonePermissionState.GRANTED && grantedContent != null) {
                grantedContent()
            }

            OutlinedButton(onClick = onConfirm) {
                Text(stringResource(R.string.voice_go_to_confirmation))
            }
            TextButton(onClick = onHelp) {
                Text(stringResource(R.string.voice_go_to_help))
            }
        }
    }
}

@Composable
private fun MicrophonePermissionCard(
    permissionState: MicrophonePermissionState,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(VoicePermissionTags.STATUS_CARD),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (permissionState) {
                MicrophonePermissionState.NEEDS_EXPLANATION -> {
                    Text(
                        text = stringResource(R.string.voice_permission_rationale_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.voice_permission_rationale_body),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.voice_permission_privacy_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onRequestPermission,
                        modifier = Modifier.testTag(VoicePermissionTags.REQUEST_BUTTON),
                    ) {
                        Text(stringResource(R.string.voice_permission_request_action))
                    }
                }

                MicrophonePermissionState.DENIED_CAN_RETRY -> {
                    Text(
                        text = stringResource(R.string.voice_permission_denied_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.voice_permission_denied_body),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.voice_permission_privacy_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onRequestPermission,
                        modifier = Modifier.testTag(VoicePermissionTags.REQUEST_BUTTON),
                    ) {
                        Text(stringResource(R.string.voice_permission_retry_action))
                    }
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag(VoicePermissionTags.OPEN_SETTINGS_BUTTON),
                    ) {
                        Text(stringResource(R.string.voice_permission_open_settings))
                    }
                }

                MicrophonePermissionState.DENIED_PERMANENTLY -> {
                    Text(
                        text = stringResource(R.string.voice_permission_blocked_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.voice_permission_blocked_body),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag(VoicePermissionTags.OPEN_SETTINGS_BUTTON),
                    ) {
                        Text(stringResource(R.string.voice_permission_open_settings))
                    }
                }

                MicrophonePermissionState.GRANTED -> {
                    Text(
                        text = stringResource(R.string.voice_permission_granted_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.voice_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.voice_permission_privacy_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun Context.hasRecordAudioPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.openApplicationDetailsSettings() {
    val detailsIntent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    try {
        startActivity(detailsIntent)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
