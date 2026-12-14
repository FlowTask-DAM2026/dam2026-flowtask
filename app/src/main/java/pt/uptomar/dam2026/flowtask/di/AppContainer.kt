package pt.uptomar.dam2026.flowtask.di

import android.content.Context
import pt.uptomar.dam2026.flowtask.data.local.FlowTaskDatabase

/**
 * Contentor de dependências da app: injeção de dependências manual, sem Hilt (ADR-0013).
 *
 * É criado uma única vez pela [pt.uptomar.dam2026.flowtask.FlowTaskApplication] e é aqui que se
 * constroem os objetos partilhados: o cliente HTTP, a base de dados Room e os repositórios
 * (`AuthRepository`, `BoardRepository`, `TaskRepository`, `EventRepository`, `VoiceRepository`).
 * Cada repositório entra aqui na fase que o cria.
 *
 * Os ViewModels recebem o que precisam através de [appViewModelFactory].
 *
 * Padrão seguido: codelab oficial "Add repository and Manual DI"
 * (https://developer.android.com/codelabs/basic-android-kotlin-compose-add-repository).
 */
class AppContainer(
    /** Contexto da aplicação (nunca de uma Activity), necessário para o Room e o DataStore. */
    val applicationContext: Context,
) {
    /** Instância única da cache local Room (ADR-0008), criada apenas quando é acedida. */
    val database: FlowTaskDatabase by lazy {
        FlowTaskDatabase.build(applicationContext)
    }
}
