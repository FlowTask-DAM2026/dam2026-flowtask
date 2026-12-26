package pt.uptomar.dam2026.flowtask.backend.config

import jakarta.servlet.http.HttpServletResponse
import java.nio.charset.StandardCharsets
import org.springframework.beans.factory.ObjectProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.AccessDeniedHandler
import pt.uptomar.dam2026.flowtask.backend.error.ApiError
import pt.uptomar.dam2026.flowtask.backend.error.ErrorCode
import tools.jackson.databind.ObjectMapper

/**
 * Regras de acesso e validação JWT do Spring Security OAuth2 Resource Server (ADR-0007, issue #17).
 *
 * - Rotas públicas: `/actuator/health` (e sub-rotas) e `/api/auth/` (registo, login, refresh, logout, Google).
 * - Todas as restantes rotas exigem um access token JWT válido (`Authorization: Bearer <token>`),
 *   cujo `sub` contém o id numérico do utilizador (lido via `Authentication.userId()`).
 * - Pedidos sem token ou com token inválido/expirado devolvem HTTP 401 no formato único [ApiError].
 */
@Configuration
class SecurityConfig(
    private val jwtDecoderProvider: ObjectProvider<JwtDecoder>,
    private val objectMapper: ObjectMapper,
) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        val decoder = jwtDecoderProvider.ifAvailable ?: JwtDecoder {
            throw BadJwtException("Token de autenticação inválido.")
        }
        val unauthorizedEntryPoint = AuthenticationEntryPoint { _, response, _ ->
            writeApiError(
                response = response,
                status = HttpStatus.UNAUTHORIZED,
                error = ApiError(
                    codigo = ErrorCode.NAO_AUTENTICADO,
                    mensagem = "Autenticação obrigatória ou sessão expirada.",
                ),
            )
        }
        val forbiddenHandler = AccessDeniedHandler { _, response, _ ->
            writeApiError(
                response = response,
                status = HttpStatus.FORBIDDEN,
                error = ApiError(
                    codigo = ErrorCode.PROIBIDO,
                    mensagem = "Não tens permissão para fazer esta operação.",
                ),
            )
        }

        return http
            // API REST sem sessões nem cookies: cada pedido traz o seu token, por isso não há CSRF.
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                it.requestMatchers("/api/auth/**").permitAll()
                it.anyRequest().authenticated()
            }
            .exceptionHandling {
                it.authenticationEntryPoint(unauthorizedEntryPoint)
                it.accessDeniedHandler(forbiddenHandler)
            }
            .oauth2ResourceServer { resourceServer ->
                resourceServer.jwt { it.decoder(decoder) }
                resourceServer.authenticationEntryPoint(unauthorizedEntryPoint)
                resourceServer.accessDeniedHandler(forbiddenHandler)
            }
            .build()
    }

    private fun writeApiError(response: HttpServletResponse, status: HttpStatus, error: ApiError) {
        response.status = status.value()
        response.characterEncoding = StandardCharsets.UTF_8.name()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.writer.write(objectMapper.writeValueAsString(error))
    }
}
