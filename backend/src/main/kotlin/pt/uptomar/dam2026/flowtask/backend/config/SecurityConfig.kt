package pt.uptomar.dam2026.flowtask.backend.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain

/**
 * Regras de acesso do Spring Security (ADR-0007).
 *
 * Por agora só o `/actuator/health` é público (o Render usa-o para saber se o serviço está vivo)
 * e tudo o resto é recusado. A autenticação com JWT entra aqui na fase 2.
 */
@Configuration
class SecurityConfig {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain =
        http
            // API REST sem sessões nem cookies: cada pedido traz o seu token, por isso não há CSRF.
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                it.requestMatchers("/api/auth/**").permitAll()
                it.anyRequest().authenticated()
            }
            .build()
}
