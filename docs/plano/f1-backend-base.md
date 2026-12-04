# F1 · Backend base

- **Prazo:** 2026-12-13
- **ADRs:** ADR-0003, ADR-0004, ADR-0010
- **Objetivo:** Base de dados, API REST de boards, tarefas e eventos, deploy no Render com Neon.

## T-07 · Modelo de dados e migrações Flyway

Labels: `backend`

### Objetivo
Criar as tabelas do domínio com as restrições definidas no ADR-0010.

### Tarefas
- [ ] Tabelas `users`, `refresh_tokens`, `boards`, `tasks`, `events`
- [ ] Nome do board único por utilizador; `ON DELETE CASCADE` de boards para tasks
- [ ] Enums de prioridade (BAIXA, MEDIA, ALTA) e coluna (A_FAZER, EM_CURSO, CONCLUIDO)
- [ ] Colunas `created_at` e `updated_at`

### Critérios de aceitação
- As migrações correm do zero numa base de dados vazia
- O esquema corresponde ao ADR-0010

### Depende de
- T-06 (Configuração por variáveis de ambiente e base de dados local)

## T-08 · Entidades JPA e repositórios

Labels: `backend`

### Objetivo
Mapear as tabelas para entidades e criar os repositórios Spring Data.

### Tarefas
- [ ] Entidades `User`, `RefreshToken`, `Board`, `Task`, `Event`
- [ ] Repositórios com consultas filtradas por utilizador (ex.: `findAllByOwnerId`)
- [ ] DTOs de pedido e resposta separados das entidades

### Critérios de aceitação
- As entidades validam contra o esquema (`ddl-auto=validate`)

### Depende de
- T-07 (Modelo de dados e migrações Flyway)

## T-09 · Tratamento de erros uniforme

Labels: `backend`

### Objetivo
Devolver erros num formato JSON único e em português, para a app mostrar mensagens claras.

### Tarefas
- [ ] `@RestControllerAdvice` para validação (400), não encontrado (404), proibido (403), conflito (409) e erro interno (500)
- [ ] Formato: `{ "codigo": ..., "mensagem": ..., "campos": { campo: mensagem } }`

### Critérios de aceitação
- Um pedido inválido devolve 400 com a mensagem de cada campo em português

### Depende de
- T-05 (Esqueleto do backend Spring Boot em backend/)

## T-10 · API REST de boards

Labels: `backend`, `kanban`

### Objetivo
CRUD de boards do utilizador autenticado.

### Tarefas
- [ ] `GET/POST /api/boards`, `GET/PUT/DELETE /api/boards/{id}`
- [ ] Validação: nome obrigatório, até 50 caracteres, único por utilizador (409 se repetido)
- [ ] Apagar um board apaga as suas tarefas

### Critérios de aceitação
- Todos os endpoints só veem os boards do próprio utilizador

### Depende de
- T-08 (Entidades JPA e repositórios)
- T-09 (Tratamento de erros uniforme)

## T-11 · API REST de tarefas

Labels: `backend`, `kanban`

### Objetivo
CRUD de tarefas dentro de um board.

### Tarefas
- [ ] `GET/POST /api/boards/{boardId}/tasks`, `GET/PUT/DELETE /api/tasks/{id}`
- [ ] `PATCH /api/tasks/{id}/coluna` para mover entre colunas
- [ ] Validação: título obrigatório até 100, descrição até 1000, data limite não pode estar no passado ao criar, prioridade Média por omissão

### Critérios de aceitação
- Não é possível criar ou ver tarefas num board de outro utilizador

### Depende de
- T-10 (API REST de boards)

## T-12 · API REST de eventos

Labels: `backend`, `calendario`

### Objetivo
CRUD de eventos do calendário do utilizador.

### Tarefas
- [ ] `GET /api/events?de=AAAA-MM-DD&ate=AAAA-MM-DD`, `POST /api/events`, `GET/PUT/DELETE /api/events/{id}`
- [ ] Validação: título obrigatório, data e hora de início obrigatórias, fim posterior ao início, fim por omissão = início + 1 hora
- [ ] Título por omissão "Reunião" quando o pedido indica tipo reunião sem título

### Critérios de aceitação
- Os eventos são filtrados por intervalo de datas e por utilizador

### Depende de
- T-08 (Entidades JPA e repositórios)
- T-09 (Tratamento de erros uniforme)

## T-13 · Deploy no Render com base de dados no Neon

Labels: `backend`, `infra`

### Objetivo
Pôr o backend acessível na Internet com custo zero.

### Tarefas
- [ ] Criar projeto e base de dados no Neon (plano grátis)
- [ ] Dockerfile multi-stage em `backend/` (build com Gradle, runtime JRE 21)
- [ ] Opções JVM para 512 MB: `-XX:MaxRAMPercentage=75 -XX:+UseSerialGC`
- [ ] Web service grátis no Render com raiz `backend/`, variáveis de ambiente e health check `/actuator/health`
- [ ] Deploy automático a cada push na `main`

### Critérios de aceitação
- O URL público responde em `/actuator/health`
- A app de testes (Postman/curl) consegue criar um board em produção

### Depende de
- T-07 (Modelo de dados e migrações Flyway)

## T-14 · Dados de exemplo realistas e utilizadores de teste

Labels: `backend`

### Objetivo
Preencher a base de dados com conteúdos que pareçam reais, como pedem as regras da UC.

### Tarefas
- [ ] Migração ou perfil `demo` com 2 utilizadores de teste, cada um com 2 a 3 boards, tarefas variadas e eventos nas próximas semanas
- [ ] Registar as credenciais de teste para o relatório (sem as pôr no README público)

### Critérios de aceitação
- Ao entrar com um utilizador de teste há dados realistas em todos os ecrãs

### Depende de
- T-11 (API REST de tarefas)
- T-12 (API REST de eventos)
