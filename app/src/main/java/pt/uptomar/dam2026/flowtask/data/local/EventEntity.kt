package pt.uptomar.dam2026.flowtask.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Cache local de um evento do calendário único do utilizador autenticado (ADR-0008, ADR-0010).
 */
@Entity(
    tableName = "events",
    indices = [Index(value = ["event_date"])],
)
data class EventEntity(
    @PrimaryKey
    val id: Long,
    val title: String,
    @ColumnInfo(name = "event_date")
    val date: LocalDate,
    @ColumnInfo(name = "start_time")
    val startTime: LocalTime,
    @ColumnInfo(name = "end_time")
    val endTime: LocalTime,
    val location: String? = null,
    val description: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
