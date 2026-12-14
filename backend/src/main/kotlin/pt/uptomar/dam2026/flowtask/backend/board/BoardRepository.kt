package pt.uptomar.dam2026.flowtask.backend.board

import org.springframework.data.jpa.repository.JpaRepository

/**
 * Acesso aos boards. Todas as consultas recebem o id do dono, para nunca devolver boards de
 * outro utilizador; um board de outro utilizador é tratado como inexistente.
 *
 * As consultas são derivadas do nome do método pelo Spring Data (`OwnerId` → `owner.id`).
 */
interface BoardRepository : JpaRepository<Board, Long> {

    /** Boards do utilizador, pela ordem em que foram criados ("Pessoal" fica em primeiro). */
    fun findAllByOwnerIdOrderByCreatedAtAscIdAsc(ownerId: Long): List<Board>

    /** O board com este id, se pertencer ao utilizador; `null` se não existir ou for de outro. */
    fun findByIdAndOwnerId(id: Long, ownerId: Long): Board?

    /** Se o utilizador já tem um board com este nome, sem distinguir maiúsculas. */
    fun existsByOwnerIdAndNameIgnoreCase(ownerId: Long, name: String): Boolean

    /** Como [existsByOwnerIdAndNameIgnoreCase], ignorando o board [id] (para renomear). */
    fun existsByOwnerIdAndNameIgnoreCaseAndIdNot(ownerId: Long, name: String, id: Long): Boolean
}
