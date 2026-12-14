package pt.uptomar.dam2026.flowtask.data.local

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Conversores do Room para tipos de data/hora (`java.time`) e enums do domínio (ADR-0008, ADR-0010).
 *
 * As datas e horas são guardadas em formato textual ISO-8601 (`AAAA-MM-DD`, `HH:MM:SS`, UTC), o que
 * permite ordenação lexicográfica e comparações `BETWEEN` diretamente no SQLite para datas e horas.
 */
class FlowTaskConverters {

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun fromLocalTime(value: LocalTime?): String? = value?.toString()

    @TypeConverter
    fun toLocalTime(value: String?): LocalTime? = value?.let(LocalTime::parse)

    @TypeConverter
    fun fromInstant(value: Instant?): String? = value?.toString()

    @TypeConverter
    fun toInstant(value: String?): Instant? = value?.let(Instant::parse)

    @TypeConverter
    fun fromPriority(value: Priority?): String? = value?.name

    @TypeConverter
    fun toPriority(value: String?): Priority? = value?.let(Priority::valueOf)

    @TypeConverter
    fun fromKanbanColumn(value: KanbanColumn?): String? = value?.name

    @TypeConverter
    fun toKanbanColumn(value: String?): KanbanColumn? = value?.let(KanbanColumn::valueOf)
}
