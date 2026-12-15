package pt.uptomar.dam2026.flowtask.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado do ecrã de login (ADR-0013, issue #22). */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailTouched: Boolean = false,
    val passwordTouched: Boolean = false,
    val emailLocalError: AuthFieldError? = null,
    val emailServerError: String? = null,
    val passwordLocalError: AuthFieldError? = null,
    val passwordServerError: String? = null,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = false,
    val isFirstRequest: Boolean = true,
    val isAuthenticated: Boolean = false,
) {
    val canSubmit: Boolean
        get() = !isLoading &&
            AuthValidation.validateEmail(email) == null &&
            AuthValidation.validatePassword(password) == null
}

/** Estado do ecrã de registo (ADR-0013, issue #22). */
data class RegisterUiState(
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val emailTouched: Boolean = false,
    val passwordTouched: Boolean = false,
    val confirmPasswordTouched: Boolean = false,
    val emailLocalError: AuthFieldError? = null,
    val emailServerError: String? = null,
    val passwordLocalError: AuthFieldError? = null,
    val passwordServerError: String? = null,
    val confirmPasswordLocalError: AuthFieldError? = null,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = false,
    val isFirstRequest: Boolean = true,
    val isRegistered: Boolean = false,
) {
    val canSubmit: Boolean
        get() = !isLoading &&
            AuthValidation.validateEmail(email) == null &&
            AuthValidation.validatePassword(password) == null &&
            AuthValidation.validateConfirmPassword(password, confirmPassword) == null
}

/**
 * ViewModel do ecrã de login: valida email e palavra-passe, mostra erros do backend junto dos
 * campos ou numa snackbar, apresenta "A ligar ao servidor…" no primeiro pedido e redireciona
 * automaticamente quando já existe sessão guardada (issue #22).
 */
class LoginViewModel(
    private val gateway: AuthGateway,
    private val externalScope: CoroutineScope? = null,
) : ViewModel() {

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            gateway.isAuthenticated.collect { authenticated ->
                if (authenticated) {
                    _uiState.update { it.copy(isAuthenticated = true) }
                }
            }
        }
    }

    fun onEmailChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                email = value,
                emailTouched = true,
                emailLocalError = AuthValidation.validateEmail(value),
                emailServerError = null,
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                password = value,
                passwordTouched = true,
                passwordLocalError = AuthValidation.validatePassword(value),
                passwordServerError = null,
            )
        }
    }

    fun onSnackbarDismissed() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    /**
     * Inicia o estado de carregamento do login com Google (issue #23).
     *
     * Devolve `false` se já existir outro pedido em curso, impedindo toques repetidos.
     */
    fun onGoogleSignInStarted(): Boolean {
        if (_uiState.value.isLoading) return false
        _uiState.update {
            it.copy(
                isLoading = true,
                emailServerError = null,
                passwordServerError = null,
                snackbarMessage = null,
            )
        }
        return true
    }

    /**
     * Processa o resultado do Credential Manager: cancelamento silencioso, erro amigável quando não
     * há contas Google no dispositivo, ou envio do ID token para `POST /api/auth/google` (issue #23).
     */
    fun onGoogleSignInResult(
        result: GoogleSignInResult,
        noAccountMessage: String,
        notConfiguredMessage: String,
        failedMessage: String,
    ) {
        when (result) {
            GoogleSignInResult.Cancelled -> _uiState.update {
                it.copy(isLoading = false)
            }

            GoogleSignInResult.NoAccountsAvailable -> _uiState.update {
                it.copy(isLoading = false, snackbarMessage = noAccountMessage)
            }

            GoogleSignInResult.NotConfigured -> _uiState.update {
                it.copy(isLoading = false, snackbarMessage = notConfiguredMessage)
            }

            is GoogleSignInResult.Failed -> _uiState.update {
                it.copy(isLoading = false, snackbarMessage = failedMessage)
            }

            is GoogleSignInResult.Success -> {
                _uiState.update { it.copy(isLoading = true, snackbarMessage = null) }
                scope.launch {
                    when (val authResult = gateway.loginWithGoogle(result.idToken)) {
                        AuthSubmitResult.Success -> _uiState.update {
                            it.copy(
                                isLoading = false,
                                isFirstRequest = false,
                                isAuthenticated = true,
                            )
                        }

                        is AuthSubmitResult.Error -> _uiState.update {
                            it.copy(
                                isLoading = false,
                                isFirstRequest = false,
                                snackbarMessage = authResult.message,
                            )
                        }
                    }
                }
            }
        }
    }

    fun submit() {
        val current = _uiState.value
        if (current.isLoading) return

        val emailError = AuthValidation.validateEmail(current.email)
        val passwordError = AuthValidation.validatePassword(current.password)
        if (emailError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    emailTouched = true,
                    passwordTouched = true,
                    emailLocalError = emailError,
                    passwordLocalError = passwordError,
                )
            }
            return
        }

        val trimmedEmail = current.email.trim()
        _uiState.update {
            it.copy(
                isLoading = true,
                emailServerError = null,
                passwordServerError = null,
                snackbarMessage = null,
            )
        }

        scope.launch {
            when (val result = gateway.login(trimmedEmail, current.password)) {
                AuthSubmitResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isFirstRequest = false,
                        isAuthenticated = true,
                    )
                }

                is AuthSubmitResult.Error -> _uiState.update {
                    val fieldEmail = result.fieldErrors["email"]
                    val fieldPassword = result.fieldErrors["password"]
                    val hasFieldErrors = fieldEmail != null || fieldPassword != null
                    it.copy(
                        isLoading = false,
                        isFirstRequest = false,
                        emailServerError = fieldEmail,
                        passwordServerError = fieldPassword,
                        snackbarMessage = if (hasFieldErrors) null else result.message,
                    )
                }
            }
        }
    }
}

