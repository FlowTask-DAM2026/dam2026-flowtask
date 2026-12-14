package pt.uptomar.dam2026.flowtask.backend.error

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import pt.uptomar.dam2026.flowtask.backend.config.SecurityConfig

/**
 * Issue 1.3: todos os erros saem no formato único `{ codigo, mensagem, campos }`, em português.
 *
 * Usa só a camada web (@WebMvcTest), sem base de dados, com um controlador de teste que provoca
 * cada tipo de erro. Os pedidos levam um JWT simulado, porque a [SecurityConfig] exige
 * autenticação em tudo o que não é o health check.
 */
@WebMvcTest(controllers = [ApiExceptionHandlerTest.ErrorTestController::class])
@Import(SecurityConfig::class, ApiExceptionHandlerTest.ErrorTestController::class)
class ApiExceptionHandlerTest(@Autowired private val mockMvc: MockMvc) {

    /** Corpo de teste com as mesmas regras que os DTOs reais (nome obrigatório, até 50). */
    data class TestRequest(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 50, message = "O nome tem no máximo 50 caracteres.")
        val nome: String? = null,

        @Size(max = 1000, message = "A descrição tem no máximo 1000 caracteres.")
        val descricao: String? = null,
    )

    /** Controlador só para os testes: cada endereço provoca um erro diferente. */
    @RestController
    @RequestMapping("/test-errors")
    class ErrorTestController {
        @PostMapping("/validation")
        fun validation(@Valid @RequestBody request: TestRequest) = request

        @GetMapping("/items/{id}")
        fun item(@PathVariable id: Long): Nothing = throw NotFoundException("O item $id não existe.")

        @GetMapping("/search")
        fun search(@RequestParam de: String) = de

        @GetMapping("/conflict")
        fun conflict(): Nothing = throw ConflictException("Já existe um board com este nome.")

        @GetMapping("/forbidden")
        fun forbidden(): Nothing = throw AccessDeniedException("Access Denied")

        @GetMapping("/unexpected")
        fun unexpected(): Nothing = throw IllegalStateException("detalhe interno que não pode sair")
    }

    @Test
    fun `an invalid request returns 400 with the message of each field in Portuguese`() {
        mockMvc.post("/test-errors/validation") {
            with(jwt())
            contentType = MediaType.APPLICATION_JSON
            content = """{ "nome": "", "descricao": "${"d".repeat(1001)}" }"""
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_JSON) }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.mensagem") { value("Alguns campos não são válidos.") }
            jsonPath("$.campos.nome") { value("O nome é obrigatório.") }
            jsonPath("$.campos.descricao") { value("A descrição tem no máximo 1000 caracteres.") }
        }
    }

    @Test
    fun `a missing required field is reported as a field error`() {
        mockMvc.post("/test-errors/validation") {
            with(jwt())
            contentType = MediaType.APPLICATION_JSON
            content = "{}"
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.campos.nome") { value("O nome é obrigatório.") }
        }
    }

    @Test
    fun `a body that is not valid JSON returns 400 with empty fields`() {
        mockMvc.post("/test-errors/validation") {
            with(jwt())
            contentType = MediaType.APPLICATION_JSON
            content = "{ isto não é json"
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("PEDIDO_INVALIDO") }
            jsonPath("$.mensagem") { value("O corpo do pedido não é válido.") }
            jsonPath("$.campos") { isEmpty() }
        }
    }

    @Test
    fun `a path value with the wrong type returns 400 naming the parameter`() {
        mockMvc.get("/test-errors/items/abc") { with(jwt()) }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.campos.id") { value("Valor inválido.") }
        }
    }

    @Test
    fun `a missing query parameter returns 400 naming the parameter`() {
        mockMvc.get("/test-errors/search") { with(jwt()) }.andExpect {
            status { isBadRequest() }
            jsonPath("$.codigo") { value("VALIDACAO") }
            jsonPath("$.campos.de") { value("Este parâmetro é obrigatório.") }
        }
    }

    @Test
    fun `a missing resource returns 404 with the service message`() {
        mockMvc.get("/test-errors/items/7") { with(jwt()) }.andExpect {
            status { isNotFound() }
            jsonPath("$.codigo") { value("NAO_ENCONTRADO") }
            jsonPath("$.mensagem") { value("O item 7 não existe.") }
            jsonPath("$.campos") { isEmpty() }
        }
    }

    @Test
    fun `an unknown address returns 404 in the same format`() {
        mockMvc.get("/test-errors/does-not-exist") { with(jwt()) }.andExpect {
            status { isNotFound() }
            jsonPath("$.codigo") { value("NAO_ENCONTRADO") }
            jsonPath("$.mensagem") { value("O endereço pedido não existe.") }
        }
    }

    @Test
    fun `a conflict returns 409`() {
        mockMvc.get("/test-errors/conflict") { with(jwt()) }.andExpect {
            status { isConflict() }
            jsonPath("$.codigo") { value("CONFLITO") }
            jsonPath("$.mensagem") { value("Já existe um board com este nome.") }
        }
    }

    @Test
    fun `access denied returns 403 in Portuguese`() {
        mockMvc.get("/test-errors/forbidden") { with(jwt()) }.andExpect {
            status { isForbidden() }
            jsonPath("$.codigo") { value("PROIBIDO") }
            jsonPath("$.mensagem") { value("Não tens permissão para fazer esta operação.") }
        }
    }

    @Test
    fun `an unsupported HTTP method returns 405`() {
        mockMvc.delete("/test-errors/conflict") { with(jwt()) }.andExpect {
            status { isMethodNotAllowed() }
            jsonPath("$.codigo") { value("METODO_NAO_PERMITIDO") }
            jsonPath("$.mensagem") { value("Este endereço não aceita o método DELETE.") }
        }
    }

    @Test
    fun `an unexpected error returns 500 without internal details`() {
        mockMvc.get("/test-errors/unexpected") { with(jwt()) }.andExpect {
            status { isInternalServerError() }
            jsonPath("$.codigo") { value("ERRO_INTERNO") }
            jsonPath("$.mensagem") { value("Ocorreu um erro inesperado. Tenta novamente mais tarde.") }
            content { string(not(containsString("detalhe interno"))) }
        }
    }
}
