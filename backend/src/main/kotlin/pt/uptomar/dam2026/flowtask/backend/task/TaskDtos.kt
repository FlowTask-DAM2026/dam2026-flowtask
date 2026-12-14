package pt.uptomar.dam2026.flowtask.backend.task

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant
import java.time.LocalDate

// DTOs da API de tarefas, separados da entidade [Task]. A API de tarefas (issue 1.5) acrescenta
// as regras que dependem do pedido, como a data limite não poder estar no passado ao criar.

/** Corpo do pedido para criar ou editar uma tarefa. */
data class TaskRequest(
    @NotBlank(message = "O título é obrigatório.")
    @Size(max = 100, message = "O título tem no máximo 100 caracteres.")
    val titulo: String? = null,

    @Size(max = 1000, message = "A descrição tem no máximo 1000 caracteres.")
    val descricao: String? = null,

    /** Média por omissão. */
    val prioridade: Priority? = null,

    /** A fazer por omissão. */
    val coluna: KanbanColumn? = null,

    val dataLimite: LocalDate? = null,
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
