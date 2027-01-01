package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/**
 * Issue 5.5 (#38): testes de UI da apresentação do texto transcrito e dos estados de erro do envio
 * de áudio.
 */
@RunWith(AndroidJUnit4::class)
class VoiceTranscriptionUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun transcribedTextAppearsOnScreenAndForwardsToConfirmation() {
        var confirmedText: String? = null
        val transcript = "Cria uma tarefa, board: Pessoal, titulo: estudar DAM"

        composeRule.setContent {
            FlowTaskTheme {
                VoiceTranscriptionStatusCard(
                    state = VoiceTranscriptionUiState.Transcribed(transcript),
                    onConfirmTranscript = { confirmedText = it },
                    onRetry = {},
                    onRecordAgain = {},
                )
            }
        }

        composeRule.onNodeWithTag(VoiceUploadTags.TRANSCRIPT_TEXT).assertIsDisplayed()
        composeRule.onNodeWithText(transcript).assertIsDisplayed()
        composeRule.onNodeWithTag(VoiceUploadTags.CONFIRM_BUTTON).performClick()

        assertEquals(transcript, confirmedText)
    }

    @Test
    fun offlineErrorShowsPortugueseMessageAndRetryButton() {
        var retried = 0

        composeRule.setContent {
            FlowTaskTheme {
                VoiceTranscriptionStatusCard(
                    state = VoiceTranscriptionUiState.Error(
                        audioFile = File("comando.m4a"),
                        messageRes = R.string.voice_upload_error_offline,
                    ),
                    onConfirmTranscript = {},
                    onRetry = { retried++ },
                    onRecordAgain = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.voice_upload_error_offline)).assertIsDisplayed()
        composeRule.onNodeWithTag(VoiceUploadTags.RETRY_BUTTON).performClick()
        assertEquals(1, retried)
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)
}
