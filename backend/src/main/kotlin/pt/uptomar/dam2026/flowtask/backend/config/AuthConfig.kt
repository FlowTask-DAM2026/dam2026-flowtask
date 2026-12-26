package pt.uptomar.dam2026.flowtask.backend.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.oauth2.jwt.JwtDecoder
import pt.uptomar.dam2026.flowtask.backend.auth.JwtTokenService

/**
 * Componentes base da autenticação (ADR-0007): codificador BCrypt para passwords e [JwtDecoder]
 * ligado ao [JwtTokenService] (HMAC-SHA256 a partir de `JWT_SECRET`).
 */
@Configuration
class AuthConfig {

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    /** Valida o JWT no OAuth2 Resource Server delegando em [JwtTokenService.decode] (issue #17). */
    @Bean
    fun jwtDecoder(jwtTokenService: JwtTokenService): JwtDecoder = JwtDecoder { token ->
        jwtTokenService.decode(token)
    }
}
