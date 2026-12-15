package pt.uptomar.dam2026.flowtask.backend.user

import org.springframework.data.jpa.repository.JpaRepository

/** Acesso aos utilizadores (tabela `users`, ADR-0007). */
interface UserRepository : JpaRepository<User, Long> {

    fun findByEmailIgnoreCase(email: String): User?

    fun existsByEmailIgnoreCase(email: String): Boolean
}
