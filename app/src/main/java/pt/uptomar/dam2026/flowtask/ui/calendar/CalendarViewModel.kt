package pt.uptomar.dam2026.flowtask.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.uptomar.dam2026.flowtask.data.local.EventEntity
import pt.uptomar.dam2026.flowtask.data.repository.EventGateway
import pt.uptomar.dam2026.flowtask.data.repository.RepositoryResult

/** Estado do ecrã mensal de calendário (ADR-0010, ADR-0013, issue #31). */
data class CalendarUiState(
    val visibleMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val eventsInMonth: List<EventEntity> = emptyList(),
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val snackbarMessage: String? = null,
    val isCreateSheetOpen: Boolean = false,
    val isSavingEvent: Boolean = false,
    val selectedEvent: EventEntity? = null,
    val editingEvent: EventEntity? = null,
    val deleteEventDialog: EventEntity? = null,
    val isDeletingEvent: Boolean = false,
) {
    val datesWithEvents: Set<LocalDate>
        get() = eventsInMonth.mapTo(mutableSetOf()) { it.date }

    val selectedDayEvents: List<EventEntity>
        get() = eventsInMonth
            .filter { it.date == selectedDate }
            .sortedWith(compareBy<EventEntity> { it.startTime }.thenBy { it.id })
}

