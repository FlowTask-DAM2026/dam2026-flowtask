package pt.uptomar.dam2026.flowtask.ui.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskScaffold
import pt.uptomar.dam2026.flowtask.ui.components.PlaceholderContent
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Calendário único do utilizador (ADR-0010). A vista e os eventos chegam na fase 4. */
@Composable
fun CalendarScreen() {
    FlowTaskScaffold(title = stringResource(R.string.calendar_title)) { padding ->
        PlaceholderContent(stringResource(R.string.calendar_placeholder), padding)
    }
}

@Preview(showBackground = true)
@Composable
private fun CalendarScreenPreview() {
    FlowTaskTheme { CalendarScreen() }
}
