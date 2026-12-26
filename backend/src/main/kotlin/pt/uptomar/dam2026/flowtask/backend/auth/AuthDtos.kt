package pt.uptomar.dam2026.flowtask.backend.auth

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

// DTOs de autenticação (ADR-0007, issue #16). Os nomes das propriedades seguem o JSON em português.

/**
 * Corpo de `POST /api/auth/registo`.
 *
 * O `email` perde os espaços nas pontas ao ser construído (comuns no preenchimento automático do
 * teclado Android) antes de o Bean Validation validar `@Email`.
 */
class RegisterRequest(
    email: String? = null,

    @NotBlank(message = "A password é obrigatória.")
    @Size(min = 8, message = "A password tem de ter pelo menos 8 caracteres.")
    @MaxUtf8Bytes(
        72,
        message = "A password é demasiado longa: o máximo são 72 caracteres, e os acentos e emojis contam como mais do que um.",
    )
    val password: String? = null,
) {
    @field:NotBlank(message = "O email é obrigatório.")
    @field:Email(message = "Indica um email válido.")
    @field:Size(max = 254, message = "O email tem no máximo 254 caracteres.")
    val email: String? = email?.trim()
}

/** Corpo de `POST /api/auth/login`. */
class LoginRequest(
    email: String? = null,

    @NotBlank(message = "A password é obrigatória.")
    val password: String? = null,
) {
    @field:NotBlank(message = "O email é obrigatório.")
    @field:Email(message = "Indica um email válido.")
    val email: String? = email?.trim()
}

/** Corpo de `POST /api/auth/refresh` e `POST /api/auth/logout`. */
data class RefreshRequest(
    @NotBlank(message = "O refresh token é obrigatório.")
    val refreshToken: String? = null,
)

/** Corpo de `POST /api/auth/google` (ADR-0007, issue #19). */
data class GoogleLoginRequest(
    @NotBlank(message = "O ID token da Google é obrigatório.")
    val idToken: String? = null,
)

/** Dados públicos do utilizador autenticado devolvidos junto dos tokens. */
data class AuthUserResponse(
    val id: Long,
    val email: String,
)

/** Resposta de `POST /api/auth/registo`, `POST /api/auth/login` e `POST /api/auth/refresh`. */
data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiraEmSegundos: Long,
    val utilizador: AuthUserResponse,
)
