package pt.uptomar.dam2026.flowtask.backend.auth

import org.springframework.data.jpa.repository.JpaRepository

/** Acesso aos refresh tokens (tabela `refresh_tokens`, ADR-0007). */
interface RefreshTokenRepository : JpaRepository<RefreshToken, Long> {

    fun findByTokenHash(tokenHash: String): RefreshToken?
}
