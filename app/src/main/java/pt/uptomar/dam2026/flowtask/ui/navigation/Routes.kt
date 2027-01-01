package pt.uptomar.dam2026.flowtask.ui.navigation

import kotlinx.serialization.Serializable

// Rotas da app. Com o Navigation Compose, cada rota é uma classe @Serializable: os argumentos
// (como o id do board) são propriedades da classe, verificadas pelo compilador, em vez de texto
// do tipo "board/{id}".

@Serializable
data object LoginRoute

@Serializable
data object RegisterRoute

/** Ecrã inicial depois de entrar na app. */
@Serializable
data object BoardsRoute

@Serializable
data class BoardRoute(val id: Long)

@Serializable
data object CalendarRoute

@Serializable
data object VoiceRoute

@Serializable
data class ConfirmationRoute(val transcript: String = "")

@Serializable
data object HelpRoute

@Serializable
data object AboutRoute
