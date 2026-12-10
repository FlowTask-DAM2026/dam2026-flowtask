package pt.uptomar.dam2026.flowtask.backend

import org.springframework.boot.fromApplication
import org.springframework.boot.with

/**
 * Arranca o backend a partir do IDE com o PostgreSQL do Testcontainers, sem Docker Compose nem
 * variáveis de ambiente. Útil para experimentar rapidamente; os dados perdem-se ao parar.
 */
fun main(args: Array<String>) {
    fromApplication<FlowTaskBackendApplication>().with(TestcontainersConfiguration::class).run(*args)
}
