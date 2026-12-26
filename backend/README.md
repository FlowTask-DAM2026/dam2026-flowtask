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

O `bootRun` usa o perfil `local`: o Spring Boot arranca o PostgreSQL do [`compose.yaml`](compose.yaml) e liga-se a ele sozinho, sem ser preciso `docker compose up` nem variáveis de ambiente. O contentor fica ligado entre arranques e os dados ficam no volume `flowtask-postgres`.

Para confirmar que está tudo bem:

```sh
curl http://localhost:8080/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}
```

## Configuração e segredos

Nenhum segredo vai para o repositório ([ADR-0014](../docs/adr/0014-fluxo-de-trabalho-github-e-entrega.md)). O [`application.yml`](src/main/resources/application.yml) lê tudo de variáveis de ambiente:

| Variável | Para quê |
|---|---|
| `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` | PostgreSQL no Neon (ignoradas no perfil `local`) |
| `JWT_SECRET` | Assinar os tokens JWT (fase 2) |
| `GROQ_API_KEY` | Transcrição de voz na Groq (fase 5) |
| `GOOGLE_CLIENT_ID` | Validar o login com Google (fase 2) |
| `DEMO_PASSWORD`, `DEMO_DATE` | [Dados de exemplo](#dados-de-exemplo) (só no perfil `demo`) |
| `PORT` | Porta HTTP (o Render define-a; por omissão 8080) |

Em desenvolvimento, copia [`.env.example`](.env.example) para `.env` e preenche o que precisares; o `.env` é lido no arranque e está no `.gitignore`. No Render, as mesmas variáveis definem-se no painel do serviço.

Para usar uma branch de desenvolvimento do Neon em vez do Docker, preenche `DATABASE_*` no `.env` e corre sem o perfil local:

```sh
SPRING_PROFILES_ACTIVE=default ./gradlew bootRun
```

## Dados de exemplo

O perfil `demo` cria dois utilizadores de teste, `ana.martins@example.com` e `rui.almeida@example.com`, cada um com 3 boards, tarefas em todas as colunas e eventos ao longo de cinco semanas. Os dados estão em [`db/demo/R__dados_de_exemplo.sql`](src/main/resources/db/demo/R__dados_de_exemplo.sql). No computador, com a `DEMO_PASSWORD` preenchida no `.env`:

```sh
SPRING_PROFILES_ACTIVE=local,demo ./gradlew bootRun
```

- `DEMO_PASSWORD`: a password dos dois utilizadores. Como o repositório é público, não se escreve aqui nem no código: fica no `.env` e no Render, e entra só no relatório.
- `DEMO_DATE` (`AAAA-MM-DD`): os eventos começam na semana desta data. Vazia, conta o dia em que os dados são criados.

Arrancar outra vez não altera nada. Mudar uma das duas variáveis repõe os boards e os eventos dos utilizadores de teste, sem tocar nos outros. Antes da avaliação, muda-se a `DEMO_DATE` no Render para o calendário voltar a ter eventos nas semanas seguintes.

## Testes

```sh
./gradlew test
```

Os testes correm contra um PostgreSQL real, num contentor criado pelo Testcontainers (precisa do Docker). O mesmo comando corre no GitHub Actions em cada pull request que mexe em `backend/`.

## Deploy

O backend corre no Render e a base de dados no Neon, nos planos grátis ([ADR-0004](../docs/adr/0004-alojamento-render-e-neon.md)). O serviço está descrito no [`render.yaml`](../render.yaml), na raiz do repositório, e a imagem no [`Dockerfile`](Dockerfile). Depois de configurado, cada push na `main` que mexa em `backend/` faz um deploy sozinho.

Para configurar pela primeira vez, com o `render.yaml` já na `main`:

1. **Neon** (https://console.neon.tech): criar um projeto `flowtask` com PostgreSQL 17, na região *AWS Europe Central 1 (Frankfurt)*. Em *Connect*, desligar *Connection pooling* (as migrações do Flyway precisam de uma ligação direta) e copiar o servidor, a base de dados, o utilizador e a password.
2. **Render** (https://dashboard.render.com): *New → Blueprint*, escolher este repositório e preencher as variáveis pedidas:
   - `DATABASE_URL`: `jdbc:postgresql://<servidor>/<base-de-dados>?sslmode=require`. Começa por `jdbc:` e não leva o utilizador nem a password, ao contrário do endereço que o Neon mostra.
   - `DATABASE_USER` e `DATABASE_PASSWORD`: os do Neon.

   - `DEMO_PASSWORD` e `DEMO_DATE`: ver [Dados de exemplo](#dados-de-exemplo).

   O `JWT_SECRET` é gerado pelo Render. Uma variável acrescentada ao `render.yaml` depois desta configuração não volta a ser pedida: preenche-se à mão em *Environment*, no painel do serviço, antes do merge que precisa dela.
3. Esperar pelo fim do deploy e confirmar, com o URL que o Render atribuiu:
   ```sh
   curl https://<serviço>.onrender.com/actuator/health
   # {"groups":["liveness","readiness"],"status":"UP"}
   ```

Até a autenticação da fase 2 existir, todas as rotas `/api/**` respondem 403 em produção.

O Render adormece o serviço após 15 minutos sem pedidos, e o primeiro pedido a seguir demora pouco mais de 1 minuto. Para experimentar a imagem no computador com os mesmos limites de memória e CPU, com o `.env` preenchido (`DATABASE_*` de uma branch de desenvolvimento do Neon):

```sh
docker build -t flowtask-backend .
docker run --rm -m 512m --memory-swap 512m --cpus 0.1 -p 8080:8080 --env-file .env flowtask-backend
```

## Estrutura

```
src/main/kotlin/pt/uptomar/dam2026/flowtask/backend/
├── FlowTaskBackendApplication.kt
├── config/            # Spring Security, FlowTaskProperties (secção "flowtask") e o relógio com a hora de Portugal
├── error/             # formato único dos erros da API (ApiError) e o ApiExceptionHandler
├── user/              # entidade User e UserRepository
├── auth/              # RefreshToken e o id do utilizador autenticado (CurrentUser.kt); login na fase 2
├── board/             # boards Kanban: entidade, repositório, DTOs, BoardService e BoardController
├── task/              # tarefas: entidade, enums Priority e KanbanColumn, repositório, DTOs, TaskService e TaskController
└── event/             # eventos do calendário: entidade, repositório, DTOs e a sua validação, EventService e EventController
src/main/resources/
├── application.yml        # configuração comum, lida de variáveis de ambiente
├── application-local.yml  # perfil local (PostgreSQL em Docker Compose)
├── application-demo.yml   # perfil demo (utilizadores de teste e dados de exemplo)
├── db/demo/               # dados de exemplo, só aplicados no perfil demo
└── db/migration/          # migrações Flyway (V1__criar_esquema_do_dominio.sql, ...)
```

Os pacotes estão organizados por funcionalidade. Em cada um:

- **Entidade** (`Board`, `Task`...): uma tabela do esquema. Os nomes das propriedades estão em inglês, como as colunas.
- **Repositório** (`BoardRepository`...): consultas do Spring Data. Recebem sempre o id do dono, para nunca devolverem dados de outro utilizador.
- **DTOs** (`BoardRequest`, `BoardResponse`...): o JSON da API, separado das entidades. As propriedades estão em português, como o resto da API (`nome`, `titulo`, `criadoEm`).

O esquema só muda com uma migração Flyway nova (`V2__...`); uma migração já aplicada nunca é editada. O Hibernate corre com `ddl-auto=validate` e recusa arrancar se uma entidade não bater certo com as tabelas.

## API

Todas as rotas `/api/**` exigem um utilizador autenticado e só veem os dados dele: um recurso de outro utilizador responde 404, como se não existisse. O utilizador é o `sub` do JWT, com o id do utilizador; a emissão dos tokens entra na fase 2 (ADR-0007). O JSON usa nomes em português e datas em ISO 8601 (`2026-12-11T13:38:03.914Z`).

### Boards

| Pedido | Corpo | Resposta |
|---|---|---|
| `GET /api/boards` | | 200, os boards do utilizador pela ordem de criação |
| `POST /api/boards` | `{ "nome": "Escola" }` | 201, o board criado (cabeçalho `Location`) |
| `GET /api/boards/{id}` | | 200, o board |
| `PUT /api/boards/{id}` | `{ "nome": "Universidade" }` | 200, o board renomeado |
| `DELETE /api/boards/{id}` | | 204; as tarefas do board também são apagadas |

Um board é devolvido assim:

```json
{ "id": 1, "nome": "Escola", "criadoEm": "2026-12-11T13:38:03.914Z", "atualizadoEm": "2026-12-11T13:38:03.914Z" }
```

O nome é obrigatório, tem até 50 caracteres e é guardado sem espaços nas pontas. Um nome repetido no mesmo utilizador, sem distinguir maiúsculas, dá 409.

### Tarefas

| Pedido | Corpo | Resposta |
|---|---|---|
| `GET /api/boards/{boardId}/tasks` | | 200, as tarefas do board pela ordem de criação |
| `POST /api/boards/{boardId}/tasks` | uma tarefa | 201, a tarefa criada (cabeçalho `Location`) |
| `GET /api/tasks/{id}` | | 200, a tarefa |
| `PUT /api/tasks/{id}` | uma tarefa | 200, a tarefa alterada |
| `PATCH /api/tasks/{id}/coluna` | `{ "coluna": "EM_CURSO" }` | 200, a tarefa na coluna nova |
| `DELETE /api/tasks/{id}` | | 204 |

O corpo de uma tarefa; só o `titulo` é obrigatório:

```json
{ "titulo": "Estudar", "descricao": "Capítulos 1 a 3", "prioridade": "ALTA", "coluna": "A_FAZER", "dataLimite": "2027-01-08" }
```

A resposta tem os mesmos campos, mais `id`, `boardId`, `criadoEm` e `atualizadoEm`.

- `titulo` até 100 caracteres e `descricao` até 1000, guardados sem espaços nas pontas.
- `prioridade`: `BAIXA`, `MEDIA` ou `ALTA`. `coluna`: `A_FAZER`, `EM_CURSO` ou `CONCLUIDO`. Ao criar, por omissão são `MEDIA` e `A_FAZER`; ao editar, se não vierem no pedido, ficam as atuais.
- `dataLimite` não pode estar no passado ao criar (hora de Portugal); ao editar pode, para se poder corrigir uma tarefa atrasada. Ao editar, sem `descricao` ou sem `dataLimite` o valor anterior é apagado.

### Eventos

| Pedido | Corpo | Resposta |
|---|---|---|
| `GET /api/events?de=2026-12-01&ate=2026-12-31` | | 200, os eventos entre as duas datas (inclusive), por data e hora de início |
| `POST /api/events` | um evento | 201, o evento criado (cabeçalho `Location`) |
| `GET /api/events/{id}` | | 200, o evento |
| `PUT /api/events/{id}` | um evento | 200, o evento alterado |
| `DELETE /api/events/{id}` | | 204 |

O corpo de um evento; só `titulo`, `data` e `horaInicio` são obrigatórios:

```json
{ "titulo": "Reunião de equipa", "data": "2026-12-15", "horaInicio": "15:00", "horaFim": "16:00", "local": "Sala B2.05", "descricao": "Rever o plano" }
```

A resposta tem os mesmos campos, mais `id`, `criadoEm` e `atualizadoEm`; as horas vêm com segundos (`"15:00:00"`).

- `titulo` e `local` até 100 caracteres e `descricao` até 1000, guardados sem espaços nas pontas.
- `horaFim` tem de ser posterior a `horaInicio`, no mesmo dia. Por omissão é uma hora depois; a partir das 23:00, é às 23:59.
- `"tipo": "REUNIAO"` (opcional; o outro valor é `EVENTO`) permite enviar o pedido sem `titulo`, que fica "Reunião". O tipo não é guardado nem devolvido.
- Ao editar, os campos opcionais em falta voltam ao valor por omissão.

## Formato dos erros

Todos os erros da API têm o mesmo formato JSON, com mensagens em português que a app pode mostrar diretamente:

```json
{
  "codigo": "VALIDACAO",
  "mensagem": "Alguns campos não são válidos.",
  "campos": { "nome": "O nome do board é obrigatório." }
}
```

| `codigo` | Estado HTTP | Quando |
|---|---|---|
| `VALIDACAO` | 400 | Um ou mais campos ou parâmetros inválidos; `campos` diz qual e porquê |
| `PEDIDO_INVALIDO` | 400 | Corpo que não é JSON válido ou outro pedido mal formado |
| `PROIBIDO` | 403 | Operação não permitida |
| `NAO_ENCONTRADO` | 404 | O recurso não existe ou é de outro utilizador |
| `METODO_NAO_PERMITIDO` | 405 | O endereço não aceita o método HTTP |
| `CONFLITO` | 409 | Conflito com dados existentes, como um nome de board repetido |
| `ERRO_INTERNO` | 500 | Erro inesperado; o detalhe fica só no log do servidor |

`campos` está sempre presente e fica vazio (`{}`) quando o erro não é de um campo. Nos serviços, um erro esperado é uma exceção: `throw NotFoundException("Board não encontrado.")` ou `throw ConflictException(...)`; uma regra de um campo que o Bean Validation não exprime é `throw InvalidFieldException("dataLimite", "...")`. O `ApiExceptionHandler` converte-a.
