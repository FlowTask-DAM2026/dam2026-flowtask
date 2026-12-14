package pt.uptomar.dam2026.flowtask.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate

/**
 * Cache local de uma tarefa associada a um [BoardEntity] (ADR-0008, ADR-0010).
 *
 * Apagar o board da cache apaga automaticamente as suas tarefas (`ON DELETE CASCADE`), espelhando
 * a regra de integridade do backend.
 */
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = BoardEntity::class,
            parentColumns = ["id"],
            childColumns = ["board_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["board_id"])],
)
data class TaskEntity(
    @PrimaryKey
    val id: Long,
    @ColumnInfo(name = "board_id")
    val boardId: Long,
    val title: String,
    val description: String? = null,
    val priority: Priority = Priority.MEDIA,
    @ColumnInfo(name = "kanban_column")
    val kanbanColumn: KanbanColumn = KanbanColumn.A_FAZER,
    @ColumnInfo(name = "due_date")
    val dueDate: LocalDate? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
