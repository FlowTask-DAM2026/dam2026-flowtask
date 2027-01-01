package pt.uptomar.dam2026.flowtask.ui.navigation

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.reflect.KClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.FlowTaskApp
import pt.uptomar.dam2026.flowtask.ui.FlowTaskAppTags
import pt.uptomar.dam2026.flowtask.ui.auth.AuthScreenTags
import pt.uptomar.dam2026.flowtask.ui.boards.BoardsScreenTags
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/**
 * Issue 0.3: é possível navegar entre todos os ecrãs e o botão de voltar funciona como esperado.
 * Issue 0.4: o ecrã Sobre está acessível a partir do ecrã inicial.
 */
@RunWith(AndroidJUnit4::class)
class NavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    @Before
    fun setUp() {
        composeRule.setContent {
            navController = rememberNavController()
            FlowTaskTheme { FlowTaskApp(navController) }
        }
    }

    @Test
    fun appStartsOnLogin() {
        assertCurrentRoute(LoginRoute::class)
        composeRule.onNodeWithText(text(R.string.login_subtitle)).assertIsDisplayed()
    }

    @Test
    fun loginOpensBoardsAndBackDoesNotReturnToLogin() {
        submitValidLogin()

        assertCurrentRoute(BoardsRoute::class)
        composeRule.onNodeWithText(text(R.string.boards_title)).assertIsDisplayed()
        // O login saiu da pilha: voltar a partir daqui fecha a app.
        assertNull(navController.previousBackStackEntry)
    }

    @Test
    fun registerOpensFromLoginAndBackReturnsToLogin() {
        click(R.string.login_go_to_register)
        assertCurrentRoute(RegisterRoute::class)

        Espresso.pressBack()

        assertCurrentRoute(LoginRoute::class)
    }

    @Test
    fun registeringOpensBoardsWithoutAuthScreensInTheBackStack() {
        click(R.string.login_go_to_register)
        composeRule.onNodeWithTag(AuthScreenTags.EMAIL_FIELD).performTextInput("ana@example.pt")
        composeRule.onNodeWithTag(AuthScreenTags.PASSWORD_FIELD).performTextInput("password123")
        composeRule.onNodeWithTag(AuthScreenTags.CONFIRM_PASSWORD_FIELD).performTextInput("password123")
        click(R.string.register_submit)

        assertCurrentRoute(BoardsRoute::class)
        assertNull(navController.previousBackStackEntry)
    }

    @Test
    fun bottomBarSwitchesBetweenBoardsAndCalendarAndBackReturnsToBoards() {
        submitValidLogin()

        composeRule.onNodeWithTag(FlowTaskAppTags.navItem(TopLevelDestination.CALENDAR)).performClick()
        assertCurrentRoute(CalendarRoute::class)
        composeRule.onNodeWithText(text(R.string.calendar_title)).assertIsDisplayed()

        composeRule.onNodeWithTag(FlowTaskAppTags.navItem(TopLevelDestination.BOARDS)).performClick()
        assertCurrentRoute(BoardsRoute::class)

        composeRule.onNodeWithTag(FlowTaskAppTags.navItem(TopLevelDestination.CALENDAR)).performClick()
        Espresso.pressBack()
        assertCurrentRoute(BoardsRoute::class)
    }

    @Test
    fun boardOpensWithItsIdAndBackReturnsToBoards() {
        submitValidLogin()
        composeRule.onNodeWithTag(BoardsScreenTags.boardCard(1L)).performClick()

        assertCurrentRoute(BoardRoute::class)
        assertEquals(1L, navController.currentBackStackEntry!!.toRoute<BoardRoute>().id)

        composeRule.onNodeWithContentDescription(text(R.string.action_back)).performClick()
        assertCurrentRoute(BoardsRoute::class)
    }

    @Test
    fun micButtonOpensVoiceThenConfirmationAndHelp() {
        submitValidLogin()
        composeRule.onNodeWithTag(FlowTaskAppTags.VOICE_BUTTON).performClick()
        assertCurrentRoute(VoiceRoute::class)

        click(R.string.voice_go_to_confirmation)
        assertCurrentRoute(ConfirmationRoute::class)
        Espresso.pressBack()
        assertCurrentRoute(VoiceRoute::class)

        click(R.string.voice_go_to_help)
        assertCurrentRoute(HelpRoute::class)
        Espresso.pressBack()
        Espresso.pressBack()
        assertCurrentRoute(BoardsRoute::class)
    }

    @Test
    fun micButtonIsAlsoAvailableOnCalendar() {
        submitValidLogin()
        composeRule.onNodeWithTag(FlowTaskAppTags.navItem(TopLevelDestination.CALENDAR)).performClick()

        composeRule.onNodeWithTag(FlowTaskAppTags.VOICE_BUTTON).performClick()

        assertCurrentRoute(VoiceRoute::class)
    }

    @Test
    fun aboutIsReachableFromLogin() {
        click(R.string.action_about)

        assertCurrentRoute(AboutRoute::class)
        Espresso.pressBack()
        assertCurrentRoute(LoginRoute::class)
    }

    @Test
    fun aboutIsReachableFromBoards() {
        submitValidLogin()
        composeRule.onNodeWithContentDescription(text(R.string.action_about)).performClick()

        assertCurrentRoute(AboutRoute::class)
        composeRule.onNodeWithText(text(R.string.about_course)).assertIsDisplayed()
        Espresso.pressBack()
        assertCurrentRoute(BoardsRoute::class)
    }

    private fun submitValidLogin() {
        composeRule.onNodeWithTag(AuthScreenTags.EMAIL_FIELD).performTextInput("ana@example.pt")
        composeRule.onNodeWithTag(AuthScreenTags.PASSWORD_FIELD).performTextInput("password123")
        click(R.string.login_submit)
    }

    private fun text(@StringRes id: Int): String = composeRule.activity.getString(id)

    /** Clica no botão com este texto (o título do ecrã pode ter o mesmo texto, mas não é clicável). */
    private fun click(@StringRes id: Int) {
        composeRule.onNode(hasText(text(id)) and hasClickAction()).performClick()
    }

    private fun assertCurrentRoute(route: KClass<*>) {
        composeRule.waitForIdle()
        val current = navController.currentDestination
        assertTrue("Ecrã atual: ${current?.route}, esperado: ${route.simpleName}", current?.hasRoute(route) == true)
    }
}
