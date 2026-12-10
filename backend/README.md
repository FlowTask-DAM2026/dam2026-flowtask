# FlowTask — backend

API REST da FlowTask em Spring Boot 4.1 e Kotlin ([ADR-0003](../docs/adr/0003-backend-rest-proprio-spring-boot.md)). É um build Gradle independente do da app ([ADR-0009](../docs/adr/0009-monorepo-app-e-backend.md)): abre-se esta pasta à parte (IntelliJ IDEA ou outra janela do Android Studio) e os comandos correm dentro de `backend/`.

## Requisitos

- Docker Desktop a correr (PostgreSQL local e testes).
- JDK 21. Se não estiver instalado, o Gradle descarrega-o sozinho na primeira execução.

## Correr localmente

```sh
cd backend
./gradlew bootRun
```

O `bootRun` arranca o PostgreSQL do [`compose.yaml`](compose.yaml) e liga-se a ele sozinho, sem ser preciso `docker compose up`. O contentor fica ligado entre arranques e os dados ficam no volume `flowtask-postgres`.

Para confirmar que está tudo bem:

```sh
curl http://localhost:8080/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}
```

## Testes

```sh
./gradlew test
```

Os testes correm contra um PostgreSQL real, num contentor criado pelo Testcontainers (precisa do Docker). O mesmo comando corre no GitHub Actions em cada pull request que mexe em `backend/`.

## Estrutura

```
src/main/kotlin/pt/uptomar/dam2026/flowtask/backend/
├── FlowTaskBackendApplication.kt
└── config/            # Spring Security
src/main/resources/
├── application.yml    # configuração
└── db/migration/      # migrações Flyway (V1__..., a partir da fase 1)
```
