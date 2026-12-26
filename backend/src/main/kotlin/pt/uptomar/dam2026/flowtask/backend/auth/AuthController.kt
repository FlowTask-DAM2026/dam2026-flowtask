package pt.uptomar.dam2026.flowtask.backend.auth

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Endpoints públicos de autenticação com email, password e refresh tokens (ADR-0007, issue #16).
 *
 * | Pedido | Resposta |
 * |---|---|
 * | `POST /api/auth/registo` | 201, tokens e utilizador criado (com board `"Pessoal"`); 400 ou 409 |
 * | `POST /api/auth/login` | 200, tokens e utilizador; 400 ou 401 |
 * | `POST /api/auth/refresh` | 200, novo par de tokens (revoga o anterior); 400 ou 401 |
 * | `POST /api/auth/logout` | 204, revoga o refresh token; 400 |
 */
@RestController
@RequestMapping("/api/auth")
class AuthController(private val authService: AuthService) {

    @PostMapping("/registo")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody request: RegisterRequest): AuthResponse =
        authService.register(request)

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): AuthResponse =
        authService.login(request)

    @PostMapping("/google")
    fun loginWithGoogle(@Valid @RequestBody request: GoogleLoginRequest): AuthResponse =
        authService.loginWithGoogle(request)

    @PostMapping("/refresh")
    fun refresh(@Valid @RequestBody request: RefreshRequest): AuthResponse =
        authService.refresh(request)

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(@Valid @RequestBody request: RefreshRequest) {
        authService.logout(request)
    }
}
