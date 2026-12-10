package pt.uptomar.dam2026.flowtask.ui.about

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskScaffold
import pt.uptomar.dam2026.flowtask.ui.components.PlaceholderContent

/** Ecrã Sobre, obrigatório pelas regras de DAM (ADR-0014). O conteúdo chega na issue 0.4. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    FlowTaskScaffold(title = stringResource(R.string.about_title), onBack = onBack) { padding ->
        PlaceholderContent(stringResource(R.string.about_placeholder), padding)
    }
}
