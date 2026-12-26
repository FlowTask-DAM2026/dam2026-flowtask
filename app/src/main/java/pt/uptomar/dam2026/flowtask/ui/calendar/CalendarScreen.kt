package pt.uptomar.dam2026.flowtask.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.data.local.EventEntity
import pt.uptomar.dam2026.flowtask.data.repository.EmptyEventGateway
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.di.appViewModelFactory
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskEmptyState
import pt.uptomar.dam2026.flowtask.ui.components.OfflineCacheBanner
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Tags usadas pelos testes de UI do ecrã de calendário e do detalhe de evento (issues #31 e #33). */
object CalendarScreenTags {
    const val NEW_EVENT_BUTTON = "calendar_new_event_button"
    const val PREVIOUS_MONTH_BUTTON = "calendar_prev_month"
    const val NEXT_MONTH_BUTTON = "calendar_next_month"
    const val TODAY_BUTTON = "calendar_today_button"
    const val MONTH_LABEL = "calendar_month_label"
    const val DETAIL_EDIT_BUTTON = "event_detail_edit_button"
    const val DETAIL_DELETE_BUTTON = "event_detail_delete_button"
    const val DELETE_CONFIRM_BUTTON = "event_delete_confirm_button"
    const val DELETE_CANCEL_BUTTON = "event_delete_cancel_button"
    fun dayCell(date: LocalDate) = "calendar_day_$date"
    fun dayMarker(date: LocalDate) = "calendar_marker_$date"
    fun eventCard(eventId: Long) = "calendar_event_$eventId"
}

/**
 * Ecrã de calendário mensal com marcação dos dias com eventos, navegação entre meses, botão "Hoje"
 * e lista dos eventos do dia selecionado (ADR-0010, ADR-0013, issue #31).
 *
 * Optou-se por uma grelha mensal pura em Jetpack Compose + `java.time.YearMonth` (em vez de
 * adicionar `kizitonwose/Calendar`) para manter o projeto sem dependências externas adicionais,
 * com semana Seg–Dom em PT-PT e testes determinísticos.
 */
@Composable
fun CalendarScreen(
    eventGateway: EventGateway = EmptyEventGateway,
    initialDate: LocalDate = LocalDate.now(),
    requestedDate: LocalDate? = null,
    onRequestedDateConsumed: () -> Unit = {},
    onEventClick: (EventEntity) -> Unit = {},
    viewModel: CalendarViewModel = viewModel(
        factory = appViewModelFactory {
            CalendarViewModel(gateway = eventGateway, initialDate = initialDate)
        },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(requestedDate) {
        if (requestedDate != null) {
            viewModel.selectDate(requestedDate)
            onRequestedDateConsumed()
        }
    }

    CalendarScreenContent(
        uiState = uiState,
        onSelectDate = viewModel::selectDate,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onGoToToday = viewModel::goToToday,
        onRefresh = viewModel::refresh,
        onOpenCreateEvent = viewModel::openCreateEvent,
        onDismissCreateEvent = viewModel::dismissCreateEvent,
        onCreateEvent = viewModel::createEvent,
        onEventClick = { event ->
            viewModel.openEventDetail(event)
            onEventClick(event)
        },
        onDismissEventDetail = viewModel::dismissEventDetail,
        onEditSelectedEvent = viewModel::startEditingSelectedEvent,
        onDismissEditEvent = viewModel::dismissEditEvent,
        onUpdateEvent = viewModel::updateEvent,
        onRequestDeleteSelectedEvent = viewModel::requestDeleteSelectedEvent,
        onDismissDeleteEvent = viewModel::dismissDeleteEvent,
        onConfirmDeleteEvent = viewModel::confirmDeleteEvent,
        onSnackbarDismissed = viewModel::onSnackbarDismissed,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreenContent(
    uiState: CalendarUiState,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGoToToday: () -> Unit,
    onRefresh: () -> Unit,
    onOpenCreateEvent: () -> Unit,
    onDismissCreateEvent: () -> Unit,
    onCreateEvent: (EventFormValues) -> Unit,
    onEventClick: (EventEntity) -> Unit,
    onSnackbarDismissed: () -> Unit,
    onDismissEventDetail: () -> Unit = {},
    onEditSelectedEvent: () -> Unit = {},
    onDismissEditEvent: () -> Unit = {},
    onUpdateEvent: (EventFormValues) -> Unit = {},
    onRequestDeleteSelectedEvent: () -> Unit = {},
    onDismissDeleteEvent: () -> Unit = {},
    onConfirmDeleteEvent: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val portugueseLocale = remember { Locale.forLanguageTag("pt-PT") }
    val monthFormatter = remember(portugueseLocale) { DateTimeFormatter.ofPattern("LLLL yyyy", portugueseLocale) }
    val dayHeaderFormatter = remember(portugueseLocale) { DateTimeFormatter.ofPattern("d 'de' MMMM", portugueseLocale) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onSnackbarDismissed()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.calendar_title)) },
                actions = {
                    TextButton(
                        onClick = onGoToToday,
                        modifier = Modifier.testTag(CalendarScreenTags.TODAY_BUTTON),
                    ) {
                        Text(stringResource(R.string.calendar_action_today))
                    }
                    TextButton(
                        onClick = onOpenCreateEvent,
                        modifier = Modifier.testTag(CalendarScreenTags.NEW_EVENT_BUTTON),
                    ) {
                        Text(stringResource(R.string.calendar_action_new_event))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (uiState.isOffline) {
                    item(key = "offline_banner") {
                        OfflineCacheBanner(onRetry = onRefresh)
                    }
                }

                item(key = "month_grid") {
                    MonthCalendarCard(
                        visibleMonth = uiState.visibleMonth,
                        selectedDate = uiState.selectedDate,
                        today = uiState.today,
                        datesWithEvents = uiState.datesWithEvents,
                        monthTitle = uiState.visibleMonth.format(monthFormatter)
                            .replaceFirstChar { it.titlecase(portugueseLocale) },
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onSelectDate = onSelectDate,
                    )
                }

                item(key = "day_header") {
                    Text(
                        text = uiState.selectedDate.format(dayHeaderFormatter),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                val dayEvents = uiState.selectedDayEvents
                if (dayEvents.isEmpty()) {
                    item(key = "empty_day") {
                        FlowTaskEmptyState(
                            title = stringResource(R.string.calendar_empty_day_title),
                            description = stringResource(R.string.calendar_empty_day_description),
                            actionLabel = stringResource(R.string.calendar_action_new_event),
                            onAction = onOpenCreateEvent,
                        )
                    }
                } else {
                    items(items = dayEvents, key = { it.id }) { event ->
                        CalendarEventCard(
                            event = event,
                            timeFormatter = timeFormatter,
                            onClick = { onEventClick(event) },
                        )
                    }
                }
            }
        }
    }

    if (uiState.isCreateSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = onDismissCreateEvent,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.calendar_create_event_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                EventForm(
                    initialValues = EventFormValues(date = uiState.selectedDate),
                    isEditing = false,
                    isSaving = uiState.isSavingEvent,
                    onSubmit = onCreateEvent,
                )
            }
        }
    }

    val detailDateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }

    uiState.selectedEvent?.let { event ->
        ModalBottomSheet(
            onDismissRequest = onDismissEventDetail,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            EventDetailSheetContent(
                event = event,
                dateFormatter = detailDateFormatter,
                timeFormatter = timeFormatter,
                onEdit = onEditSelectedEvent,
                onDelete = onRequestDeleteSelectedEvent,
            )
        }
    }

    uiState.editingEvent?.let { event ->
        ModalBottomSheet(
            onDismissRequest = onDismissEditEvent,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.event_detail_edit_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                EventForm(
                    initialValues = EventFormValues(
                        title = event.title,
                        date = event.date,
                        startTime = event.startTime,
                        endTime = event.endTime,
                        location = event.location.orEmpty(),
                        description = event.description.orEmpty(),
                    ),
                    isEditing = true,
                    isSaving = uiState.isSavingEvent,
                    onSubmit = onUpdateEvent,
                )
            }
        }
    }

    uiState.deleteEventDialog?.let { event ->
        AlertDialog(
            onDismissRequest = { if (!uiState.isDeletingEvent) onDismissDeleteEvent() },
            title = { Text(stringResource(R.string.event_delete_title)) },
            text = { Text(stringResource(R.string.event_delete_message, event.title)) },
            confirmButton = {
                TextButton(
                    onClick = onConfirmDeleteEvent,
                    enabled = !uiState.isDeletingEvent,
                    modifier = Modifier.testTag(CalendarScreenTags.DELETE_CONFIRM_BUTTON),
                ) {
                    Text(stringResource(R.string.event_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissDeleteEvent,
                    enabled = !uiState.isDeletingEvent,
                    modifier = Modifier.testTag(CalendarScreenTags.DELETE_CANCEL_BUTTON),
                ) {
                    Text(stringResource(R.string.event_delete_cancel))
                }
            },
        )
    }
}

@Composable
private fun EventDetailSheetContent(
    event: EventEntity,
    dateFormatter: DateTimeFormatter,
    timeFormatter: DateTimeFormatter,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.event_detail_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = event.title,
            style = MaterialTheme.typography.headlineSmall,
        )
        HorizontalDivider()
        Text(
            text = "${stringResource(R.string.event_detail_date_label)}: ${event.date.format(dateFormatter)}",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = "${stringResource(R.string.event_detail_time_label)}: ${
                stringResource(
                    R.string.calendar_time_range,
                    event.startTime.format(timeFormatter),
                    event.endTime.format(timeFormatter),
                )
            }",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = "${stringResource(R.string.event_detail_location_label)}: ${
                event.location?.takeIf { it.isNotBlank() } ?: stringResource(R.string.event_detail_location_none)
            }",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = stringResource(R.string.event_detail_description_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = event.description?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.event_detail_description_none),
            style = MaterialTheme.typography.bodyMedium,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onEdit,
                modifier = Modifier
                    .weight(1f)
                    .testTag(CalendarScreenTags.DETAIL_EDIT_BUTTON),
            ) {
                Text(stringResource(R.string.event_detail_action_edit))
            }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier
                    .weight(1f)
                    .testTag(CalendarScreenTags.DETAIL_DELETE_BUTTON),
            ) {
                Text(stringResource(R.string.event_detail_action_delete))
            }
        }
    }
}

