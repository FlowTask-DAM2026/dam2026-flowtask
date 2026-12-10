package pt.uptomar.dam2026.flowtask.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import kotlin.reflect.KClass
import pt.uptomar.dam2026.flowtask.R

/** Separadores da barra de navegação inferior. */
enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    BOARDS(BoardsRoute, BoardsRoute::class, R.string.nav_boards, R.drawable.ic_boards),
    CALENDAR(CalendarRoute, CalendarRoute::class, R.string.nav_calendar, R.drawable.ic_calendar),
}
