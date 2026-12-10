package pt.uptomar.dam2026.flowtask.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import pt.uptomar.dam2026.flowtask.FlowTaskApplication

/**
 * Cria uma [ViewModelProvider.Factory] para um ViewModel que precisa de dependências do
 * [AppContainer] (ADR-0013).
 *
 * Exemplo de uso num ecrã:
 * ```
 * val viewModel: BoardsViewModel = viewModel(
 *     factory = appViewModelFactory { container -> BoardsViewModel(container.boardRepository) },
 * )
 * ```
 *
 * A biblioteca Lifecycle ViewModel (`viewModelFactory`/`initializer`) trata de criar o ViewModel
 * uma só vez por ecrã e de o manter quando o ecrã roda.
 */
inline fun <reified VM : ViewModel> appViewModelFactory(
    crossinline create: (AppContainer) -> VM,
): ViewModelProvider.Factory = viewModelFactory {
    initializer { create(flowTaskApplication().container) }
}

/** Obtém a [FlowTaskApplication] a partir dos extras que o Android passa a cada factory. */
fun CreationExtras.flowTaskApplication(): FlowTaskApplication =
    checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
        "A Application não foi passada nos CreationExtras"
    } as FlowTaskApplication