@Composable
private fun MonthCalendarCard(
    visibleMonth: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    datesWithEvents: Set<LocalDate>,
    monthTitle: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
) {
    val cells = remember(visibleMonth) { buildMonthCalendarCells(visibleMonth) }
    val weekdayLabels = listOf(
        R.string.calendar_day_mon,
        R.string.calendar_day_tue,
        R.string.calendar_day_wed,
        R.string.calendar_day_thu,
        R.string.calendar_day_fri,
        R.string.calendar_day_sat,
        R.string.calendar_day_sun,
    )

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = onPreviousMonth,
                    modifier = Modifier.testTag(CalendarScreenTags.PREVIOUS_MONTH_BUTTON),
                ) {
                    Text("<")
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag(CalendarScreenTags.MONTH_LABEL),
                )
                TextButton(
                    onClick = onNextMonth,
                    modifier = Modifier.testTag(CalendarScreenTags.NEXT_MONTH_BUTTON),
                ) {
                    Text(">")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { labelRes ->
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (date != null) {
                                val isSelected = date == selectedDate
                                val isToday = date == today
                                val hasEvents = date in datesWithEvents
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                    },
                                    border = if (isToday && !isSelected) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectDate(date) }
                                        .testTag(CalendarScreenTags.dayCell(date)),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = date.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                        if (hasEvents) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                                    .testTag(CalendarScreenTags.dayMarker(date)),
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.height(5.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarEventCard(
    event: EventEntity,
    timeFormatter: DateTimeFormatter,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(CalendarScreenTags.eventCard(event.id)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(
                    R.string.calendar_time_range,
                    event.startTime.format(timeFormatter),
                    event.endTime.format(timeFormatter),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            event.location?.takeIf { it.isNotBlank() }?.let { loc ->
                Text(
                    text = loc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.of(2026, 12, 26)
    FlowTaskTheme {
        CalendarScreenContent(
            uiState = CalendarUiState(
                visibleMonth = YearMonth.from(today),
                selectedDate = today,
                today = today,
                eventsInMonth = listOf(
                    EventEntity(
                        id = 1L,
                        title = "Reunião de equipa",
                        date = today,
                        startTime = LocalTime.of(15, 0),
                        endTime = LocalTime.of(16, 0),
                        location = "Sala B2.05",
                        createdAt = Instant.EPOCH,
                        updatedAt = Instant.EPOCH,
                    ),
                ),
            ),
            onSelectDate = {},
            onPreviousMonth = {},
            onNextMonth = {},
            onGoToToday = {},
            onRefresh = {},
            onOpenCreateEvent = {},
            onDismissCreateEvent = {},
            onCreateEvent = {},
            onEventClick = {},
            onSnackbarDismissed = {},
        )
    }
}
