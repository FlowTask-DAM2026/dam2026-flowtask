package pt.uptomar.dam2026.flowtask.data.repository

import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json
import pt.uptomar.dam2026.flowtask.data.local.KanbanColumn
import pt.uptomar.dam2026.flowtask.data.local.Priority
import pt.uptomar.dam2026.flowtask.data.local.TaskDao
import pt.uptomar.dam2026.flowtask.data.local.TaskEntity
import pt.uptomar.dam2026.flowtask.data.remote.FlowTaskNetwork
import pt.uptomar.dam2026.flowtask.data.remote.RemoteKanbanColumn
import pt.uptomar.dam2026.flowtask.data.remote.RemotePriority
import pt.uptomar.dam2026.flowtask.data.remote.TaskApi
import pt.uptomar.dam2026.flowtask.data.remote.TaskColumnRequestDto
import pt.uptomar.dam2026.flowtask.data.remote.TaskRequestDto
import pt.uptomar.dam2026.flowtask.data.remote.TaskResponseDto
import pt.uptomar.dam2026.flowtask.data.remote.requireSuccess

/**
 * Contrato de acesso às tarefas consumido pelos ViewModels (ADR-0008, ADR-0013, issue #25).
 */
interface TaskGateway {
    fun observeTasks(boardId: Long): Flow<List<TaskEntity>>

    fun observeTask(taskId: Long): Flow<TaskEntity?>

    suspend fun refreshTasks(boardId: Long): RepositoryResult<List<TaskEntity>>

    suspend fun createTask(
        boardId: Long,
        title: String,
        description: String? = null,
        priority: Priority = Priority.MEDIA,
        column: KanbanColumn = KanbanColumn.A_FAZER,
        dueDate: LocalDate? = null,
    ): RepositoryResult<TaskEntity>

    suspend fun updateTask(
        taskId: Long,
        title: String,
        description: String? = null,
        priority: Priority = Priority.MEDIA,
        column: KanbanColumn = KanbanColumn.A_FAZER,
        dueDate: LocalDate? = null,
    ): RepositoryResult<TaskEntity>

    suspend fun moveTask(taskId: Long, column: KanbanColumn): RepositoryResult<TaskEntity>

    suspend fun deleteTask(taskId: Long): RepositoryResult<Unit>
}

/**
 * Repositório de tarefas segundo a abordagem **online primeiro** com cache Room (ADR-0008,
 * issue #25):
 * - A UI observa sempre o [TaskDao]; [refreshTasks] carrega as tarefas do board a partir do
 *   backend e sincroniza a cache local.
 * - Criar, editar, mover coluna e apagar vão sempre ao backend primeiro e só depois atualizam o
 *   Room; sem rede, devolvem erro em português sem apagar os dados já em cache.
 */
class TaskRepository(
    private val taskApi: TaskApi,
    private val taskDao: TaskDao,
    private val json: Json = FlowTaskNetwork.defaultJson,
) : TaskGateway {

    override fun observeTasks(boardId: Long): Flow<List<TaskEntity>> =
        taskDao.observeByBoardId(boardId)

    override fun observeTask(taskId: Long): Flow<TaskEntity?> = taskDao.observeById(taskId)

    override suspend fun refreshTasks(boardId: Long): RepositoryResult<List<TaskEntity>> =
        runRepositoryCall(json) {
            val entities = taskApi.listTasks(boardId).map { it.toEntity() }
            taskDao.replaceForBoard(boardId, entities)
            entities
        }

    override suspend fun createTask(
        boardId: Long,
        title: String,
        description: String?,
        priority: Priority,
        column: KanbanColumn,
        dueDate: LocalDate?,
    ): RepositoryResult<TaskEntity> = runRepositoryCall(json) {
        val request = TaskRequestDto(
            titulo = title.trim(),
            descricao = description?.trim()?.takeIf { it.isNotEmpty() },
            prioridade = priority.toRemote(),
            coluna = column.toRemote(),
            dataLimite = dueDate?.toString(),
        )
        val created = taskApi.createTask(boardId, request).toEntity()
        taskDao.upsert(created)
        created
    }

    override suspend fun updateTask(
        taskId: Long,
        title: String,
        description: String?,
        priority: Priority,
        column: KanbanColumn,
        dueDate: LocalDate?,
    ): RepositoryResult<TaskEntity> = runRepositoryCall(json) {
        val request = TaskRequestDto(
            titulo = title.trim(),
            descricao = description?.trim()?.takeIf { it.isNotEmpty() },
            prioridade = priority.toRemote(),
            coluna = column.toRemote(),
            dataLimite = dueDate?.toString(),
        )
        val updated = taskApi.updateTask(taskId, request).toEntity()
        taskDao.upsert(updated)
        updated
    }

    override suspend fun moveTask(taskId: Long, column: KanbanColumn): RepositoryResult<TaskEntity> =
        runRepositoryCall(json) {
            val moved = taskApi.moveTask(taskId, TaskColumnRequestDto(coluna = column.toRemote())).toEntity()
            taskDao.upsert(moved)
            moved
        }

    override suspend fun deleteTask(taskId: Long): RepositoryResult<Unit> =
        runRepositoryCall(json) {
            taskApi.deleteTask(taskId).requireSuccess(json)
            taskDao.deleteById(taskId)
        }
}

