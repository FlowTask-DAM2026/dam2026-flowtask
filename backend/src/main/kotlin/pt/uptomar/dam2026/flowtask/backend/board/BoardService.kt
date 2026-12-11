package pt.uptomar.dam2026.flowtask.backend.board

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import pt.uptomar.dam2026.flowtask.backend.error.ConflictException
import pt.uptomar.dam2026.flowtask.backend.error.NotFoundException
import pt.uptomar.dam2026.flowtask.backend.user.UserRepository

/**
 * Regras dos boards (ADR-0010). Cada método recebe o id do utilizador autenticado e só trabalha
 * com os boards dele: um board de outro utilizador dá 404, como se não existisse.
 */
@Service
@Transactional
class BoardService(
    private val boards: BoardRepository,
    private val users: UserRepository,
) {

    @Transactional(readOnly = true)
    fun list(ownerId: Long): List<BoardResponse> =
        boards.findAllByOwnerIdOrderByCreatedAtAscIdAsc(ownerId).map { it.toResponse() }

    @Transactional(readOnly = true)
    fun get(ownerId: Long, id: Long): BoardResponse = findOwned(ownerId, id).toResponse()

    fun create(ownerId: Long, request: BoardRequest): BoardResponse {
        val name = nameOf(request)
        if (boards.existsByOwnerIdAndNameIgnoreCase(ownerId, name)) throw nameTaken()
        // getReferenceById não vai à base de dados: só é preciso o id do dono para a chave estrangeira.
        val board = Board(owner = users.getReferenceById(ownerId), name = name)
        return boards.save(board).toResponse()
    }

    fun rename(ownerId: Long, id: Long, request: BoardRequest): BoardResponse {
        val board = findOwned(ownerId, id)
        val name = nameOf(request)
        // O próprio board não conta, para se poder mudar só as maiúsculas ("escola" → "Escola").
        if (boards.existsByOwnerIdAndNameIgnoreCaseAndIdNot(ownerId, name, id)) throw nameTaken()
        board.name = name
        // saveAndFlush grava já, para a resposta levar a data de atualização nova.
        return boards.saveAndFlush(board).toResponse()
    }

    /** Apaga o board; as tarefas são apagadas pela base de dados (`on delete cascade`). */
    fun delete(ownerId: Long, id: Long) {
        boards.delete(findOwned(ownerId, id))
    }

    private fun findOwned(ownerId: Long, id: Long): Board =
        boards.findByIdAndOwnerId(id, ownerId) ?: throw NotFoundException("Board não encontrado.")

    /** O nome sem espaços nas pontas. O @Valid do controlador já garantiu que não é vazio. */
    private fun nameOf(request: BoardRequest): String = request.nome!!.trim()

    private fun nameTaken() = ConflictException("Já existe um board com este nome.")
}
