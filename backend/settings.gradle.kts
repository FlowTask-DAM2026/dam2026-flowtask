// Build independente do da app (ADR-0009): a raiz do repositório não inclui esta pasta.
plugins {
    // Descarrega automaticamente o JDK 21 pedido em build.gradle.kts, se não estiver instalado.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "flowtask-backend"
