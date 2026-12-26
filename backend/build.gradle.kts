// Gerado com o Spring Initializr (Spring Boot 4.1, Kotlin, Gradle KTS, Java 21) e ajustado
// para a FlowTask (ADR-0003, ADR-0009).
plugins {
    kotlin("jvm") version "2.3.21"
    // Abre as classes anotadas pelo Spring (@Configuration, @Service...), que o Kotlin fecha por omissão.
    kotlin("plugin.spring") version "2.3.21"
    // Construtores sem argumentos para as entidades JPA.
    kotlin("plugin.jpa") version "2.3.21"
    id("org.springframework.boot") version "4.1.3"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "pt.uptomar.dam2026"
version = "0.0.1-SNAPSHOT"
description = "Backend REST da FlowTask"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

// Cada dependência nova entra também no ecrã Sobre da app (app/.../ui/about/AboutContent.kt).
dependencies {
    // API REST (Spring MVC) e conversão de JSON para classes Kotlin.
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    // Bean Validation: valida os dados recebidos (@NotBlank, @Size...).
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // Spring Security + Resource Server: autenticação com JWT e controlo de acesso (ADR-0007).
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    // Spring Data JPA + PostgreSQL: acesso à base de dados no Neon (ADR-0004).
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    runtimeOnly("org.postgresql:postgresql")
    // Flyway: migrações versionadas do esquema e dados de exemplo.
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    // Actuator: /actuator/health, usado pelo Render para saber se o serviço está vivo.
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // Só em desenvolvimento: o perfil local arranca o PostgreSQL do compose.yaml sozinho.
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")

    testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    // Testcontainers: os testes correm contra um PostgreSQL real, num contentor Docker.
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    compilerOptions {
        // annotation-default-target=param-property: uma anotação num parâmetro do construtor
        // (@NotBlank, @Column...) também vai para o campo, onde o Bean Validation e o JPA a leem.
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property", "-Xemit-jvm-type-annotations")
    }
}

// As classes Kotlin são final por omissão; o Hibernate precisa de as estender para carregar
// relações de forma preguiçosa (proxies), por isso as entidades ficam abertas.
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

tasks.withType<Test> {
    useJUnitPlatform()
}

// `./gradlew bootRun` usa o perfil local por omissão (PostgreSQL em Docker Compose).
// Para usar outro perfil: SPRING_PROFILES_ACTIVE=outro ./gradlew bootRun
tasks.bootRun {
    systemProperty(
        "spring.profiles.active",
        providers.environmentVariable("SPRING_PROFILES_ACTIVE").getOrElse("local"),
    )
}
