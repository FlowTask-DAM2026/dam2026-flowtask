package pt.uptomar.dam2026.flowtask.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/**
 * Acesso à cache local de eventos do calendário (ADR-0008).
 *
 * Como `LocalDate` e `LocalTime` são guardados em ISO-8601 (`AAAA-MM-DD` e `HH:MM...`) — sempre
 * com zeros à esquerda na saída de `LocalTime.toString()` para horas e minutos —, as comparações
 * `BETWEEN` e `ORDER BY` em SQLite seguem a ordem cronológica.
 */
@Dao
interface EventDao {

    @Query(
        """
        SELECT * FROM events
        WHERE event_date BETWEEN :from AND :to
        ORDER BY event_date ASC, start_time ASC, id ASC
        """,
    )
    fun observeInRange(from: LocalDate, to: LocalDate): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE event_date = :date ORDER BY start_time ASC, id ASC")
    fun observeByDate(date: LocalDate): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :id")
    fun observeById(id: Long): Flow<EventEntity?>

    @Upsert
    suspend fun upsert(event: EventEntity)

    @Upsert
    suspend fun upsertAll(events: List<EventEntity>)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        """
        DELETE FROM events
        WHERE event_date BETWEEN :from AND :to AND id NOT IN (:keepIds)
        """,
    )
    suspend fun deleteInRangeNotIn(from: LocalDate, to: LocalDate, keepIds: List<Long>)

    @Query("DELETE FROM events WHERE event_date BETWEEN :from AND :to")
    suspend fun deleteInRange(from: LocalDate, to: LocalDate)

    @Query("DELETE FROM events")
    suspend fun deleteAll()

    /** Substitui os eventos em cache num intervalo de datas pela resposta atual do backend. */
    @Transaction
    suspend fun replaceInRange(from: LocalDate, to: LocalDate, events: List<EventEntity>) {
        if (events.isEmpty()) {
            deleteInRange(from, to)
        } else {
            deleteInRangeNotIn(from, to, events.map { it.id })
            upsertAll(events)
        }
    }
}
