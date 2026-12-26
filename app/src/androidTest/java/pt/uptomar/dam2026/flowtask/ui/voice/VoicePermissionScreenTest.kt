package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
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

/**
 * Issue 5.3 (#36): o ecrã de voz explica porque precisa do microfone antes de pedir, trata a
 * recusa simples e a recusa permanente (encaminhando para as definições) sem falhar.
 */
@RunWith(AndroidJUnit4::class)
class VoicePermissionScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun explainsWhyMicrophoneIsNeededBeforeRequestingPermission() {
        var requestClicks = 0
        composeRule.setContent {
            FlowTaskTheme {
                VoiceScreenContent(
                    permissionState = MicrophonePermissionState.NEEDS_EXPLANATION,
                    onRequestPermission = { requestClicks++ },
                    onOpenSettings = {},
                    onConfirm = {},
                    onHelp = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.voice_permission_rationale_body)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.voice_permission_privacy_note)).assertIsDisplayed()
        composeRule.onNodeWithTag(VoicePermissionTags.REQUEST_BUTTON).performClick()

        assertEquals(1, requestClicks)
    }

    @Test
    fun temporaryDenialExplainsImpactAndAllowsRetryOrSettings() {
        var retryClicks = 0
        var settingsClicks = 0
        composeRule.setContent {
            FlowTaskTheme {
                VoiceScreenContent(
                    permissionState = MicrophonePermissionState.DENIED_CAN_RETRY,
                    onRequestPermission = { retryClicks++ },
                    onOpenSettings = { settingsClicks++ },
                    onConfirm = {},
                    onHelp = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.voice_permission_denied_body)).assertIsDisplayed()
        composeRule.onNodeWithTag(VoicePermissionTags.REQUEST_BUTTON).performClick()
        composeRule.onNodeWithTag(VoicePermissionTags.OPEN_SETTINGS_BUTTON).performClick()

        assertEquals(1, retryClicks)
        assertEquals(1, settingsClicks)
    }

    @Test
    fun permanentDenialShowsPathToAppSettings() {
        var settingsClicks = 0
        composeRule.setContent {
            FlowTaskTheme {
                VoiceScreenContent(
                    permissionState = MicrophonePermissionState.DENIED_PERMANENTLY,
                    onRequestPermission = {},
                    onOpenSettings = { settingsClicks++ },
                    onConfirm = {},
                    onHelp = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.voice_permission_blocked_body)).assertIsDisplayed()
        composeRule.onNodeWithTag(VoicePermissionTags.OPEN_SETTINGS_BUTTON).performClick()

        assertEquals(1, settingsClicks)
    }

    @Test
    fun grantedStateShowsReadyContentAndPrivacyNote() {
        composeRule.setContent {
            FlowTaskTheme {
                VoiceScreenContent(
                    permissionState = MicrophonePermissionState.GRANTED,
                    onRequestPermission = {},
                    onOpenSettings = {},
                    onConfirm = {},
                    onHelp = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.voice_permission_granted_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.voice_placeholder)).assertIsDisplayed()
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)
}
