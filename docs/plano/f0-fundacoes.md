# F0 · Fundações

- **Prazo:** 2026-12-08
- **ADRs:** ADR-0002, ADR-0009, ADR-0013, ADR-0014
- **Objetivo:** Estrutura da app e do backend, dependências, navegação e ecrã Sobre.

## T-01 · Estrutura de pacotes e AppContainer

Labels: `app`

### Objetivo
Criar a estrutura base da app segundo a arquitetura MVVM simples com injeção manual de dependências.

### Tarefas
- [ ] Criar os pacotes `ui/`, `data/remote/`, `data/local/`, `data/repository/`, `parser/` e `di/`
- [ ] Criar `FlowTaskApplication` e registá-la no `AndroidManifest.xml`
- [ ] Criar `AppContainer` (vazio por agora) e um helper para `ViewModelProvider.Factory`
- [ ] Remover o `Greeting` do template

### Critérios de aceitação
- A app arranca e o `AppContainer` é acessível a partir dos ViewModels
- A estrutura de pacotes está documentada no README

## T-02 · Adicionar dependências base ao version catalog

Labels: `app`

### Objetivo
Adicionar as bibliotecas escolhidas ao `libs.versions.toml` e ao `app/build.gradle.kts`.

### Tarefas
- [ ] Navigation Compose e Lifecycle ViewModel Compose
- [ ] Retrofit, OkHttp (logging) e kotlinx.serialization (plugin + converter)
- [ ] Room com KSP (versão do KSP compatível com Kotlin 2.2.10)
- [ ] DataStore Preferences
- [ ] Credential Manager e Google Identity (`googleid`)
- [ ] Atualizar as versões antigas do template (core-ktx, lifecycle, activity-compose)

### Critérios de aceitação
- O projeto compila sem avisos de versões incompatíveis
- Cada biblioteca tem um comentário com o motivo no `build.gradle.kts`

### Depende de
- T-01 (Estrutura de pacotes e AppContainer)

## T-03 · Navegação e esqueleto dos ecrãs

Labels: `app`, `ui`

### Objetivo
Definir as rotas da app e ecrãs vazios para cada uma.

### Tarefas
- [ ] `NavHost` com rotas: login, registo, boards, board/{id}, calendário, voz, confirmação, ajuda, sobre
- [ ] Barra inferior com Boards e Calendário, e botão flutuante de microfone
- [ ] Acesso ao ecrã Sobre a partir do ecrã inicial

### Critérios de aceitação
- É possível navegar entre todos os ecrãs (vazios)
- O botão de voltar funciona como esperado

### Depende de
- T-02 (Adicionar dependências base ao version catalog)

## T-04 · Ecrã Sobre (obrigatório pela UC)

Labels: `app`, `ui`, `entrega`

### Objetivo
Criar o ecrã exigido pelas regras de DAM, acessível a partir do ecrã inicial.

### Tarefas
- [ ] Curso (Licenciatura em Eng. Informática), UC (Desenvolvimento de Aplicações Móveis) e ano letivo 2026/27
- [ ] Número, nome e fotografia de cada autor
- [ ] Lista de bibliotecas, frameworks e serviços usados, com a origem (link)
- [ ] Manter a lista atualizada sempre que se adiciona uma biblioteca

### Critérios de aceitação
- O ecrã está acessível a partir do ecrã inicial
- Todas as bibliotecas do `build.gradle.kts` e serviços externos (Groq, Render, Neon) aparecem na lista

### Depende de
- T-03 (Navegação e esqueleto dos ecrãs)

## T-05 · Esqueleto do backend Spring Boot em backend/

Labels: `backend`

### Objetivo
Criar o projeto Spring Boot em Kotlin na pasta `backend/`, com build Gradle independente.

### Tarefas
- [ ] Gerar com Spring Initializr: Spring Boot 4.1, Kotlin, Gradle KTS, Java 21
- [ ] Dependências: Web, Security, OAuth2 Resource Server, Data JPA, Validation, Flyway, PostgreSQL, Actuator
- [ ] Garantir que `backend/` não entra no `settings.gradle.kts` da raiz
- [ ] README do backend com instruções para correr localmente

### Critérios de aceitação
- `./gradlew bootRun` dentro de `backend/` arranca e `/actuator/health` responde UP

## T-06 · Configuração por variáveis de ambiente e base de dados local

Labels: `backend`, `infra`

### Objetivo
Preparar a configuração para desenvolvimento local e produção sem segredos no repositório.

### Tarefas
- [ ] `application.yml` a ler `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `JWT_SECRET`, `GROQ_API_KEY`, `GOOGLE_CLIENT_ID`
- [ ] Perfil `local` com PostgreSQL em Docker Compose (ou uma branch de desenvolvimento no Neon)
- [ ] Ficheiro `.env.example` sem valores reais
- [ ] Confirmar que `.env` está no `.gitignore`

### Critérios de aceitação
- Os dois membros conseguem correr o backend localmente
- Nenhum segredo está no repositório

### Depende de
- T-05 (Esqueleto do backend Spring Boot em backend/)
