package pt.uptomar.dam2026.flowtask.backend.user

import org.springframework.data.jpa.repository.JpaRepository

/** Acesso aos utilizadores. As consultas por email entram com a autenticação (fase 2). */
interface UserRepository : JpaRepository<User, Long>
