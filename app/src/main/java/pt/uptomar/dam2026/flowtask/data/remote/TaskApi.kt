package pt.uptomar.dam2026.flowtask.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// DTOs e interface Retrofit para tarefas (`/api/boards/{boardId}/tasks` e `/api/tasks/**`, issues #11 e #20).

@Serializable
enum class RemotePriority {
    BAIXA,
    MEDIA,
    ALTA,
}

@Serializable
enum class RemoteKanbanColumn {
    A_FAZER,
    EM_CURSO,
    CONCLUIDO,
}

@Serializable
data class TaskRequestDto(
    val titulo: String,
    val descricao: String? = null,
    val prioridade: RemotePriority? = null,
    val coluna: RemoteKanbanColumn? = null,
    val dataLimite: String? = null,
)

@Serializable
data class TaskColumnRequestDto(
    val coluna: RemoteKanbanColumn,
)

@Serializable
data class TaskResponseDto(
    val id: Long,
    val boardId: Long,
    val titulo: String,
    val descricao: String? = null,
    val prioridade: RemotePriority,
    val coluna: RemoteKanbanColumn,
    val dataLimite: String? = null,
    val criadoEm: String,
    val atualizadoEm: String,
)

interface TaskApi {

    @GET("api/boards/{boardId}/tasks")
    suspend fun listTasks(@Path("boardId") boardId: Long): List<TaskResponseDto>

    @POST("api/boards/{boardId}/tasks")
    suspend fun createTask(
        @Path("boardId") boardId: Long,
        @Body request: TaskRequestDto,
    ): TaskResponseDto

    @GET("api/tasks/{id}")
    suspend fun getTask(@Path("id") id: Long): TaskResponseDto

    @PUT("api/tasks/{id}")
    suspend fun updateTask(
        @Path("id") id: Long,
        @Body request: TaskRequestDto,
    ): TaskResponseDto

    @PATCH("api/tasks/{id}/coluna")
    suspend fun moveTask(
        @Path("id") id: Long,
        @Body request: TaskColumnRequestDto,
    ): TaskResponseDto

    @DELETE("api/tasks/{id}")
    suspend fun deleteTask(@Path("id") id: Long): Response<Unit>
}
