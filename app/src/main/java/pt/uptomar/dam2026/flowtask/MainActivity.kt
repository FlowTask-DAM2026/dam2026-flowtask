package pt.uptomar.dam2026.flowtask

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import pt.uptomar.dam2026.flowtask.ui.FlowTaskApp
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Única Activity da app: todos os ecrãs são Composables geridos pela navegação. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as? FlowTaskApplication)?.container
        setContent {
            FlowTaskTheme {
                if (container != null) {
                    FlowTaskApp(
                        authGateway = container.authRepository,
                        boardGateway = container.boardRepository,
                        taskGateway = container.taskRepository,
                        eventGateway = container.eventRepository,
                        voiceGateway = container.voiceRepository,
                        lastUsedBoardIdFlow = container.sessionStore.lastUsedBoardIdFlow,
                        onBoardVisited = { id -> container.sessionStore.setLastUsedBoardId(id) },
                    )
                } else {
                    FlowTaskApp()
                }
            }
        }
    }
}
