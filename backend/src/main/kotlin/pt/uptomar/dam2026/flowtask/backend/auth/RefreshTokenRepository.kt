package pt.uptomar.dam2026.flowtask.backend.auth

import org.springframework.data.jpa.repository.JpaRepository

/** Acesso aos refresh tokens. As consultas entram com o login e o refresh (fase 2). */
interface RefreshTokenRepository : JpaRepository<RefreshToken, Long>
