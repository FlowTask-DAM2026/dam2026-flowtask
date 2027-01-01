package pt.uptomar.dam2026.flowtask.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.flowtask.data.repository.BoardGateway
import pt.uptomar.dam2026.flowtask.data.repository.EmptyEventGateway
import pt.uptomar.dam2026.flowtask.data.repository.EmptyTaskGateway
import pt.uptomar.dam2026.flowtask.data.repository.EmptyVoiceGateway
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.TaskGateway
import pt.uptomar.dam2026.flowtask.data.repository.VoiceGateway
import pt.uptomar.dam2026.flowtask.ui.about.AboutScreen
import pt.uptomar.dam2026.flowtask.ui.auth.AuthGateway
import pt.uptomar.dam2026.flowtask.ui.auth.LocalAuthGateway
import pt.uptomar.dam2026.flowtask.ui.auth.LoginScreen
import pt.uptomar.dam2026.flowtask.ui.auth.RegisterScreen
import pt.uptomar.dam2026.flowtask.ui.boards.BoardScreen
import pt.uptomar.dam2026.flowtask.ui.boards.BoardsScreen
import pt.uptomar.dam2026.flowtask.ui.boards.SampleBoardGateway
import pt.uptomar.dam2026.flowtask.ui.calendar.CalendarScreen
import pt.uptomar.dam2026.flowtask.ui.voice.ConfirmationScreen
import pt.uptomar.dam2026.flowtask.ui.voice.HelpScreen
import pt.uptomar.dam2026.flowtask.ui.voice.VoiceScreen

/**
 * Mapa de navegação da app: liga cada rota ao seu ecrã (Navigation Compose, ADR-0013).
 *
 * Os ecrãs não conhecem o [NavHostController]: recebem funções como `onBack` e é aqui que se
 * decide para onde cada uma leva. Assim os ecrãs podem ser testados e pré-visualizados sozinhos.
 */
@Composable
fun FlowTaskNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    authGateway: AuthGateway = LocalAuthGateway,
    boardGateway: BoardGateway = SampleBoardGateway,
    taskGateway: TaskGateway = EmptyTaskGateway,
    eventGateway: EventGateway = EmptyEventGateway,
    voiceGateway: VoiceGateway = EmptyVoiceGateway,
    lastUsedBoardIdFlow: Flow<Long?> = flowOf(null),
    onBoardVisited: suspend (Long) -> Unit = {},
) {
    val goBack: () -> Unit = { navController.navigateUp() }
    val coroutineScope = rememberCoroutineScope()
    var pendingCalendarDate by remember { mutableStateOf<LocalDate?>(null) }

    NavHost(
        navController = navController,
        startDestination = LoginRoute,
        modifier = modifier,
    ) {
        composable<LoginRoute> {
            LoginScreen(
                onLogin = navController::navigateToHome,
                onRegister = { navController.navigate(RegisterRoute) },
                onAbout = { navController.navigate(AboutRoute) },
                gateway = authGateway,
            )
        }
        composable<RegisterRoute> {
            RegisterScreen(
                onRegistered = navController::navigateToHome,
                onBack = goBack,
                gateway = authGateway,
            )
        }
        composable<BoardsRoute> {
            BoardsScreen(
                onOpenBoard = { id -> navController.navigate(BoardRoute(id)) },
                onAbout = { navController.navigate(AboutRoute) },
                onLogout = {
                    coroutineScope.launch {
                        authGateway.logout()
                        navController.navigateToLogin()
                    }
                },
                boardGateway = boardGateway,
            )
        }
        composable<BoardRoute> { entry ->
            BoardScreen(
                boardId = entry.toRoute<BoardRoute>().id,
                onBack = goBack,
                boardGateway = boardGateway,
                taskGateway = taskGateway,
                onBoardVisited = onBoardVisited,
            )
        }
        composable<CalendarRoute> {
            CalendarScreen(
                eventGateway = eventGateway,
                requestedDate = pendingCalendarDate,
                onRequestedDateConsumed = { pendingCalendarDate = null },
            )
        }
        composable<VoiceRoute> {
            VoiceScreen(
                onConfirm = { navController.navigate(ConfirmationRoute()) },
                onTranscribed = { text -> navController.navigate(ConfirmationRoute(transcript = text)) },
                onHelp = { navController.navigate(HelpRoute) },
                onBack = goBack,
                voiceGateway = voiceGateway,
            )
        }
        composable<ConfirmationRoute> { entry ->
            val route = entry.toRoute<ConfirmationRoute>()
            ConfirmationScreen(
                initialTranscript = route.transcript,
                onBack = goBack,
                onRecordAgain = goBack,
                onCancel = { navController.popBackStack<VoiceRoute>(inclusive = true) },
                onTaskCreated = { boardId ->
                    navController.navigate(BoardRoute(boardId)) {
                        popUpTo<VoiceRoute> { inclusive = true }
                    }
                },
                onEventCreated = { date ->
                    pendingCalendarDate = date
                    navController.navigate(CalendarRoute) {
                        popUpTo<VoiceRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                boardGateway = boardGateway,
                taskGateway = taskGateway,
                eventGateway = eventGateway,
                lastUsedBoardIdFlow = lastUsedBoardIdFlow,
            )
        }
        composable<HelpRoute> {
            HelpScreen(onBack = goBack)
        }
        composable<AboutRoute> {
            AboutScreen(onBack = goBack)
        }
    }
}

/**
 * Leva ao ecrã inicial depois do login ou do registo. Os ecrãs de autenticação saem da pilha,
 * para o botão de voltar fechar a app em vez de regressar ao login.
 */
fun NavHostController.navigateToHome() {
    navigate(BoardsRoute) {
        popUpTo<LoginRoute> { inclusive = true }
    }
}

/**
 * Regressa ao ecrã de login após terminar sessão, limpando a pilha para o botão de voltar não
 * reabrir ecrãs autenticados.
 */
fun NavHostController.navigateToLogin() {
    navigate(LoginRoute) {
        popUpTo(0) { inclusive = true }
    }
}

/**
 * Troca entre os separadores da barra inferior sem acumular ecrãs na pilha: voltar a partir do
 * Calendário leva sempre aos Boards, e cada separador guarda o seu estado.
 */
fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo<BoardsRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
