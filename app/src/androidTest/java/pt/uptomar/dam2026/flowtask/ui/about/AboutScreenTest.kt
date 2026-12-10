package pt.uptomar.dam2026.flowtask.ui.about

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

/** Issue 0.4: o ecrã Sobre mostra o curso, a UC, o ano letivo, os autores e todos os créditos. */
@RunWith(AndroidJUnit4::class)
class AboutScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        composeRule.setContent { FlowTaskTheme { AboutScreen(onBack = {}) } }
    }

    @Test
    fun showsCourseCurricularUnitAndAcademicYear() {
        listOf(R.string.about_course, R.string.about_uc, R.string.about_year).forEach {
            scrollTo(text(it))
            composeRule.onNodeWithText(text(it)).assertIsDisplayed()
        }
    }

    @Test
    fun showsEveryAuthor() {
        AboutContent.authors.forEach { author ->
            scrollTo(text(author.name))
            composeRule.onNodeWithText(text(author.name)).assertIsDisplayed()
        }
    }

    @Test
    fun showsEveryLibraryFrameworkAndService() {
        AboutContent.allCredits.forEach { credit ->
            scrollTo(credit.name)
            composeRule.onNodeWithText(credit.name).assertIsDisplayed()
        }
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)

    private fun scrollTo(text: String) {
        composeRule.onNodeWithTag(ABOUT_LIST_TAG).performScrollToNode(hasText(text))
    }
}
