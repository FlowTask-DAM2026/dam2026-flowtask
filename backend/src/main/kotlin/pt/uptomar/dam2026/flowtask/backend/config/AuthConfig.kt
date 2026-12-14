package pt.uptomar.dam2026.flowtask.backend.config

import java.time.Clock
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder

/**
 * Componentes base da autenticação (ADR-0007): codificador BCrypt para passwords e relógio injetável
 * para testar prazos de expiração de tokens de forma determinística.
 */
@Configuration
class AuthConfig {

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @Bean
    fun clock(): Clock = Clock.systemUTC()
}
