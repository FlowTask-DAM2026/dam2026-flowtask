package pt.uptomar.dam2026.flowtask.backend

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

/** Backend REST da FlowTask (ADR-0003). */
@SpringBootApplication
@ConfigurationPropertiesScan
class FlowTaskBackendApplication

fun main(args: Array<String>) {
    runApplication<FlowTaskBackendApplication>(*args)
}