/**
 * ViewModel do ecrã de registo: valida email, palavra-passe (mínimo 8 caracteres) e confirmação da
 * palavra-passe antes de contactar o backend (issue #22).
 */
class RegisterViewModel(
    private val gateway: AuthGateway,
    private val externalScope: CoroutineScope? = null,
) : ViewModel() {

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onEmailChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                email = value,
                emailTouched = true,
                emailLocalError = AuthValidation.validateEmail(value),
                emailServerError = null,
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                password = value,
                passwordTouched = true,
                passwordLocalError = AuthValidation.validatePassword(value),
                passwordServerError = null,
                confirmPasswordLocalError = if (state.confirmPasswordTouched) {
                    AuthValidation.validateConfirmPassword(value, state.confirmPassword)
                } else {
                    state.confirmPasswordLocalError
                },
            )
        }
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                confirmPassword = value,
                confirmPasswordTouched = true,
                confirmPasswordLocalError = AuthValidation.validateConfirmPassword(state.password, value),
            )
        }
    }

    fun onSnackbarDismissed() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun submit() {
        val current = _uiState.value
        if (current.isLoading) return

        val emailError = AuthValidation.validateEmail(current.email)
        val passwordError = AuthValidation.validatePassword(current.password)
        val confirmError = AuthValidation.validateConfirmPassword(current.password, current.confirmPassword)
        if (emailError != null || passwordError != null || confirmError != null) {
            _uiState.update {
                it.copy(
                    emailTouched = true,
                    passwordTouched = true,
                    confirmPasswordTouched = true,
                    emailLocalError = emailError,
                    passwordLocalError = passwordError,
                    confirmPasswordLocalError = confirmError,
                )
            }
            return
        }

        val trimmedEmail = current.email.trim()
        _uiState.update {
            it.copy(
                isLoading = true,
                emailServerError = null,
                passwordServerError = null,
                snackbarMessage = null,
            )
        }

        scope.launch {
            when (val result = gateway.register(trimmedEmail, current.password)) {
                AuthSubmitResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isFirstRequest = false,
                        isRegistered = true,
                    )
                }

                is AuthSubmitResult.Error -> _uiState.update {
                    val fieldEmail = result.fieldErrors["email"]
                    val fieldPassword = result.fieldErrors["password"]
                    val hasFieldErrors = fieldEmail != null || fieldPassword != null
                    it.copy(
                        isLoading = false,
                        isFirstRequest = false,
                        emailServerError = fieldEmail,
                        passwordServerError = fieldPassword,
                        snackbarMessage = if (hasFieldErrors) null else result.message,
                    )
                }
            }
        }
    }
}
