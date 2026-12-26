package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskScaffold
import pt.uptomar.dam2026.flowtask.ui.components.PlaceholderContent
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

// Esqueletos do fluxo de voz: gravar → confirmar → criar (ADR-0005, ADR-0011, ADR-0012).
// A permissão do microfone é gerida em [VoicePermissionRoute]; a gravação, a transcrição e o parser chegam nas tarefas seguintes.

@Composable
fun VoiceScreen(
    onConfirm: () -> Unit,
    onHelp: () -> Unit,
    onBack: () -> Unit,
) {
    VoicePermissionRoute(
        onConfirm = onConfirm,
        onHelp = onHelp,
        onBack = onBack,
    )
}

/** Mostra o que foi entendido do comando, editável, antes de executar (ADR-0012). */
@Composable
fun ConfirmationScreen(onBack: () -> Unit) {
    FlowTaskScaffold(title = stringResource(R.string.confirmation_title), onBack = onBack) { padding ->
        PlaceholderContent(stringResource(R.string.confirmation_placeholder), padding)
    }
}

/** Exemplos de comandos e palavras-chave aceites (ADR-0011). */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    FlowTaskScaffold(title = stringResource(R.string.help_title), onBack = onBack) { padding ->
        PlaceholderContent(stringResource(R.string.help_placeholder), padding)
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceScreenPreview() {
    FlowTaskTheme { VoiceScreen(onConfirm = {}, onHelp = {}, onBack = {}) }
}