/**
 * ViewModel do ecrã de calendário mensal: observa os eventos do mês visível no Room, atualiza
 * online-primeiro ao mudar de mês ou puxar para atualizar, permite navegar entre meses e voltar
 * a "Hoje", e cria novos eventos através do [EventForm] (issues #31 e #32).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val gateway: EventGateway,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    initialDate: LocalDate = todayProvider(),
    private val externalScope: CoroutineScope? = null,
    refreshOnInit: Boolean = true,
) : ViewModel() {

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val visibleMonthFlow = MutableStateFlow(YearMonth.from(initialDate))

    private val _uiState = MutableStateFlow(
        CalendarUiState(
            visibleMonth = YearMonth.from(initialDate),
            selectedDate = initialDate,
            today = todayProvider(),
        ),
    )
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            visibleMonthFlow
                .flatMapLatest { month ->
                    gateway.observeEventsInRange(month.atDay(1), month.atEndOfMonth())
                }
                .collect { events ->
                    _uiState.update { state ->
                        val refreshedSelected = state.selectedEvent?.let { sel -> events.find { it.id == sel.id } }
                        state.copy(eventsInMonth = events, selectedEvent = refreshedSelected)
                    }
                }
        }
        if (refreshOnInit) {
            refresh()
        }
    }

    fun selectDate(date: LocalDate) {
        val targetMonth = YearMonth.from(date)
        val monthChanged = targetMonth != _uiState.value.visibleMonth
        _uiState.update { it.copy(selectedDate = date, visibleMonth = targetMonth) }
        if (monthChanged) {
            visibleMonthFlow.value = targetMonth
            refresh(targetMonth)
        }
    }

    fun previousMonth() {
        val next = _uiState.value.visibleMonth.minusMonths(1)
        switchToMonth(next, selectDate = next.atDay(1))
    }

    fun nextMonth() {
        val next = _uiState.value.visibleMonth.plusMonths(1)
        switchToMonth(next, selectDate = next.atDay(1))
    }

    fun goToToday() {
        val today = todayProvider()
        val month = YearMonth.from(today)
        _uiState.update { it.copy(today = today) }
        switchToMonth(month, selectDate = today)
    }

    fun refresh(month: YearMonth = _uiState.value.visibleMonth) {
        _uiState.update { it.copy(isRefreshing = true) }
        scope.launch {
            when (val result = gateway.refreshEvents(month.atDay(1), month.atEndOfMonth())) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(isRefreshing = false, isOffline = false)
                }

                is RepositoryResult.Error -> _uiState.update { state ->
                    state.copy(
                        isRefreshing = false,
                        isOffline = result.isOffline,
                        snackbarMessage = if (result.isOffline) state.snackbarMessage else result.message,
                    )
                }
            }
        }
    }

    fun openCreateEvent() {
        _uiState.update { it.copy(isCreateSheetOpen = true) }
    }

    fun dismissCreateEvent() {
        if (_uiState.value.isSavingEvent) return
        _uiState.update { it.copy(isCreateSheetOpen = false) }
    }

    fun createEvent(values: EventFormValues) {
        if (_uiState.value.isSavingEvent) return
        val date = values.date ?: return
        val startTime = values.startTime ?: return
        _uiState.update { it.copy(isSavingEvent = true) }

        scope.launch {
            val result = gateway.createEvent(
                title = values.title,
                date = date,
                startTime = startTime,
                endTime = values.endTime,
                location = values.location.takeIf { it.isNotBlank() },
                description = values.description.takeIf { it.isNotBlank() },
            )
            when (result) {
                is RepositoryResult.Success -> {
                    val createdMonth = YearMonth.from(result.data.date)
                    val monthChanged = createdMonth != _uiState.value.visibleMonth
                    _uiState.update {
                        it.copy(
                            isSavingEvent = false,
                            isCreateSheetOpen = false,
                            selectedDate = result.data.date,
                            visibleMonth = createdMonth,
                            isOffline = false,
                        )
                    }
                    if (monthChanged) {
                        visibleMonthFlow.value = createdMonth
                    }
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(
                        isSavingEvent = false,
                        isOffline = result.isOffline || it.isOffline,
                        snackbarMessage = result.message,
                    )
                }
            }
        }
    }

    fun openEventDetail(event: EventEntity) {
        _uiState.update { it.copy(selectedEvent = event) }
    }

    fun dismissEventDetail() {
        _uiState.update { it.copy(selectedEvent = null) }
    }

    fun startEditingSelectedEvent() {
        val event = _uiState.value.selectedEvent ?: return
        _uiState.update { it.copy(selectedEvent = null, editingEvent = event) }
    }

    fun dismissEditEvent() {
        if (_uiState.value.isSavingEvent) return
        _uiState.update { it.copy(editingEvent = null) }
    }

    fun updateEvent(values: EventFormValues) {
        val event = _uiState.value.editingEvent ?: return
        if (_uiState.value.isSavingEvent) return
        val date = values.date ?: return
        val startTime = values.startTime ?: return
        _uiState.update { it.copy(isSavingEvent = true) }

        scope.launch {
            val result = gateway.updateEvent(
                eventId = event.id,
                title = values.title,
                date = date,
                startTime = startTime,
                endTime = values.endTime,
                location = values.location.takeIf { it.isNotBlank() },
                description = values.description.takeIf { it.isNotBlank() },
            )
            when (result) {
                is RepositoryResult.Success -> {
                    val updatedMonth = YearMonth.from(result.data.date)
                    val monthChanged = updatedMonth != _uiState.value.visibleMonth
                    _uiState.update {
                        it.copy(
                            isSavingEvent = false,
                            editingEvent = null,
                            selectedDate = result.data.date,
                            visibleMonth = updatedMonth,
                            isOffline = false,
                        )
                    }
                    if (monthChanged) {
                        visibleMonthFlow.value = updatedMonth
                    }
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(
                        isSavingEvent = false,
                        isOffline = result.isOffline || it.isOffline,
                        snackbarMessage = result.message,
                    )
                }
            }
        }
    }

    fun requestDeleteSelectedEvent() {
        val event = _uiState.value.selectedEvent ?: return
        _uiState.update { it.copy(deleteEventDialog = event) }
    }

    fun dismissDeleteEvent() {
        if (_uiState.value.isDeletingEvent) return
        _uiState.update { it.copy(deleteEventDialog = null) }
    }

    fun confirmDeleteEvent() {
        val event = _uiState.value.deleteEventDialog ?: return
        if (_uiState.value.isDeletingEvent) return
        _uiState.update { it.copy(isDeletingEvent = true) }
        scope.launch {
            when (val result = gateway.deleteEvent(event.id)) {
                is RepositoryResult.Success -> _uiState.update {
                    it.copy(
                        isDeletingEvent = false,
                        deleteEventDialog = null,
                        selectedEvent = null,
                        isOffline = false,
                    )
                }

                is RepositoryResult.Error -> _uiState.update {
                    it.copy(
                        isDeletingEvent = false,
                        deleteEventDialog = null,
                        isOffline = result.isOffline || it.isOffline,
                        snackbarMessage = result.message,
                    )
                }
            }
        }
    }

    fun onSnackbarDismissed() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun switchToMonth(month: YearMonth, selectDate: LocalDate) {
        val changed = month != _uiState.value.visibleMonth
        _uiState.update { it.copy(visibleMonth = month, selectedDate = selectDate) }
        if (changed) {
            visibleMonthFlow.value = month
            refresh(month)
        }
    }
}

/** Constrói as células de uma grelha mensal (Segunda a Domingo), com `null` nos espaços vazios. */
internal fun buildMonthCalendarCells(month: YearMonth): List<LocalDate?> {
    val firstDay = month.atDay(1)
    // DayOfWeek.MONDAY == 1 .. SUNDAY == 7
    val leadingBlanks = firstDay.dayOfWeek.value - 1
    val days = (1..month.lengthOfMonth()).map { day -> month.atDay(day) }
    val cells = buildList {
        repeat(leadingBlanks) { add(null) }
        addAll(days)
        val remainder = size % 7
        if (remainder != 0) {
            repeat(7 - remainder) { add(null) }
        }
    }
    return cells
}
