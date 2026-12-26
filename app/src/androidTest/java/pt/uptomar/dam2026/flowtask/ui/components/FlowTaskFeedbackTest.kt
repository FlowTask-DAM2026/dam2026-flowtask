package pt.uptomar.dam2026.flowtask.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Issue 6.1 (#45): estados comuns de carregamento (servidor a acordar), erro, vazio e cache offline. */
@RunWith(AndroidJUnit4::class)
class FlowTaskFeedbackTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun loadingStateExplainsWhenServerIsWakingUp() {
        composeRule.setContent {
            FlowTaskTheme {
                FlowTaskLoadingState(isServerWaking = true)
            }
        }

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.feedback_loading_server_waking))
            .assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.feedback_loading_server_waking_hint))
            .assertIsDisplayed()
    }

    @Test
    fun errorStateShowsPortugueseMessageAndInvokesRetry() {
        var retries = 0
        composeRule.setContent {
            FlowTaskTheme {
                FlowTaskErrorState(
                    message = "Sem ligação à Internet.",
                    onRetry = { retries++ },
                )
            }
        }

        composeRule.onNodeWithText("Sem ligação à Internet.").assertIsDisplayed()
        composeRule.onNodeWithTag(FlowTaskFeedbackTags.RETRY_BUTTON).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun offlineCacheBannerExplainsCachedModeAndAllowsRetry() {
        var retries = 0
        composeRule.setContent {
            FlowTaskTheme {
                OfflineCacheBanner(onRetry = { retries++ })
            }
        }

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.feedback_offline_banner_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.feedback_offline_banner_body))
            .assertIsDisplayed()
        composeRule.onNodeWithTag(FlowTaskFeedbackTags.RETRY_BUTTON).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun emptyStateDisplaysExplanationAndOptionalAction() {
        var actions = 0
        composeRule.setContent {
            FlowTaskTheme {
                FlowTaskEmptyState(
                    title = "Ainda não tens tarefas",
                    description = "Cria a tua primeira tarefa manualmente ou por voz.",
                    actionLabel = "Criar tarefa",
                    onAction = { actions++ },
                )
            }
        }

        composeRule.onNodeWithText("Ainda não tens tarefas").assertIsDisplayed()
        composeRule.onNodeWithText("Criar tarefa").performClick()
        assertEquals(1, actions)
    }
}
