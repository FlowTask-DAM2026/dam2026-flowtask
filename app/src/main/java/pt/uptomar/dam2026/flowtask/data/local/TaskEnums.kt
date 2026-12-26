package pt.uptomar.dam2026.flowtask.data.local

import kotlinx.serialization.Serializable

/**
 * Prioridade de uma tarefa (ADR-0010).
 *
 * Os nomes coincidem com os valores guardados na base de dados e trocados em JSON com o backend.
 */
@Serializable
enum class Priority {
    BAIXA,
    MEDIA,
    ALTA,
}

/**
 * As três colunas fixas de um board Kanban (ADR-0010).
 *
 * Os nomes coincidem com os valores guardados na base de dados e trocados em JSON com o backend.
 */
@Serializable
enum class KanbanColumn {
    A_FAZER,
    EM_CURSO,
    CONCLUIDO,
}
