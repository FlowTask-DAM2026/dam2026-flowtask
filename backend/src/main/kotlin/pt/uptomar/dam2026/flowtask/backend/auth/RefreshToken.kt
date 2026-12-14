package pt.uptomar.dam2026.flowtask.backend.auth

import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import org.hibernate.annotations.CreationTimestamp
import pt.uptomar.dam2026.flowtask.backend.user.User

/**
 * Refresh token de uma sessão (tabela `refresh_tokens`, ADR-0007). Guarda-se só o hash do token,
 * nunca o token em si; o logout preenche [revokedAt].
 */
@Entity
@Table(name = "refresh_tokens")
class RefreshToken(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: User,

    var tokenHash: String,

    var expiresAt: Instant,

    var revokedAt: Instant? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @CreationTimestamp
    var createdAt: Instant? = null
}
