package pt.uptomar.dam2026.flowtask.ui.auth

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue 2.9 (#23): testes unitários do fluxo "Entrar com Google" com Credential Manager —
 * envio do ID token para o backend, cancelamento silencioso e tratamento de falta de contas Google.
 */
class GoogleLoginViewModelTest {

    @Test
    fun `maps Credential Manager cancellation, missing account and generic errors accurately`() {
        assertEquals(
            GoogleSignInResult.Cancelled,
            mapGoogleCredentialError(GetCredentialCancellationException("cancelado")),
        )
        assertEquals(
            GoogleSignInResult.NoAccountsAvailable,
            mapGoogleCredentialError(NoCredentialException("sem contas")),
        )
        val failed = mapGoogleCredentialError(GetCredentialUnknownException("falha"))
        assertTrue(failed is GoogleSignInResult.Failed)
    }

    @Test
    fun `sends Google ID token to gateway and marks user authenticated on success`() {
        var receivedToken: String? = null
        val gateway = object : AuthGateway {
            override val isAuthenticated: Flow<Boolean> = flowOf(false)
            override suspend fun login(email: String, password: String) = AuthSubmitResult.Success
            override suspend fun register(email: String, password: String) = AuthSubmitResult.Success
            override suspend fun loginWithGoogle(idToken: String): AuthSubmitResult {
                receivedToken = idToken
                return AuthSubmitResult.Success
            }
        }
        val viewModel = LoginViewModel(gateway, testScope())

        assertTrue(viewModel.onGoogleSignInStarted())
        assertTrue(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.onGoogleSignInStarted())

        viewModel.onGoogleSignInResult(
            result = GoogleSignInResult.Success("google-id-token-123"),
            noAccountMessage = "Sem conta",
            notConfiguredMessage = "Não configurado",
            failedMessage = "Erro Google",
        )

        assertEquals("google-id-token-123", receivedToken)
        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.isFirstRequest)
        assertTrue(viewModel.uiState.value.isAuthenticated)
        assertNull(viewModel.uiState.value.snackbarMessage)
    }

    @Test
    fun `handles cancellation silently and displays friendly Portuguese messages for errors`() {
        val gateway = object : AuthGateway {
            override val isAuthenticated: Flow<Boolean> = flowOf(false)
            override suspend fun login(email: String, password: String) = AuthSubmitResult.Success
            override suspend fun register(email: String, password: String) = AuthSubmitResult.Success
            override suspend fun loginWithGoogle(idToken: String) =
                AuthSubmitResult.Error("Token Google inválido.")
        }
        val viewModel = LoginViewModel(gateway, testScope())

        // Cancelamento não apresenta erro nem deixa loading preso.
        viewModel.onGoogleSignInStarted()
        viewModel.onGoogleSignInResult(
            result = GoogleSignInResult.Cancelled,
            noAccountMessage = "Sem conta Google.",
            notConfiguredMessage = "Não configurado.",
            failedMessage = "Falhou.",
        )
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.snackbarMessage)

        // Falta de contas Google no dispositivo apresenta mensagem amigável.
        viewModel.onGoogleSignInStarted()
        viewModel.onGoogleSignInResult(
            result = GoogleSignInResult.NoAccountsAvailable,
            noAccountMessage = "Sem conta Google.",
            notConfiguredMessage = "Não configurado.",
            failedMessage = "Falhou.",
        )
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Sem conta Google.", viewModel.uiState.value.snackbarMessage)

        // Erro devolvido pelo backend é mostrado numa snackbar.
        viewModel.onGoogleSignInStarted()
        viewModel.onGoogleSignInResult(
            result = GoogleSignInResult.Success("token-rejeitado"),
            noAccountMessage = "Sem conta Google.",
            notConfiguredMessage = "Não configurado.",
            failedMessage = "Falhou.",
        )
        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.isAuthenticated)
        assertEquals("Token Google inválido.", viewModel.uiState.value.snackbarMessage)
    }

    private fun testScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
}
