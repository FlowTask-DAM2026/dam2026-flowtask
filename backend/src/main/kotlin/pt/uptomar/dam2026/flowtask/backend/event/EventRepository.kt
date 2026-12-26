package pt.uptomar.dam2026.flowtask.backend.event

import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository

/**
 * Acesso aos eventos. Todas as consultas recebem o id do dono; um evento de outro utilizador é
 * tratado como inexistente.
 */
interface EventRepository : JpaRepository<Event, Long> {

    /** Eventos do utilizador entre duas datas (inclusive), por data e hora de início. */
    fun findAllByOwnerIdAndDateBetweenOrderByDateAscStartTimeAsc(
        ownerId: Long,
        from: LocalDate,
        to: LocalDate,
    ): List<Event>

    /** O evento com este id, se pertencer ao utilizador; `null` caso contrário. */
    fun findByIdAndOwnerId(id: Long, ownerId: Long): Event?
}
