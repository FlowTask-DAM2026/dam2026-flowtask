package pt.uptomar.dam2026.flowtask.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.withTransaction

/**
 * Base de dados local Room que serve de cache de leitura para boards, tarefas e eventos (ADR-0008).
 *
 * A fonte de verdade é o backend: a UI observa os fluxos [kotlinx.coroutines.flow.Flow] dos DAOs e
 * os repositórios atualizam estas tabelas após cada resposta da API. No logout, [clearCache] apaga
 * todos os dados do utilizador anterior.
 */
@Database(
    entities = [
        BoardEntity::class,
        TaskEntity::class,
        EventEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(FlowTaskConverters::class)
abstract class FlowTaskDatabase : RoomDatabase() {

    abstract fun boardDao(): BoardDao

    abstract fun taskDao(): TaskDao

    abstract fun eventDao(): EventDao

    /** Apaga toda a cache local ao terminar a sessão (ADR-0008). */
    suspend fun clearCache() {
        withTransaction {
            taskDao().deleteAll()
            boardDao().deleteAll()
            eventDao().deleteAll()
        }
    }

    companion object {
        const val DATABASE_NAME = "flowtask.db"

        fun build(context: Context): FlowTaskDatabase = Room.databaseBuilder(
            context.applicationContext,
            FlowTaskDatabase::class.java,
            DATABASE_NAME,
        ).build()
    }
}
