package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Issue 5.11 (#44): o ecrã de ajuda apresenta os exemplos, ações, palavras-chave e formatos de data/hora. */
@RunWith(AndroidJUnit4::class)
class HelpScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        composeRule.setContent { FlowTaskTheme { HelpScreen(onBack = {}) } }
    }

    @Test
    fun showsEverySpokenCommandExample() {
        HelpContent.examples.forEach { example ->
            scrollTo(example.spokenCommand)
            composeRule.onNodeWithText(example.spokenCommand).assertIsDisplayed()
        }
    }

    @Test
    fun showsEveryKeywordFromAdr0011() {
        HelpContent.keywords.forEach { guide ->
            scrollTo(guide.keyword)
            composeRule.onNodeWithText(guide.keyword).assertIsDisplayed()
        }
    }

    @Test
    fun showsAcceptedDateAndTimeFormats() {
        listOf(R.string.help_dates_examples, R.string.help_times_examples).forEach { resId ->
            val expected = text(resId)
            scrollTo(expected)
            composeRule.onNodeWithText(expected).assertIsDisplayed()
        }
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)

    private fun scrollTo(targetText: String) {
        composeRule.onNodeWithTag(HELP_LIST_TAG).performScrollToNode(hasText(targetText))
    }
}
