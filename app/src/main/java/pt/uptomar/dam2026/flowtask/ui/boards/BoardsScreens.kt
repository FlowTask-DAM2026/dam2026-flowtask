package pt.uptomar.dam2026.flowtask.ui.boards

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskScaffold
import pt.uptomar.dam2026.flowtask.ui.components.PlaceholderContent
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

// Esqueletos dos ecrãs de boards. A lista, o board Kanban e as tarefas chegam na fase 3
// (ADR-0010).

/** Id usado pelo botão provisório que abre um board, até existir a lista real. */
private const val EXAMPLE_BOARD_ID = 1L

/** Ecrã inicial da app depois de entrar. Dá acesso ao ecrã Sobre (regra de DAM, ADR-0014). */
@Composable
fun BoardsScreen(
    onOpenBoard: (Long) -> Unit,
    onAbout: () -> Unit,
    onLogout: (() -> Unit)? = null,
) {
    FlowTaskScaffold(
        title = stringResource(R.string.boards_title),
        actions = {
            if (onLogout != null) {
                TextButton(onClick = onLogout) {
                    Text(stringResource(R.string.action_logout))
                }
            }
            IconButton(onClick = onAbout) {
                Icon(painterResource(R.drawable.ic_info), contentDescription = stringResource(R.string.action_about))
            }
        },
    ) { padding ->
        PlaceholderContent(stringResource(R.string.boards_placeholder), padding) {
            OutlinedButton(onClick = { onOpenBoard(EXAMPLE_BOARD_ID) }) {
                Text(stringResource(R.string.boards_open_example))
            }
        }
    }
}

/** Board Kanban com as colunas A fazer, Em curso e Concluído. */
@Composable
fun BoardScreen(
    boardId: Long,
    onBack: () -> Unit,
) {
    FlowTaskScaffold(title = stringResource(R.string.board_title), onBack = onBack) { padding ->
        PlaceholderContent(stringResource(R.string.board_placeholder, boardId), padding)
    }
}

@Preview(showBackground = true)
@Composable
private fun BoardsScreenPreview() {
    FlowTaskTheme { BoardsScreen(onOpenBoard = {}, onAbout = {}) }
}
