package pt.uptomar.dam2026.flowtask.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.di.appViewModelFactory
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Tags usadas pelos testes de UI dos ecrãs de login e registo (issues #22 e #23). */
object AuthScreenTags {
    const val EMAIL_FIELD = "auth_email_field"
    const val PASSWORD_FIELD = "auth_password_field"
    const val CONFIRM_PASSWORD_FIELD = "auth_confirm_password_field"
    const val SUBMIT_BUTTON = "auth_submit_button"
    const val GOOGLE_BUTTON = "auth_google_button"
    const val LOADING_ROW = "auth_loading_row"
}

/**
 * Ecrã de login com email/palavra-passe e "Entrar com Google" via Credential Manager
 * (ADR-0007, issues #22 e #23).
 *
 * Redireciona automaticamente para os boards se já existir uma sessão válida e dá acesso ao registo
 * e ao ecrã Sobre.
 */
@Composable
fun LoginScreen(
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    onAbout: () -> Unit,
    gateway: AuthGateway = LocalAuthGateway,
    googleCredentialClient: GoogleCredentialClient? = null,
    googleWebClientId: String = stringResource(R.string.google_web_client_id),
    viewModel: LoginViewModel = viewModel(
        factory = appViewModelFactory { LoginViewModel(gateway = gateway) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val resolvedGoogleClient = googleCredentialClient ?: remember(context) { AndroidGoogleCredentialClient(context) }
    val noAccountMessage = stringResource(R.string.login_google_no_account)
    val notConfiguredMessage = stringResource(R.string.login_google_not_configured)
    val failedMessage = stringResource(R.string.login_google_failed)

    LaunchedEffect(uiState.isAuthenticated) {
        if (uiState.isAuthenticated) {
            onLogin()
        }
    }

    LoginScreenContent(
        uiState = uiState,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onSubmit = viewModel::submit,
        onGoogleSignIn = {
            if (viewModel.onGoogleSignInStarted()) {
                coroutineScope.launch {
                    val result = resolvedGoogleClient.requestIdToken(googleWebClientId)
                    viewModel.onGoogleSignInResult(
                        result = result,
                        noAccountMessage = noAccountMessage,
                        notConfiguredMessage = notConfiguredMessage,
                        failedMessage = failedMessage,
                    )
                }
            }
        },
        onSnackbarDismissed = viewModel::onSnackbarDismissed,
        onRegister = onRegister,
        onAbout = onAbout,
    )
}

/** Ecrã de criação de conta com email, palavra-passe e confirmação (ADR-0007, issue #22). */
@Composable
fun RegisterScreen(
    onRegistered: () -> Unit,
    onBack: () -> Unit,
    gateway: AuthGateway = LocalAuthGateway,
    viewModel: RegisterViewModel = viewModel(
        factory = appViewModelFactory { RegisterViewModel(gateway = gateway) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isRegistered) {
        if (uiState.isRegistered) {
            onRegistered()
        }
    }

    RegisterScreenContent(
        uiState = uiState,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onConfirmPasswordChanged = viewModel::onConfirmPasswordChanged,
        onSubmit = viewModel::submit,
        onSnackbarDismissed = viewModel::onSnackbarDismissed,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreenContent(
    uiState: LoginUiState,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onSnackbarDismissed: () -> Unit,
    onRegister: () -> Unit,
    onAbout: () -> Unit,
    onGoogleSignIn: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onSnackbarDismissed()
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.login_title)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.login_subtitle),
                style = MaterialTheme.typography.bodyLarge,
            )

            val emailErrorText = uiState.emailServerError
                ?: uiState.emailLocalError?.takeIf { uiState.emailTouched }?.let { stringResource(it.messageRes) }
            OutlinedTextField(
                value = uiState.email,
                onValueChange = onEmailChanged,
                label = { Text(stringResource(R.string.auth_email_label)) },
                singleLine = true,
                enabled = !uiState.isLoading,
                isError = emailErrorText != null,
                supportingText = emailErrorText?.let { error -> { Text(error) } },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthScreenTags.EMAIL_FIELD),
            )

            val passwordErrorText = uiState.passwordServerError
                ?: uiState.passwordLocalError?.takeIf { uiState.passwordTouched }?.let { stringResource(it.messageRes) }
            OutlinedTextField(
                value = uiState.password,
                onValueChange = onPasswordChanged,
                label = { Text(stringResource(R.string.auth_password_label)) },
                singleLine = true,
                enabled = !uiState.isLoading,
                isError = passwordErrorText != null,
                supportingText = {
                    Text(passwordErrorText ?: stringResource(R.string.auth_password_hint))
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showPassword = !showPassword }) {
                        Text(
                            stringResource(
                                if (showPassword) R.string.auth_hide_password else R.string.auth_show_password,
                            ),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (uiState.canSubmit) onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthScreenTags.PASSWORD_FIELD),
            )

            if (uiState.isLoading) {
                AuthLoadingIndicator(
                    message = stringResource(
                        if (uiState.isFirstRequest) R.string.auth_connecting_server else R.string.auth_logging_in,
                    ),
                )
            }

            Button(
                onClick = onSubmit,
                enabled = uiState.canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthScreenTags.SUBMIT_BUTTON),
            ) {
                Text(stringResource(R.string.login_submit))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.login_google_divider),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(modifier = Modifier.weight(1f))
            }

            OutlinedButton(
                onClick = onGoogleSignIn,
                enabled = !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthScreenTags.GOOGLE_BUTTON),
            ) {
                Text(stringResource(R.string.login_google_button))
            }

            OutlinedButton(
                onClick = onRegister,
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.login_go_to_register))
            }

            TextButton(
                onClick = onAbout,
                enabled = !uiState.isLoading,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(stringResource(R.string.action_about))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreenContent(
    uiState: RegisterUiState,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onSnackbarDismissed: () -> Unit,
    onBack: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onSnackbarDismissed()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.register_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !uiState.isLoading) {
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.register_subtitle),
                style = MaterialTheme.typography.bodyLarge,
            )

            val emailErrorText = uiState.emailServerError
                ?: uiState.emailLocalError?.takeIf { uiState.emailTouched }?.let { stringResource(it.messageRes) }
            OutlinedTextField(
                value = uiState.email,
                onValueChange = onEmailChanged,
                label = { Text(stringResource(R.string.auth_email_label)) },
                singleLine = true,
                enabled = !uiState.isLoading,
                isError = emailErrorText != null,
                supportingText = emailErrorText?.let { error -> { Text(error) } },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthScreenTags.EMAIL_FIELD),
            )

            val passwordErrorText = uiState.passwordServerError
                ?: uiState.passwordLocalError?.takeIf { uiState.passwordTouched }?.let { stringResource(it.messageRes) }
            OutlinedTextField(
                value = uiState.password,
                onValueChange = onPasswordChanged,
                label = { Text(stringResource(R.string.auth_password_label)) },
                singleLine = true,
                enabled = !uiState.isLoading,
                isError = passwordErrorText != null,
                supportingText = {
                    Text(passwordErrorText ?: stringResource(R.string.auth_password_hint))
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showPassword = !showPassword }) {
                        Text(
                            stringResource(
                                if (showPassword) R.string.auth_hide_password else R.string.auth_show_password,
                            ),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthScreenTags.PASSWORD_FIELD),
            )

            val confirmErrorText = uiState.confirmPasswordLocalError
                ?.takeIf { uiState.confirmPasswordTouched }
                ?.let { stringResource(it.messageRes) }
            OutlinedTextField(
                value = uiState.confirmPassword,
                onValueChange = onConfirmPasswordChanged,
                label = { Text(stringResource(R.string.auth_confirm_password_label)) },
                singleLine = true,
                enabled = !uiState.isLoading,
                isError = confirmErrorText != null,
                supportingText = confirmErrorText?.let { error -> { Text(error) } },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (uiState.canSubmit) onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthScreenTags.CONFIRM_PASSWORD_FIELD),
            )

            if (uiState.isLoading) {
                AuthLoadingIndicator(
                    message = stringResource(
                        if (uiState.isFirstRequest) R.string.auth_connecting_server else R.string.auth_registering,
                    ),
                )
            }

            Button(
                onClick = onSubmit,
                enabled = uiState.canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthScreenTags.SUBMIT_BUTTON),
            ) {
                Text(stringResource(R.string.register_submit))
            }
        }
    }
}

@Composable
private fun AuthLoadingIndicator(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(AuthScreenTags.LOADING_ROW),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text = message, style = MaterialTheme.typography.bodyMedium)
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginScreenPreview() {
    FlowTaskTheme {
        LoginScreenContent(
            uiState = LoginUiState(email = "ana@example.pt"),
            onEmailChanged = {},
            onPasswordChanged = {},
            onSubmit = {},
            onSnackbarDismissed = {},
            onRegister = {},
            onAbout = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RegisterScreenPreview() {
    FlowTaskTheme {
        RegisterScreenContent(
            uiState = RegisterUiState(email = "ana@example.pt"),
            onEmailChanged = {},
            onPasswordChanged = {},
            onConfirmPasswordChanged = {},
            onSubmit = {},
            onSnackbarDismissed = {},
            onBack = {},
        )
    }
}
