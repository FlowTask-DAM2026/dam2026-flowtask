package pt.uptomar.dam2026.flowtask.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Acesso à cache local de tarefas de cada board Kanban (ADR-0008).
 */
@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks WHERE board_id = :boardId ORDER BY created_at ASC, id ASC")
    fun observeByBoardId(boardId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observeById(id: Long): Flow<TaskEntity?>

    @Upsert
    suspend fun upsert(task: TaskEntity)

    @Upsert
    suspend fun upsertAll(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM tasks WHERE board_id = :boardId AND id NOT IN (:keepIds)")
    suspend fun deleteByBoardIdNotIn(boardId: Long, keepIds: List<Long>)

    @Query("DELETE FROM tasks WHERE board_id = :boardId")
    suspend fun deleteByBoardId(boardId: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()

    /** Substitui as tarefas em cache de um board pela lista atualizada vinda do backend. */
    @Transaction
    suspend fun replaceForBoard(boardId: Long, tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) {
            deleteByBoardId(boardId)
        } else {
            deleteByBoardIdNotIn(boardId, tasks.map { it.id })
            upsertAll(tasks)
        }
    }
}
