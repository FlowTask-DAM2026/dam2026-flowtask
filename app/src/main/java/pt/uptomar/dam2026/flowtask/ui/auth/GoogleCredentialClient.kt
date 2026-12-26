package pt.uptomar.dam2026.flowtask.ui.auth

import android.content.Context
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** Resultado de um pedido de ID token Google através do Credential Manager (ADR-0007, issue #23). */
sealed interface GoogleSignInResult {
    /** ID token JWT emitido pela Google pronto a enviar para `POST /api/auth/google`. */
    data class Success(val idToken: String) : GoogleSignInResult

    /** O utilizador fechou ou cancelou o seletor de contas Google. */
    data object Cancelled : GoogleSignInResult

    /** Não existem contas Google utilizáveis configuradas no dispositivo. */
    data object NoAccountsAvailable : GoogleSignInResult

    /** O Web Client ID (`serverClientId`) ainda não foi configurado nesta compilação. */
    data object NotConfigured : GoogleSignInResult

    /** Outro erro devolvido pelo Credential Manager ou na leitura do token. */
    data class Failed(val detail: String? = null) : GoogleSignInResult
}

/**
 * Contrato de obtenção de um ID token Google no dispositivo (ADR-0007, issue #23).
 *
 * Isola o Android Credential Manager para permitir testes unitários e de UI determinísticos sem
 * depender do Google Play Services.
 */
interface GoogleCredentialClient {
    suspend fun requestIdToken(serverClientId: String): GoogleSignInResult
}

/**
 * Implementação Android do login com Google usando as bibliotecas oficiais **Credential Manager**
 * (`androidx.credentials`) e **Google Identity** (`com.google.android.libraries.identity.googleid`),
 * ambas documentadas no ecrã Sobre.
 */
class AndroidGoogleCredentialClient(
    private val context: Context,
) : GoogleCredentialClient {

    override suspend fun requestIdToken(serverClientId: String): GoogleSignInResult {
        val trimmedClientId = serverClientId.trim()
        if (trimmedClientId.isEmpty()) {
            return GoogleSignInResult.NotConfigured
        }

        val googleOption = GetSignInWithGoogleOption.Builder(trimmedClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        return try {
            val response = CredentialManager.create(context).getCredential(
                context = context,
                request = request,
            )
            val idToken = extractGoogleIdToken(response.credential)
            if (idToken.isNullOrBlank()) {
                GoogleSignInResult.Failed("Credencial Google sem ID token válido.")
            } else {
                GoogleSignInResult.Success(idToken)
            }
        } catch (error: GetCredentialException) {
            mapGoogleCredentialError(error)
        }
    }
}

/** Extrai o ID token de uma credencial devolvida pelo Credential Manager, devolvendo `null` se inválida. */
internal fun extractGoogleIdToken(credential: Credential): String? {
    if (credential !is CustomCredential) return null
    if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) return null
    return try {
        GoogleIdTokenCredential.createFrom(credential.data).idToken.takeIf { it.isNotBlank() }
    } catch (_: GoogleIdTokenParsingException) {
        null
    }
}

/** Converte exceções do Credential Manager no resultado de domínio tratado pelo [LoginViewModel]. */
internal fun mapGoogleCredentialError(error: Throwable): GoogleSignInResult = when (error) {
    is GetCredentialCancellationException -> GoogleSignInResult.Cancelled
    is NoCredentialException -> GoogleSignInResult.NoAccountsAvailable
    else -> GoogleSignInResult.Failed(error.message)
}
