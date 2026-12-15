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
        val authGateway = (application as? FlowTaskApplication)?.container?.authRepository
        setContent {
            FlowTaskTheme {
                if (authGateway != null) {
                    FlowTaskApp(authGateway = authGateway)
                } else {
                    FlowTaskApp()
                }
            }
        }
    }
}
