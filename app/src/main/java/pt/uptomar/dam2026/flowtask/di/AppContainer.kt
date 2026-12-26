package pt.uptomar.dam2026.flowtask.di

import android.content.Context
import pt.uptomar.dam2026.flowtask.data.local.FlowTaskDatabase
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.repository.AuthRepository
import pt.uptomar.dam2026.flowtask.data.repository.BoardRepository
import pt.uptomar.dam2026.flowtask.data.repository.EventRepository
import pt.uptomar.dam2026.flowtask.data.repository.TaskRepository
import pt.uptomar.dam2026.flowtask.data.repository.VoiceRepository
import pt.uptomar.dam2026.flowtask.data.session.SessionStore
import pt.uptomar.dam2026.flowtask.data.session.SessionTokenProvider

/**
 * Contentor de dependências da app: injeção de dependências manual, sem Hilt (ADR-0013).
 *
 * É criado uma única vez pela [pt.uptomar.dam2026.flowtask.FlowTaskApplication] e é aqui que se
 * constroem os objetos partilhados: armazenamento de sessão, cliente HTTP, base de dados Room e
 * repositórios (`AuthRepository`, `BoardRepository`, `TaskRepository`, `EventRepository`,
 * `VoiceRepository`). Cada repositório entra aqui na fase que o cria.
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
    /** Armazenamento cifrado dos tokens de sessão e preferências do utilizador (issue #21). */
    val sessionStore: SessionStore by lazy { SessionStore.create(applicationContext) }

    /** Ponte síncrona de tokens entre o [SessionStore] e os interceptores OkHttp (issues #20 e #21). */
    val tokenProvider: SessionTokenProvider by lazy { SessionTokenProvider(sessionStore) }

    /** Cliente HTTP Retrofit + OkHttp configurado para a API REST da FlowTask (issue #20). */
    val network: FlowTaskNetwork by lazy { FlowTaskNetwork(tokenProvider = tokenProvider) }

    /** Repositório de autenticação ligado aos ecrãs de login, registo e saída (Fase 2). */
    val authRepository: AuthRepository by lazy {
        AuthRepository(
            authApi = network.authApi,
            sessionStore = sessionStore,
            tokenProvider = tokenProvider,
            json = network.json,
            clearLocalCache = { database.clearCache() },
        )
    }

    /** Instância única da cache local Room (ADR-0008), criada apenas quando é acedida. */
    val database: FlowTaskDatabase by lazy {
        FlowTaskDatabase.build(applicationContext)
    }

    /** Repositório online-primeiro de boards Kanban (Fase 3, issue #25). */
    val boardRepository: BoardRepository by lazy {
        BoardRepository(
            boardApi = network.boardApi,
            boardDao = database.boardDao(),
            json = network.json,
        )
    }

    /** Repositório online-primeiro de tarefas (Fase 3, issue #25). */
    val taskRepository: TaskRepository by lazy {
        TaskRepository(
            taskApi = network.taskApi,
            taskDao = database.taskDao(),
            json = network.json,
        )
    }

    /** Repositório online-primeiro de eventos do calendário (Fase 4, issue #30). */
    val eventRepository: EventRepository by lazy {
        EventRepository(
            eventApi = network.eventApi,
            eventDao = database.eventDao(),
            json = network.json,
        )
    }

    /** Repositório de envio e transcrição de comandos de voz (Fase 5, issue #38). */
    val voiceRepository: VoiceRepository by lazy {
        VoiceRepository(
            voiceApi = network.voiceApi,
            json = network.json,
        )
    }
}
