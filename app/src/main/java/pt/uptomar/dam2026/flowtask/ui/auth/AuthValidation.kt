package pt.uptomar.dam2026.flowtask.ui.auth

import androidx.annotation.StringRes
import pt.uptomar.dam2026.flowtask.R

/**
 * Erros de validação local dos formulários de login e registo (ADR-0007, issue #22).
 *
 * Cada erro aponta para uma mensagem em português (PT-PT) definida em `strings.xml`.
 */
enum class AuthFieldError(@StringRes val messageRes: Int) {
    EMAIL_REQUIRED(R.string.auth_error_email_required),
    EMAIL_INVALID(R.string.auth_error_email_invalid),
    EMAIL_TOO_LONG(R.string.auth_error_email_too_long),
    PASSWORD_REQUIRED(R.string.auth_error_password_required),
    PASSWORD_TOO_SHORT(R.string.auth_error_password_too_short),
    PASSWORD_TOO_LONG(R.string.auth_error_password_too_long),
    CONFIRM_PASSWORD_REQUIRED(R.string.auth_error_confirm_password_required),
    CONFIRM_PASSWORD_MISMATCH(R.string.auth_error_confirm_password_mismatch),
}

/**
 * Regras de validação dos campos de autenticação, alinhadas com o backend (ADR-0007, issue #16,
 * issue #22): email válido até 254 caracteres, palavra-passe entre 8 caracteres e 72 bytes e
 * confirmação idêntica no registo.
 */
object AuthValidation {

    const val MIN_PASSWORD_LENGTH = 8

    /** Em bytes UTF-8, o limite do BCrypt no backend: "ã" ocupa 2 bytes e um emoji 4 ou mais. */
    const val MAX_PASSWORD_BYTES = 72

    const val MAX_EMAIL_LENGTH = 254

    private val EMAIL_REGEX = Regex("""^[A-Za-z0-9+_.-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+$""")

    fun validateEmail(rawEmail: String): AuthFieldError? {
        val trimmed = rawEmail.trim()
        return when {
            trimmed.isEmpty() -> AuthFieldError.EMAIL_REQUIRED
            trimmed.length > MAX_EMAIL_LENGTH -> AuthFieldError.EMAIL_TOO_LONG
            !EMAIL_REGEX.matches(trimmed) -> AuthFieldError.EMAIL_INVALID
            else -> null
        }
    }

    fun validatePassword(password: String): AuthFieldError? = when {
        password.isEmpty() -> AuthFieldError.PASSWORD_REQUIRED
        password.length < MIN_PASSWORD_LENGTH -> AuthFieldError.PASSWORD_TOO_SHORT
        password.toByteArray(Charsets.UTF_8).size > MAX_PASSWORD_BYTES -> AuthFieldError.PASSWORD_TOO_LONG
        else -> null
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): AuthFieldError? = when {
        confirmPassword.isEmpty() -> AuthFieldError.CONFIRM_PASSWORD_REQUIRED
        confirmPassword != password -> AuthFieldError.CONFIRM_PASSWORD_MISMATCH
        else -> null
    }
}
