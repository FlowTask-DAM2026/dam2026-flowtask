package pt.uptomar.dam2026.flowtask.backend.board

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.support.ServletUriComponentsBuilder
import pt.uptomar.dam2026.flowtask.backend.auth.userId

/**
 * API REST dos boards do utilizador autenticado.
 *
 * | Pedido | Resposta |
 * |---|---|
 * | `GET /api/boards` | 200, lista de boards |
 * | `POST /api/boards` | 201, o board criado; 400 se o nome for inválido; 409 se for repetido |
 * | `GET /api/boards/{id}` | 200, o board; 404 se não existir ou for de outro utilizador |
 * | `PUT /api/boards/{id}` | 200, o board renomeado; 400, 404 ou 409 |
 * | `DELETE /api/boards/{id}` | 204; apaga também as tarefas do board; 404 |
 *
 * Os erros seguem o formato único do `ApiExceptionHandler`.
 */
@RestController
@RequestMapping("/api/boards")
class BoardController(private val boardService: BoardService) {

    @GetMapping
    fun list(authentication: Authentication): List<BoardResponse> =
        boardService.list(authentication.userId())

    @PostMapping
    fun create(
        authentication: Authentication,
        @Valid @RequestBody request: BoardRequest,
    ): ResponseEntity<BoardResponse> {
        val board = boardService.create(authentication.userId(), request)
        // 201 Created com o endereço do board novo no cabeçalho Location.
        val location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(board.id).toUri()
        return ResponseEntity.created(location).body(board)
    }

    @GetMapping("/{id}")
    fun get(authentication: Authentication, @PathVariable id: Long): BoardResponse =
        boardService.get(authentication.userId(), id)

    @PutMapping("/{id}")
    fun rename(
        authentication: Authentication,
        @PathVariable id: Long,
        @Valid @RequestBody request: BoardRequest,
    ): BoardResponse = boardService.rename(authentication.userId(), id, request)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(authentication: Authentication, @PathVariable id: Long) {
        boardService.delete(authentication.userId(), id)
    }
}
