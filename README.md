# FlowTask

App Android que transforma comandos de voz em tarefas e eventos. Trabalho de Desenvolvimento de Aplicações Móveis (DAM), Licenciatura em Engenharia Informática, 2026/27.

- Visão do produto: [docs/FlowTask.md](docs/FlowTask.md)
- Decisões de arquitetura: [docs/adr/](docs/adr/README.md)

## Estrutura do repositório

App e backend vivem no mesmo repositório, com builds independentes ([ADR-0009](docs/adr/0009-monorepo-app-e-backend.md)).

```
dam2026-flowtask/
├── app/          # app Android (Kotlin, Jetpack Compose), aberta pelo Android Studio a partir da raiz
├── backend/      # API REST em Spring Boot, com build Gradle próprio (ver backend/README.md)
├── docs/         # visão do produto e ADRs
└── .github/      # template de pull request e workflows de testes
```

## Estrutura da app

MVVM simples em duas camadas, com injeção de dependências manual ([ADR-0013](docs/adr/0013-arquitetura-da-app-mvvm-simples.md)). Pacote base: `pt.uptomar.dam2026.flowtask`.

| Pacote | Conteúdo |
|---|---|
| `FlowTaskApplication` | Arranque da app; cria o `AppContainer` uma única vez. |
| `di/` | `AppContainer` (constrói os repositórios) e `appViewModelFactory`, que entrega as dependências aos ViewModels. |
| `ui/` | Ecrãs em Compose, um subpacote por funcionalidade (`auth/`, `boards/`, `calendar/`, `voice/`, `about/`), mais `navigation/` (rotas e `NavHost`), `components/` (peças partilhadas) e `theme/`. Cada ecrã terá um `ViewModel` que expõe um `StateFlow`. |
| `data/remote/` | API REST com Retrofit: interfaces e DTOs. |
| `data/local/` | Cache em Room (entidades e DAOs) e DataStore. |
| `data/repository/` | Repositórios que juntam a API remota e o Room (`AuthRepository`, `BoardRepository`, ...). |
| `parser/` | Parser dos comandos de voz em Kotlin puro, sem dependências do Android ([ADR-0006](docs/adr/0006-interpretacao-por-palavras-chave.md)). |

Para acrescentar um ViewModel com dependências:

```kotlin
val viewModel: BoardsViewModel = viewModel(
    factory = appViewModelFactory { container -> BoardsViewModel(container.boardRepository) },
)
```

## Correr a app

Abrir a raiz do repositório no Android Studio e correr a configuração `app`. Pela linha de comandos:

```sh
./gradlew :app:assembleDebug           # compila o APK de debug
./gradlew :app:testDebugUnitTest       # testes unitários
./gradlew :app:connectedDebugAndroidTest   # testes de UI (precisa de um emulador ou telemóvel ligado)
```

Em debug, a app liga-se ao backend local em `http://10.0.2.2:8080/`, o endereço do computador visto do emulador. Num telemóvel físico ligado por USB:

```sh
adb reverse tcp:8080 tcp:8080
./gradlew :app:installDebug -PFLOWTASK_API_URL=http://localhost:8080/
```

O backend só é publicado na Internet na fase final ([ADR-0016](docs/adr/0016-alojamento-azure-container-apps.md)). Até lá, um build de release precisa de `-PFLOWTASK_API_URL=https://...` para ter a que se ligar.

Sempre que se adiciona uma biblioteca, ela entra também no ecrã Sobre (`ui/about/AboutContent.kt`); o teste `AboutLibrariesTest` falha se faltar alguma.

## Correr o backend

Ver [backend/README.md](backend/README.md).

## Fluxo de trabalho

GitHub Flow com uma branch por tarefa do board (`feat/`, `fix/`, `chore/` ou `docs/`), commits em português no formato Conventional Commits e squash merge para a `main` ([ADR-0015](docs/adr/0015-board-branches-e-pull-requests.md)). O passo a passo está em [CONTRIBUTING.md](CONTRIBUTING.md). Os workflows em `.github/workflows/` correm os testes da app e do backend em cada pull request.
