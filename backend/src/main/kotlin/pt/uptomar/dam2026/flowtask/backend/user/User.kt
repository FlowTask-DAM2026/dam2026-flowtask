package pt.uptomar.dam2026.flowtask.backend.user

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp

/**
 * Utilizador da FlowTask (tabela `users`, ADR-0007).
 *
 * Os nomes das colunas vêm da estratégia de nomes do Spring Boot, que passa camelCase a
 * snake_case (`passwordHash` → `password_hash`); só se indica `@Column` quando o nome é outro.
 */
@Entity
@Table(name = "users")
class User(
    /** Único sem distinguir maiúsculas (índice `users_email_unique`). */
    var email: String,

    /** Hash BCrypt da password; `null` para quem só entra com Google. */
    var passwordHash: String? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    // Preenchidas pelo Hibernate ao inserir e ao atualizar a linha.
    @CreationTimestamp
    var createdAt: Instant? = null

    @UpdateTimestamp
    var updatedAt: Instant? = null
}
