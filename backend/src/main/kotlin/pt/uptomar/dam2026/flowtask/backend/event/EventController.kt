package pt.uptomar.dam2026.flowtask.backend.event

import jakarta.validation.Valid
import java.time.LocalDate
import org.springframework.format.annotation.DateTimeFormat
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
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.support.ServletUriComponentsBuilder
import pt.uptomar.dam2026.flowtask.backend.auth.userId

/**
 * API REST dos eventos do calendário do utilizador autenticado.
 *
 * | Pedido | Resposta |
 * |---|---|
 * | `GET /api/events?de=AAAA-MM-DD&ate=AAAA-MM-DD` | 200, os eventos entre as duas datas (inclusive); 400 se as datas faltarem ou forem inválidas |
 * | `POST /api/events` | 201, o evento criado; 400 se os dados forem inválidos |
 * | `GET /api/events/{id}` | 200, o evento; 404 se não existir ou for de outro utilizador |
 * | `PUT /api/events/{id}` | 200, o evento alterado; 400 ou 404 |
 * | `DELETE /api/events/{id}` | 204; 404 |
 *
 * Os erros seguem o formato único do `ApiExceptionHandler`.
 */
@RestController
@RequestMapping("/api/events")
class EventController(private val eventService: EventService) {

    // Os nomes dos parâmetros são os do endereço (?de=...&ate=...), como os do JSON.
    @GetMapping
    fun list(
        authentication: Authentication,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) de: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) ate: LocalDate,
    ): List<EventResponse> = eventService.list(authentication.userId(), from = de, to = ate)

    @PostMapping
    fun create(
        authentication: Authentication,
        @Valid @RequestBody request: EventRequest,
    ): ResponseEntity<EventResponse> {
        val event = eventService.create(authentication.userId(), request)
        // 201 Created com o endereço do evento novo no cabeçalho Location.
        val location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(event.id).toUri()
        return ResponseEntity.created(location).body(event)
    }

    @GetMapping("/{id}")
    fun get(authentication: Authentication, @PathVariable id: Long): EventResponse =
        eventService.get(authentication.userId(), id)

    @PutMapping("/{id}")
    fun update(
        authentication: Authentication,
        @PathVariable id: Long,
        @Valid @RequestBody request: EventRequest,
    ): EventResponse = eventService.update(authentication.userId(), id, request)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(authentication: Authentication, @PathVariable id: Long) {
        eventService.delete(authentication.userId(), id)
    }
}
