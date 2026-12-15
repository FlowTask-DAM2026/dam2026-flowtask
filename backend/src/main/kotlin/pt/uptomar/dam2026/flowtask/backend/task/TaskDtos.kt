package pt.uptomar.dam2026.flowtask.backend.task

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.time.LocalDate

// DTOs da API de tarefas, separados da entidade [Task]. A regra que só vale ao criar (a data
// limite não pode estar no passado) está no [TaskService].

/** Corpo de `POST /api/boards/{boardId}/tasks` e `PUT /api/tasks/{id}`. */
data class TaskRequest(
    @NotBlank(message = "O título é obrigatório.")
    @Size(max = 100, message = "O título tem no máximo 100 caracteres.")
    val titulo: String? = null,

    @Size(max = 1000, message = "A descrição tem no máximo 1000 caracteres.")
    val descricao: String? = null,

    /** Ao criar, Média por omissão; ao editar, sem valor mantém a prioridade atual. */
    val prioridade: Priority? = null,

    /** Ao criar, A fazer por omissão; ao editar, sem valor mantém a coluna atual. */
    val coluna: KanbanColumn? = null,

    val dataLimite: LocalDate? = null,
)

/** Corpo de `PATCH /api/tasks/{id}/coluna`. */
data class TaskColumnRequest(
    @NotNull(message = "A coluna é obrigatória.")
    val coluna: KanbanColumn? = null,
)

/** Uma tarefa, tal como a API a devolve. */
data class TaskResponse(
    val id: Long,
    val boardId: Long,
    val titulo: String,
    val descricao: String?,
    val prioridade: Priority,
    val coluna: KanbanColumn,
    val dataLimite: LocalDate?,
    val criadoEm: Instant,
    val atualizadoEm: Instant,
)

/** Converte uma tarefa já gravada na resposta da API. */
fun Task.toResponse() = TaskResponse(
    id = id!!,
    boardId = board.id!!,
    titulo = title,
    descricao = description,
    prioridade = priority,
    coluna = kanbanColumn,
    dataLimite = dueDate,
    criadoEm = createdAt!!,
    atualizadoEm = updatedAt!!,
)
