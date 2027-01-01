package pt.uptomar.dam2026.flowtask.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.EmptyEventGateway
import pt.uptomar.dam2026.flowtask.data.repository.EmptyTaskGateway
import pt.uptomar.dam2026.flowtask.data.repository.EmptyVoiceGateway
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway
import pt.uptomar.dam2026.flowtask.data.repository.VoiceGateway
import pt.uptomar.dam2026.flowtask.ui.auth.AuthGateway
import pt.uptomar.dam2026.flowtask.ui.auth.LocalAuthGateway
import pt.uptomar.dam2026.flowtask.ui.boards.SampleBoardGateway
import pt.uptomar.dam2026.flowtask.ui.navigation.FlowTaskNavHost
import pt.uptomar.dam2026.flowtask.ui.navigation.TopLevelDestination
import pt.uptomar.dam2026.flowtask.ui.navigation.VoiceRoute
import pt.uptomar.dam2026.flowtask.ui.navigation.navigateToTopLevel

/** Tags usadas pelos testes de UI para encontrar a barra inferior e o botão do microfone. */
object FlowTaskAppTags {
    const val VOICE_BUTTON = "voice_button"
    fun navItem(destination: TopLevelDestination) = "nav_${destination.name.lowercase()}"
}

/**
 * Estrutura comum da app: barra inferior (Boards e Calendário) e botão flutuante do microfone,
 * visíveis só nos ecrãs principais. Os restantes ecrãs ocupam o espaço todo.
 */
@Composable
fun FlowTaskApp(
    navController: NavHostController = rememberNavController(),
    authGateway: AuthGateway = LocalAuthGateway,
    boardGateway: BoardGateway = SampleBoardGateway,
    taskGateway: TaskGateway = EmptyTaskGateway,
    eventGateway: EventGateway = EmptyEventGateway,
    voiceGateway: VoiceGateway = EmptyVoiceGateway,
    lastUsedBoardIdFlow: Flow<Long?> = flowOf(null),
    onBoardVisited: suspend (Long) -> Unit = {},
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevel = TopLevelDestination.entries.any { currentDestination.isOn(it) }

    Scaffold(
        bottomBar = {
            if (isTopLevel) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = currentDestination.isOn(destination),
                            onClick = { navController.navigateToTopLevel(destination) },
                            icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                            label = { Text(stringResource(destination.label)) },
                            modifier = Modifier.testTag(FlowTaskAppTags.navItem(destination)),
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (isTopLevel) {
                FloatingActionButton(
                    onClick = { navController.navigate(VoiceRoute) },
                    modifier = Modifier.testTag(FlowTaskAppTags.VOICE_BUTTON),
                ) {
                    Icon(painterResource(R.drawable.ic_mic), contentDescription = stringResource(R.string.action_voice))
                }
            }
        },
        // As margens do sistema (barra de estado e de navegação) ficam a cargo de cada ecrã.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        FlowTaskNavHost(
            navController = navController,
            authGateway = authGateway,
            boardGateway = boardGateway,
            taskGateway = taskGateway,
            eventGateway = eventGateway,
            voiceGateway = voiceGateway,
            lastUsedBoardIdFlow = lastUsedBoardIdFlow,
            onBoardVisited = onBoardVisited,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        )
    }
}

private fun NavDestination?.isOn(destination: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(destination.routeClass) } == true
