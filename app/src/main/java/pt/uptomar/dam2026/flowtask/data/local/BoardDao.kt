package pt.uptomar.dam2026.flowtask.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Projeção de leitura de um board acompanhado do número de tarefas em cache (issues #25 e #26). */
data class BoardWithTaskCount(
    @Embedded val board: BoardEntity,
    @ColumnInfo(name = "task_count") val taskCount: Int,
)

/**
 * Acesso à cache local de boards Kanban (ADR-0008).
 *
 * Os ecrãs observam sempre os fluxos [Flow] devolvidos por este DAO; as atualizações vindas da API
 * usam [upsert], [upsertAll] ou [replaceAll].
 */
@Dao
interface BoardDao {

    @Query("SELECT * FROM boards ORDER BY created_at ASC, id ASC")
    fun observeAll(): Flow<List<BoardEntity>>

    @Query(
        """
        SELECT boards.*, COUNT(tasks.id) AS task_count
        FROM boards
        LEFT JOIN tasks ON tasks.board_id = boards.id
        GROUP BY boards.id
        ORDER BY boards.created_at ASC, boards.id ASC
        """,
    )
    fun observeAllWithTaskCounts(): Flow<List<BoardWithTaskCount>>

    @Query("SELECT * FROM boards WHERE id = :id")
    fun observeById(id: Long): Flow<BoardEntity?>

    @Upsert
    suspend fun upsert(board: BoardEntity)

    @Upsert
    suspend fun upsertAll(boards: List<BoardEntity>)

    @Query("DELETE FROM boards WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM boards WHERE id NOT IN (:keepIds)")
    suspend fun deleteNotIn(keepIds: List<Long>)

    @Query("DELETE FROM boards")
    suspend fun deleteAll()

    /**
     * Sincroniza a lista completa de boards vinda do backend sem apagar as tarefas em cache dos
     * boards que continuam a existir (evitando acionar `ON DELETE CASCADE` desnecessariamente).
     */
    @Transaction
    suspend fun replaceAll(boards: List<BoardEntity>) {
        if (boards.isEmpty()) {
            deleteAll()
        } else {
            deleteNotIn(boards.map { it.id })
            upsertAll(boards)
        }
    }
}