/** Implementação provisória sem rede usada em pré-visualizações e testes de navegação. */
object EmptyTaskGateway : TaskGateway {
    override fun observeTasks(boardId: Long): Flow<List<TaskEntity>> = flowOf(emptyList())
    override fun observeTask(taskId: Long): Flow<TaskEntity?> = flowOf(null)
    override suspend fun refreshTasks(boardId: Long): RepositoryResult<List<TaskEntity>> =
        RepositoryResult.Success(emptyList())
    override suspend fun createTask(
        boardId: Long,
        title: String,
        description: String?,
        priority: Priority,
        column: KanbanColumn,
        dueDate: LocalDate?,
    ): RepositoryResult<TaskEntity> = RepositoryResult.Error("Sem ligação ao servidor.")
    override suspend fun updateTask(
        taskId: Long,
        title: String,
        description: String?,
        priority: Priority,
        column: KanbanColumn,
        dueDate: LocalDate?,
    ): RepositoryResult<TaskEntity> = RepositoryResult.Error("Sem ligação ao servidor.")
    override suspend fun moveTask(taskId: Long, column: KanbanColumn): RepositoryResult<TaskEntity> =
        RepositoryResult.Error("Sem ligação ao servidor.")
    override suspend fun deleteTask(taskId: Long): RepositoryResult<Unit> =
        RepositoryResult.Error("Sem ligação ao servidor.")
}

internal fun TaskResponseDto.toEntity(): TaskEntity = TaskEntity(
    id = id,
    boardId = boardId,
    title = titulo,
    description = descricao,
    priority = prioridade.toLocal(),
    kanbanColumn = coluna.toLocal(),
    dueDate = dataLimite?.let(LocalDate::parse),
    createdAt = Instant.parse(criadoEm),
    updatedAt = Instant.parse(atualizadoEm),
)

internal fun Priority.toRemote(): RemotePriority = when (this) {
    Priority.BAIXA -> RemotePriority.BAIXA
    Priority.MEDIA -> RemotePriority.MEDIA
    Priority.ALTA -> RemotePriority.ALTA
}

internal fun RemotePriority.toLocal(): Priority = when (this) {
    RemotePriority.BAIXA -> Priority.BAIXA
    RemotePriority.MEDIA -> Priority.MEDIA
    RemotePriority.ALTA -> Priority.ALTA
}

internal fun KanbanColumn.toRemote(): RemoteKanbanColumn = when (this) {
    KanbanColumn.A_FAZER -> RemoteKanbanColumn.A_FAZER
    KanbanColumn.EM_CURSO -> RemoteKanbanColumn.EM_CURSO
    KanbanColumn.CONCLUIDO -> RemoteKanbanColumn.CONCLUIDO
}

internal fun RemoteKanbanColumn.toLocal(): KanbanColumn = when (this) {
    RemoteKanbanColumn.A_FAZER -> KanbanColumn.A_FAZER
    RemoteKanbanColumn.EM_CURSO -> KanbanColumn.EM_CURSO
    RemoteKanbanColumn.CONCLUIDO -> KanbanColumn.CONCLUIDO
}
