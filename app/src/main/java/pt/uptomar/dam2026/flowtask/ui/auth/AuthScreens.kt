package pt.uptomar.dam2026.flowtask.ui.auth

import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskScaffold
import pt.uptomar.dam2026.flowtask.ui.components.PlaceholderContent
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

// Esqueletos dos ecrãs de autenticação. Os formulários e a ligação ao backend chegam na
// fase 2 (ADR-0007); por agora os botões só navegam.

/** Primeiro ecrã da app. Dá acesso ao registo e ao ecrã Sobre. */
@Composable
fun LoginScreen(
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    onAbout: () -> Unit,
) {
    FlowTaskScaffold(title = stringResource(R.string.login_title)) { padding ->
        PlaceholderContent(stringResource(R.string.login_placeholder), padding) {
            Button(onClick = onLogin) { Text(stringResource(R.string.login_submit)) }
            OutlinedButton(onClick = onRegister) { Text(stringResource(R.string.login_go_to_register)) }
            TextButton(onClick = onAbout) { Text(stringResource(R.string.action_about)) }
        }
    }
}

@Composable
fun RegisterScreen(
    onRegistered: () -> Unit,
    onBack: () -> Unit,
) {
    FlowTaskScaffold(title = stringResource(R.string.register_title), onBack = onBack) { padding ->
        PlaceholderContent(stringResource(R.string.register_placeholder), padding) {
            Button(onClick = onRegistered) { Text(stringResource(R.string.register_submit)) }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginScreenPreview() {
    FlowTaskTheme { LoginScreen(onLogin = {}, onRegister = {}, onAbout = {}) }
}
