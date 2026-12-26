package pt.uptomar.dam2026.flowtask.ui.auth

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/**
 * Issue 2.9 (#23): testes de UI do botão "Entrar com Google" no ecrã de login — envio do ID token
 * para o gateway de autenticação e feedback quando não existem contas Google configuradas.
 */
@RunWith(AndroidJUnit4::class)
class GoogleLoginScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun clickingGoogleButtonRequestsIdTokenAndAuthenticatesUser() {
        var requestedClientId: String? = null
        var sentIdToken: String? = null
        var loggedInCount = 0

        val fakeClient = object : GoogleCredentialClient {
            override suspend fun requestIdToken(serverClientId: String): GoogleSignInResult {
                requestedClientId = serverClientId
                return GoogleSignInResult.Success("google-jwt-token")
            }
        }
        val fakeGateway = object : AuthGateway {
            override val isAuthenticated: Flow<Boolean> = flowOf(false)
            override suspend fun login(email: String, password: String) = AuthSubmitResult.Success
            override suspend fun register(email: String, password: String) = AuthSubmitResult.Success
            override suspend fun loginWithGoogle(idToken: String): AuthSubmitResult {
                sentIdToken = idToken
                return AuthSubmitResult.Success
            }
        }

        composeRule.setContent {
            FlowTaskTheme {
                LoginScreen(
                    onLogin = { loggedInCount++ },
                    onRegister = {},
                    onAbout = {},
                    gateway = fakeGateway,
                    googleCredentialClient = fakeClient,
                    googleWebClientId = "web-client-id.apps.googleusercontent.com",
                )
            }
        }

        composeRule.onNodeWithTag(AuthScreenTags.GOOGLE_BUTTON).assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("web-client-id.apps.googleusercontent.com", requestedClientId)
        assertEquals("google-jwt-token", sentIdToken)
        assertEquals(1, loggedInCount)
    }

    @Test
    fun missingGoogleAccountDisplaysPortugueseSnackbarMessage() {
        val fakeClient = object : GoogleCredentialClient {
            override suspend fun requestIdToken(serverClientId: String): GoogleSignInResult =
                GoogleSignInResult.NoAccountsAvailable
        }

        composeRule.setContent {
            FlowTaskTheme {
                LoginScreen(
                    onLogin = {},
                    onRegister = {},
                    onAbout = {},
                    googleCredentialClient = fakeClient,
                    googleWebClientId = "web-client-id.apps.googleusercontent.com",
                )
            }
        }

        composeRule.onNodeWithTag(AuthScreenTags.GOOGLE_BUTTON).performClick()
        composeRule.onNodeWithText(text(R.string.login_google_no_account)).assertIsDisplayed()
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)
}
