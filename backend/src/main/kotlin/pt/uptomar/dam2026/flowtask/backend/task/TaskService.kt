package pt.uptomar.dam2026.flowtask.backend.task

import java.time.Clock
import java.time.LocalDate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import pt.uptomar.dam2026.flowtask.backend.board.Board
import pt.uptomar.dam2026.flowtask.backend.board.BoardRepository
import pt.uptomar.dam2026.flowtask.backend.error.InvalidFieldException
import pt.uptomar.dam2026.flowtask.backend.error.NotFoundException

/**
 * Regras das tarefas (ADR-0010). Uma tarefa é do dono do seu board: cada método recebe o id do
 * utilizador autenticado, e um board ou uma tarefa de outro utilizador dá 404, como se não
 * existisse.
 */
@Service
@Transactional
class TaskService(
    private val tasks: TaskRepository,
    private val boards: BoardRepository,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun list(ownerId: Long, boardId: Long): List<TaskResponse> {
        // Sem isto, um board de outro utilizador daria uma lista vazia em vez de 404.
        findOwnedBoard(ownerId, boardId)
        return tasks.findAllByBoardIdAndBoardOwnerIdOrderByCreatedAtAscIdAsc(boardId, ownerId).map { it.toResponse() }
    }

    @Transactional(readOnly = true)
    fun get(ownerId: Long, id: Long): TaskResponse = findOwned(ownerId, id).toResponse()

    fun create(ownerId: Long, boardId: Long, request: TaskRequest): TaskResponse {
        val board = findOwnedBoard(ownerId, boardId)
        if (request.dataLimite?.isBefore(LocalDate.now(clock)) == true) {
            throw InvalidFieldException("dataLimite", "A data limite não pode estar no passado.")
        }
        val task = Task(
            board = board,
            title = titleOf(request),
            description = descriptionOf(request),
            priority = request.prioridade ?: Priority.MEDIA,
            kanbanColumn = request.coluna ?: KanbanColumn.A_FAZER,
            dueDate = request.dataLimite,
        )
        return tasks.save(task).toResponse()
    }

    /**
     * Substitui os dados da tarefa. A data limite pode estar no passado, para se poder editar uma
     * tarefa já atrasada. Sem prioridade ou coluna no pedido ficam as atuais, para uma edição do
     * título não devolver a tarefa a "A fazer".
     */
    fun update(ownerId: Long, id: Long, request: TaskRequest): TaskResponse {
        val task = findOwned(ownerId, id)
        task.title = titleOf(request)
        task.description = descriptionOf(request)
        task.dueDate = request.dataLimite
        request.prioridade?.let { task.priority = it }
        request.coluna?.let { task.kanbanColumn = it }
        // saveAndFlush grava já, para a resposta levar a data de atualização nova.
        return tasks.saveAndFlush(task).toResponse()
    }

    /** Move a tarefa para outra coluna do Kanban, sem tocar nos outros dados. */
    fun move(ownerId: Long, id: Long, request: TaskColumnRequest): TaskResponse {
        val task = findOwned(ownerId, id)
        task.kanbanColumn = request.coluna!! // o @Valid do controlador já garantiu que existe
        return tasks.saveAndFlush(task).toResponse()
    }

    fun delete(ownerId: Long, id: Long) {
        tasks.delete(findOwned(ownerId, id))
    }

    private fun findOwned(ownerId: Long, id: Long): Task =
        tasks.findByIdAndBoardOwnerId(id, ownerId) ?: throw NotFoundException("Tarefa não encontrada.")

    private fun findOwnedBoard(ownerId: Long, boardId: Long): Board =
        boards.findByIdAndOwnerId(boardId, ownerId) ?: throw NotFoundException("Board não encontrado.")

    /** O título sem espaços nas pontas. O @Valid do controlador já garantiu que não é vazio. */
    private fun titleOf(request: TaskRequest): String = request.titulo!!.trim()

    /** A descrição sem espaços nas pontas; uma descrição vazia é guardada como inexistente. */
    private fun descriptionOf(request: TaskRequest): String? = request.descricao?.trim()?.ifEmpty { null }
}
