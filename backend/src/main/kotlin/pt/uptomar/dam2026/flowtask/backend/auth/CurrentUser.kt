package pt.uptomar.dam2026.flowtask.backend.auth

import org.springframework.security.core.Authentication

/**
 * Id do utilizador autenticado que fez o pedido.
 *
 * Os controladores recebem o [Authentication] do Spring Security e passam este id aos serviços,
 * que o usam em todas as consultas. O nome da autenticação é o `sub` (subject) do JWT, onde a
 * autenticação da fase 2 (ADR-0007) põe o id do utilizador; assim os controladores não mudam
 * quando os tokens forem emitidos.
 */
fun Authentication.userId(): Long = name.toLong()
