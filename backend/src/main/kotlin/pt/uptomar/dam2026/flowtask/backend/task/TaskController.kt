package pt.uptomar.dam2026.flowtask.backend.task

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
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
 * API REST das tarefas do utilizador autenticado. Listar e criar faz-se dentro de um board; o
 * resto só precisa do id da tarefa.
 *
 * | Pedido | Resposta |
 * |---|---|
 * | `GET /api/boards/{boardId}/tasks` | 200, as tarefas do board; 404 se o board não existir ou for de outro utilizador |
 * | `POST /api/boards/{boardId}/tasks` | 201, a tarefa criada; 400 se os dados forem inválidos; 404 |
 * | `GET /api/tasks/{id}` | 200, a tarefa; 404 se não existir ou for de outro utilizador |
 * | `PUT /api/tasks/{id}` | 200, a tarefa alterada; 400 ou 404 |
 * | `PATCH /api/tasks/{id}/coluna` | 200, a tarefa na coluna nova; 400 ou 404 |
 * | `DELETE /api/tasks/{id}` | 204; 404 |
 *
 * Os erros seguem o formato único do `ApiExceptionHandler`.
 */
@RestController
@RequestMapping("/api")
class TaskController(private val taskService: TaskService) {

    @GetMapping("/boards/{boardId}/tasks")
    fun list(authentication: Authentication, @PathVariable boardId: Long): List<TaskResponse> =
        taskService.list(authentication.userId(), boardId)

    @PostMapping("/boards/{boardId}/tasks")
    fun create(
        authentication: Authentication,
        @PathVariable boardId: Long,
        @Valid @RequestBody request: TaskRequest,
    ): ResponseEntity<TaskResponse> {
        val task = taskService.create(authentication.userId(), boardId, request)
        // A tarefa criada lê-se em /api/tasks/{id}, e não por baixo do endereço deste pedido.
        val location = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/tasks/{id}").buildAndExpand(task.id).toUri()
        return ResponseEntity.created(location).body(task)
    }

    @GetMapping("/tasks/{id}")
    fun get(authentication: Authentication, @PathVariable id: Long): TaskResponse =
        taskService.get(authentication.userId(), id)

    @PutMapping("/tasks/{id}")
    fun update(
        authentication: Authentication,
        @PathVariable id: Long,
        @Valid @RequestBody request: TaskRequest,
    ): TaskResponse = taskService.update(authentication.userId(), id, request)

    @PatchMapping("/tasks/{id}/coluna")
    fun move(
        authentication: Authentication,
        @PathVariable id: Long,
        @Valid @RequestBody request: TaskColumnRequest,
    ): TaskResponse = taskService.move(authentication.userId(), id, request)

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(authentication: Authentication, @PathVariable id: Long) {
        taskService.delete(authentication.userId(), id)
    }
}
