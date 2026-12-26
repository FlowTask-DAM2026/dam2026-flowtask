package pt.uptomar.dam2026.flowtask.ui.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue 2.8 (#22): testes unitários da validação e dos ViewModels de login e registo — impede a
 * submissão de dados inválidos, apresenta erros em português e redireciona quando já há sessão.
 */
class AuthValidationAndViewModelTest {

    @Test
    fun `validates email, minimum 8-character password and password confirmation`() {
        assertEquals(AuthFieldError.EMAIL_REQUIRED, AuthValidation.validateEmail("   "))
        assertEquals(AuthFieldError.EMAIL_INVALID, AuthValidation.validateEmail("sem-arroba"))
        assertEquals(AuthFieldError.EMAIL_INVALID, AuthValidation.validateEmail("ana@dominio"))
        assertNull(AuthValidation.validateEmail("  ana.martins@example.pt "))

        assertEquals(AuthFieldError.PASSWORD_REQUIRED, AuthValidation.validatePassword(""))
        assertEquals(AuthFieldError.PASSWORD_TOO_SHORT, AuthValidation.validatePassword("1234567"))
        assertNull(AuthValidation.validatePassword("12345678"))

        assertEquals(AuthFieldError.CONFIRM_PASSWORD_REQUIRED, AuthValidation.validateConfirmPassword("12345678", ""))
        assertEquals(
            AuthFieldError.CONFIRM_PASSWORD_MISMATCH,
            AuthValidation.validateConfirmPassword("12345678", "87654321"),
        )
        assertNull(AuthValidation.validateConfirmPassword("12345678", "12345678"))
    }

    @Test
    fun `limits the password to 72 UTF-8 bytes like the backend`() {
        // "ã" ocupa 2 bytes em UTF-8.
        assertNull(AuthValidation.validatePassword("a".repeat(72)))
        assertNull(AuthValidation.validatePassword("ã".repeat(36)))
        assertEquals(AuthFieldError.PASSWORD_TOO_LONG, AuthValidation.validatePassword("a".repeat(73)))
        assertEquals(AuthFieldError.PASSWORD_TOO_LONG, AuthValidation.validatePassword("ã".repeat(37)))
    }

    @Test
    fun `login blocks invalid submission without calling gateway`() {
        val gateway = FakeAuthGateway()
        val viewModel = LoginViewModel(gateway, testScope())

        viewModel.onEmailChanged("invalido")
        viewModel.onPasswordChanged("curta")
        assertFalse(viewModel.uiState.value.canSubmit)

        viewModel.submit()

        assertEquals(0, gateway.loginCalls)
        assertEquals(AuthFieldError.EMAIL_INVALID, viewModel.uiState.value.emailLocalError)
        assertEquals(AuthFieldError.PASSWORD_TOO_SHORT, viewModel.uiState.value.passwordLocalError)
    }

    @Test
    fun `login shows first-request loading state, maps backend errors and trims email`() {
        val deferred = CompletableDeferred<AuthSubmitResult>()
        val gateway = FakeAuthGateway(loginHandler = { _, _ -> deferred.await() })
        val viewModel = LoginViewModel(gateway, testScope())

        viewModel.onEmailChanged("  ana@example.pt ")
        viewModel.onPasswordChanged("password123")
        assertTrue(viewModel.uiState.value.canSubmit)

        viewModel.submit()
        assertTrue(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isFirstRequest)
        assertEquals("ana@example.pt", gateway.lastEmail)

        deferred.complete(AuthSubmitResult.Error(message = "Email ou password incorretos."))
        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.isFirstRequest)
        assertEquals("Email ou password incorretos.", viewModel.uiState.value.snackbarMessage)
    }

    @Test
    fun `login automatically marks authenticated when an existing session is present`() {
        val gateway = FakeAuthGateway(initiallyAuthenticated = true)
        val viewModel = LoginViewModel(gateway, testScope())

        assertTrue(viewModel.uiState.value.isAuthenticated)
    }

    @Test
    fun `register rejects mismatched confirmation and displays backend field errors next to inputs`() {
        val gateway = FakeAuthGateway(
            registerHandler = { _, _ ->
                AuthSubmitResult.Error(
                    message = "Alguns campos não são válidos.",
                    fieldErrors = mapOf("email" to "Já existe uma conta com este email."),
                )
            },
        )
        val viewModel = RegisterViewModel(gateway, testScope())

        viewModel.onEmailChanged("ana@example.pt")
        viewModel.onPasswordChanged("password123")
        viewModel.onConfirmPasswordChanged("outra123456")
        assertFalse(viewModel.uiState.value.canSubmit)
        viewModel.submit()
        assertEquals(0, gateway.registerCalls)

        viewModel.onConfirmPasswordChanged("password123")
        assertTrue(viewModel.uiState.value.canSubmit)
        viewModel.submit()

        assertEquals(1, gateway.registerCalls)
        assertEquals("Já existe uma conta com este email.", viewModel.uiState.value.emailServerError)
        assertNull(viewModel.uiState.value.snackbarMessage)
    }

    private fun testScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private class FakeAuthGateway(
        initiallyAuthenticated: Boolean = false,
        private val loginHandler: suspend (String, String) -> AuthSubmitResult = { _, _ -> AuthSubmitResult.Success },
        private val registerHandler: suspend (String, String) -> AuthSubmitResult = { _, _ -> AuthSubmitResult.Success },
    ) : AuthGateway {
        private val authenticated = MutableStateFlow(initiallyAuthenticated)
        override val isAuthenticated: Flow<Boolean> = authenticated

        var loginCalls = 0
        var registerCalls = 0
        var lastEmail: String? = null

        override suspend fun login(email: String, password: String): AuthSubmitResult {
            loginCalls++
            lastEmail = email
            return loginHandler(email, password)
        }

        override suspend fun loginWithGoogle(idToken: String): AuthSubmitResult = AuthSubmitResult.Success

        override suspend fun register(email: String, password: String): AuthSubmitResult {
            registerCalls++
            lastEmail = email
            return registerHandler(email, password)
        }
    }
}
