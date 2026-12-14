package pt.uptomar.dam2026.flowtask.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * Cache local de um board Kanban do utilizador autenticado (ADR-0008, ADR-0010).
 *
 * O [id] é atribuído pelo backend (fonte de verdade), sem geração local de identificadores.
 */
@Entity(tableName = "boards")
data class BoardEntity(
    @PrimaryKey
    val id: Long,
    val name: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
