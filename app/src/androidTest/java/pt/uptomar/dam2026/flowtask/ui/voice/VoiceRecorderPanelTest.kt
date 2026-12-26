package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.activity.ComponentActivity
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

/** Issue 5.4 (#37): testes de UI do painel de gravação de áudio. */
@RunWith(AndroidJUnit4::class)
class VoiceRecorderPanelTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun recordingStateShowsTimerAndStopButton() {
        var stops = 0
        composeRule.setContent {
            FlowTaskTheme {
                VoiceRecorderPanel(
                    state = VoiceRecordingState.Recording(elapsedSeconds = 12, maxSeconds = 30),
                    onStartRecording = {},
                    onStopRecording = { stops++ },
                    onSendAudio = {},
                    onDiscard = {},
                )
            }
        }

        composeRule.onNodeWithText("00:12 / 00:30").assertIsDisplayed()
        composeRule.onNodeWithTag(VoiceRecorderTags.STOP_BUTTON).performClick()
        assertEquals(1, stops)
    }

    @Test
    fun recordedStateShowsMaxDurationNoticeAndSendAction() {
        val dummyFile = File("comando.m4a")
        var sent: File? = null
        composeRule.setContent {
            FlowTaskTheme {
                VoiceRecorderPanel(
                    state = VoiceRecordingState.Recorded(
                        audioFile = dummyFile,
                        durationSeconds = 30,
                        reachedMaxDuration = true,
                    ),
                    onStartRecording = {},
                    onStopRecording = {},
                    onSendAudio = { sent = it },
                    onDiscard = {},
                )
            }
        }

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.voice_recorder_max_reached))
            .assertIsDisplayed()
        composeRule.onNodeWithTag(VoiceRecorderTags.SEND_BUTTON).performClick()
        assertEquals(dummyFile, sent)
    }
}
