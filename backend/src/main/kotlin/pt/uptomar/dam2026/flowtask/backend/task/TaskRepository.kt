package pt.uptomar.dam2026.flowtask.backend.task

import org.springframework.data.jpa.repository.JpaRepository

/**
 * Acesso às tarefas. Uma tarefa pertence ao dono do seu board, por isso as consultas filtram
 * por `board.owner.id`; uma tarefa de outro utilizador é tratada como inexistente.
 */
interface TaskRepository : JpaRepository<Task, Long> {

    /** Tarefas de um board do utilizador, pela ordem de criação. Vazio se o board for de outro. */
    fun findAllByBoardIdAndBoardOwnerIdOrderByCreatedAtAscIdAsc(boardId: Long, ownerId: Long): List<Task>

    /** A tarefa com este id, se estiver num board do utilizador; `null` caso contrário. */
    fun findByIdAndBoardOwnerId(id: Long, ownerId: Long): Task?
}
