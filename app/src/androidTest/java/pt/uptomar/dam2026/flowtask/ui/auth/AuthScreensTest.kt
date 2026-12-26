package pt.uptomar.dam2026.flowtask.ui.auth

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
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
 * Issue 2.8 (#22): testes de UI dos ecrãs de login e registo — validação de campos, erros em
 * português, indicador "A ligar ao servidor…" e redirecionamento quando já existe sessão.
 */
@RunWith(AndroidJUnit4::class)
class AuthScreensTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun loginDisablesSubmitForInvalidDataAndShowsPortugueseErrors() {
        composeRule.setContent {
            FlowTaskTheme {
                LoginScreen(onLogin = {}, onRegister = {}, onAbout = {})
            }
        }

        composeRule.onNodeWithTag(AuthScreenTags.SUBMIT_BUTTON).assertIsNotEnabled()
        composeRule.onNodeWithTag(AuthScreenTags.EMAIL_FIELD).performTextInput("invalido")
        composeRule.onNodeWithTag(AuthScreenTags.PASSWORD_FIELD).performTextInput("curta")

        composeRule.onNodeWithText(text(R.string.auth_error_email_invalid)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.auth_error_password_too_short)).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthScreenTags.SUBMIT_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun loginShowsConnectingIndicatorOnFirstRequestAndBackendSnackbarError() {
        composeRule.setContent {
            FlowTaskTheme {
                LoginScreenContent(
                    uiState = LoginUiState(
                        email = "ana@example.pt",
                        password = "password123",
                        isLoading = true,
                        isFirstRequest = true,
                        snackbarMessage = "Email ou password incorretos.",
                    ),
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onSubmit = {},
                    onSnackbarDismissed = {},
                    onRegister = {},
                    onAbout = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.auth_connecting_server)).assertIsDisplayed()
        composeRule.onNodeWithText("Email ou password incorretos.").assertIsDisplayed()
    }

    @Test
    fun loginRedirectsAutomaticallyWhenSessionAlreadyExists() {
        var redirected = 0
        val alreadyAuthenticatedGateway = object : AuthGateway {
            override val isAuthenticated: Flow<Boolean> = flowOf(true)
            override suspend fun login(email: String, password: String) = AuthSubmitResult.Success
            override suspend fun loginWithGoogle(idToken: String) = AuthSubmitResult.Success
            override suspend fun register(email: String, password: String) = AuthSubmitResult.Success
        }

        composeRule.setContent {
            FlowTaskTheme {
                LoginScreen(
                    onLogin = { redirected++ },
                    onRegister = {},
                    onAbout = {},
                    gateway = alreadyAuthenticatedGateway,
                )
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, redirected)
    }

    @Test
    fun registerRequiresMatchingPasswordsBeforeEnablingSubmit() {
        composeRule.setContent {
            FlowTaskTheme {
                RegisterScreen(onRegistered = {}, onBack = {})
            }
        }

        composeRule.onNodeWithTag(AuthScreenTags.EMAIL_FIELD).performTextInput("ana@example.pt")
        composeRule.onNodeWithTag(AuthScreenTags.PASSWORD_FIELD).performTextInput("password123")
        composeRule.onNodeWithTag(AuthScreenTags.CONFIRM_PASSWORD_FIELD).performTextInput("diferente123")

        composeRule.onNodeWithText(text(R.string.auth_error_confirm_password_mismatch)).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthScreenTags.SUBMIT_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun registerEnablesSubmitWhenAllFieldsAreValid() {
        composeRule.setContent {
            FlowTaskTheme {
                RegisterScreen(onRegistered = {}, onBack = {})
            }
        }

        composeRule.onNodeWithTag(AuthScreenTags.EMAIL_FIELD).performTextInput("ana@example.pt")
        composeRule.onNodeWithTag(AuthScreenTags.PASSWORD_FIELD).performTextInput("password123")
        composeRule.onNodeWithTag(AuthScreenTags.CONFIRM_PASSWORD_FIELD).performTextInput("password123")

        composeRule.onNodeWithTag(AuthScreenTags.SUBMIT_BUTTON).assertIsEnabled()
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)
}
