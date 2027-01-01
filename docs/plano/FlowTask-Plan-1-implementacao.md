---
status: proposto
date: 2026-12-05
relaciona-se-com: ADR-0001 a ADR-0016
---

# FlowTask-Plan-1: Plano de implementação

Como passar de um template vazio do Android Studio para uma app publicada na Google Play que transforma comandos de voz em tarefas e eventos, com o backend próprio. A ordem foi escolhida para que **cada fase termine com algo que se pode experimentar num telemóvel** contra o backend que existe nesse momento.

Este plano assume as decisões dos [ADRs](../adr/README.md) e não as volta a discutir. O que acrescenta é **a ordem, o que cada fase precisa da anterior e como se prova que está feita**.

## Restrições orientadoras

1. **O backend vai à frente da app.** Uma fase da app só começa quando os endpoints que chama estão na `main` e correm no backend local. Construir contra um contrato adivinhado é o retrabalho que este plano quer evitar.
2. **Cada fase termina testável à mão.** A última tarefa de cada fase da app é um walkthrough com passos numerados, corrido no emulador e num telemóvel físico, contra o backend local. A fase não está feita até ele passar.
3. **Adiar é permitido; refazer não.** Quando algo espera por uma fase seguinte, é construído para que essa fase acrescente e não reescreva. O caso principal são os formulários de tarefa e evento, que a voz reaproveita (ADR-0012).
4. **Nenhum ecrã com dados está acessível sem sessão.** A navegação separa as rotas públicas (login, registo, sobre) das restantes desde a Fase 2.
5. **Sem custos para a equipa.** Só se usam planos grátis e os créditos do Azure que a equipa já tem (ADR-0005, ADR-0016).
6. **O alojamento é a última etapa.** Nenhuma tarefa das Fases 0 a 6 depende do backend publicado na Internet. O deploy abre a Fase 7 (ADR-0016).

## Estratégia de testes

**Automáticos, em cada tarefa.** No backend, JUnit com MockMvc e PostgreSQL real nos testes de integração. Na app, testes unitários em JUnit para o parser, os ViewModels e os repositórios (com a API simulada), e testes de UI em Compose para os ecrãs com validação. O parser tem a maior cobertura, porque é a lógica mais fácil de partir sem dar conta.

| Fase | O que os testes automáticos provam |
|---|---|
| 0 | A app compila e o backend arranca. |
| 1 | Migrações do zero, validação e formato de erro de cada endpoint. |
| 2 | Sem token → 401; recurso de outro utilizador → 404; refresh revogado → 401; token expirado é renovado na app. |
| 3 | Repositórios online primeiro: a UI lê do Room e as escritas vão primeiro ao backend. Validação do formulário de tarefa. |
| 4 | Validação de datas e horas do formulário de evento. |
| 5 | Todos os exemplos do ADR-0011 e as transcrições reais gravadas pela equipa. |

**Manuais, no fim de cada fase.** O walkthrough da fase, com passos numerados e resultados esperados, corrido no emulador e num telemóvel físico.

### Invariantes

Escritos como testes com nome logo que o comportamento existe, e nunca apagados para fazer uma alteração passar:

1. Um pedido sem token a uma rota protegida devolve 401 (Fase 2).
2. Um utilizador nunca vê nem altera boards, tarefas ou eventos de outro (Fase 2).
3. A chave da Groq nunca sai do backend: não está na APK, nem em respostas, nem em logs (Fase 5).
4. Nenhum comando de voz cria dados sem passar pelo ecrã de confirmação (Fase 5).
5. Apagar um board, uma tarefa ou um evento exige confirmação (Fases 3 e 4).

## Fases

| # | Fase | Produz | Precisa de | Tamanho |
|---|---|---|---|---|
| 0 | Fundações | Estrutura da app, dependências, navegação, ecrã Sobre, esqueleto do backend | nada | M |
| 1 | Backend base | Esquema e migrações, API REST de boards, tarefas e eventos, dados de exemplo | Fase 0 | L |
| 2 | Autenticação | Registo, login com email e Google, JWT e refresh token, controlo de acesso, camada de rede e ecrãs de login na app | Fase 1 | L |
| 3 | Boards e tarefas | Cache Room, lista de boards, board Kanban com 3 colunas, formulário de tarefa | Fase 2 | L |
| 4 | Calendário e eventos | Vista de calendário, formulário de evento, detalhe e remoção | Fase 2 (pode correr em paralelo com a Fase 3) | M |
| 5 | Voz | Permissão e gravação, endpoint de transcrição com a Groq, parser com testes, ecrã de confirmação, ajuda | Fases 3 e 4 (o parser pode começar logo após a Fase 0) | L |
| 6 | Qualidade | Estados de erro e sem rede, revisão de usabilidade, comentários, README, verificação final | Fases 3, 4 e 5 | M |
| 7 | Entrega | Deploy no Azure Container Apps, builds assinados, publicação na Google Play, relatório, disponibilidade, preparação da defesa | Fase 6 | M |

**Prioridade:** P0 é necessário para cumprir as regras da UC ou a funcionalidade central; P1 é importante mas pode ser simplificado se o prazo apertar; P2 é opcional. **Tamanho:** XS (menos de 2 horas), S (cerca de meio dia), M (1 a 2 dias), L (3 a 4 dias).

### Fase 0 — Fundações

**Objetivo:** A app e o backend existem com a arquitetura dos ADRs, compilam e arrancam, e o ecrã Sobre obrigatório já está lá.

**Precisa de:** nada.

- **[0.1] Estrutura de pacotes e AppContainer.** Criar a estrutura base da app segundo a arquitetura MVVM simples com injeção manual de dependências. *(P0, S)*
- **[0.2] Adicionar dependências base ao version catalog.** Adicionar as bibliotecas escolhidas ao `libs.versions.toml` e ao `app/build.gradle.kts`. *(P0, S)*
- **[0.3] Navegação e esqueleto dos ecrãs.** Definir as rotas da app e ecrãs vazios para cada uma. *(P0, S)*
- **[0.4] Ecrã Sobre (obrigatório pela UC).** Criar o ecrã exigido pelas regras de DAM, acessível a partir do ecrã inicial. *(P0, XS)*
- **[0.5] Esqueleto do backend Spring Boot em backend/.** Criar o projeto Spring Boot em Kotlin na pasta `backend/`, com build Gradle independente. *(P0, M)*
- **[0.6] Configuração por variáveis de ambiente e base de dados local.** Preparar a configuração para desenvolvimento local e produção sem segredos no repositório. *(P0, XS)*

**Concluída quando:** a app compila e navega entre todos os ecrãs (vazios); o ecrã Sobre está acessível a partir do ecrã inicial; o backend arranca localmente e `/actuator/health` responde UP; nenhum segredo está no repositório.

**Porquê nesta ordem.** Mexer na estrutura de pacotes e nas dependências toca em tudo. Feito agora, move só esqueletos; feito depois, move comportamento e testes.

### Fase 1 — Backend base

**Objetivo:** O backend guarda boards, tarefas e eventos numa base de dados real, com validação e erros uniformes.

**Precisa de:** Fase 0.

- **[1.1] Modelo de dados e migrações Flyway.** Criar as tabelas do domínio com as restrições definidas no ADR-0010. *(P0, M)*
- **[1.2] Entidades JPA e repositórios.** Mapear as tabelas para entidades e criar os repositórios Spring Data. *(P0, S)*
- **[1.3] Tratamento de erros uniforme.** Devolver erros num formato JSON único e em português, para a app mostrar mensagens claras. *(P0, S)*
- **[1.4] API REST de boards.** CRUD de boards do utilizador autenticado. *(P0, S)*
- **[1.5] API REST de tarefas.** CRUD de tarefas dentro de um board. *(P0, M)*
- **[1.6] API REST de eventos.** CRUD de eventos do calendário do utilizador. *(P0, M)*
- **[1.8] Dados de exemplo realistas e utilizadores de teste.** Preencher a base de dados com conteúdos que pareçam reais, como pedem as regras da UC. *(P0, S)*

**Concluída quando:** as migrações Flyway correm do zero numa base de dados vazia; os endpoints de boards, tarefas e eventos validam os dados e devolvem erros no formato uniforme; há dados de exemplo realistas para os utilizadores de teste.

**Porquê nesta ordem.** A app só começa quando os endpoints que chama existem. A antiga tarefa [1.7], de deploy, passou a [7.1] (ADR-0016).

### Fase 2 — Autenticação

**Objetivo:** Um utilizador cria conta ou entra com email ou Google, fica com sessão guardada, e só vê os seus dados.

**Precisa de:** Fase 1.

- **[2.1] Registo e login com email e password.** Endpoints de autenticação com tokens emitidos pelo backend. *(P0, M)*
- **[2.2] Spring Security e controlo de acesso.** Proteger todas as rotas e garantir que cada utilizador só acede aos seus recursos. *(P0, M)*
- **[2.3] Testes de integração da API.** Garantir que validação e controlo de acesso funcionam. *(P1, S)*
- **[2.4] Configurar OAuth no Google Cloud Console.** Criar as credenciais necessárias para o login com Google. *(P1, XS)*
- **[2.5] Login com Google no backend.** Validar o ID token da Google e devolver o JWT da FlowTask. *(P1, M)*
- **[2.6] Camada de rede com Retrofit e OkHttp.** Cliente HTTP para o backend com tratamento de tokens e erros. *(P0, M)*
- **[2.7] Guardar a sessão em segurança.** Guardar tokens e preferências com DataStore e Android Keystore. *(P0, S)*
- **[2.8] Ecrãs de login e registo.** Permitir entrar e criar conta com email e password. *(P0, M)*
- **[2.9] Login com Google na app.** Botão "Entrar com Google" usando o Credential Manager. *(P1, S)*
- **[2.10] Walkthrough da fase 2 (autenticação).** Provar à mão, num emulador e num telemóvel físico, que a autenticação funciona contra o backend local. *(P0, S)*

**Concluída quando:** pedido sem token devolve 401 e pedido a recurso de outro utilizador devolve 404; um token expirado é renovado sem o utilizador perceber; os testes de integração da API passam; o walkthrough da fase passa no emulador e num telemóvel físico.

*Walkthrough:*

1. Arrancar o backend local e instalar a app de debug ligada a ele (README, "Correr a app").
2. *Criar conta* com um email novo e uma password de 8 caracteres → os boards, com o board "Pessoal".
3. *Sair* → o ecrã de login. Entrar com o mesmo email e password → os boards.
4. Entrar com uma password errada → "Email ou password incorretos".
5. Registar o mesmo email outra vez → "Já existe uma conta com este email".
6. *Entrar com Google* com uma conta do telemóvel → os boards.
7. Fechar a app por completo e abrir de novo → continua com sessão.
8. Sair, correr `docker compose pause` em `backend/` para simular o servidor a acordar e entrar → "A ligar ao servidor…". Correr `docker compose unpause` em menos de 30 segundos → os boards.
9. Em modo avião, tentar entrar → "Sem ligação à Internet".

**Porquê nesta ordem.** Sem autenticação, os endpoints de dados teriam de receber o id do utilizador como parâmetro e seriam reescritos depois.

### Fase 3 — Boards e tarefas

**Objetivo:** Na app, o utilizador gere os seus boards Kanban e as tarefas de cada um, e continua a ver o que já carregou quando está sem rede.

**Precisa de:** Fase 2.

- **[3.1] Base de dados Room.** Cache local para boards, tarefas e eventos. *(P0, M)*
- **[3.2] Repositórios de boards e tarefas.** Juntar a API e o Room segundo a abordagem online primeiro. *(P0, M)*
- **[3.3] Ecrã de lista de boards.** Mostrar, criar, renomear e apagar boards. *(P0, S)*
- **[3.4] Ecrã do board Kanban.** Mostrar as tarefas de um board pelas três colunas fixas. *(P0, M)*
- **[3.5] Formulário de tarefa (criar e editar).** Formulário reutilizável, também usado pelo ecrã de confirmação de voz. *(P0, M)*
- **[3.6] Detalhe e remoção de tarefa.** Ver todos os dados de uma tarefa, editar e apagar com confirmação. *(P1, S)*
- **[3.7] Walkthrough da fase 3 (boards e tarefas).** Provar à mão que boards e tarefas funcionam de ponta a ponta, com e sem rede. *(P0, S)*

**Concluída quando:** criar, editar, mover e apagar tarefas funciona contra o backend local; apagar exige sempre confirmação; sem rede, os dados já vistos continuam visíveis; o walkthrough da fase passa.

*Walkthrough:*

1. Entrar com um utilizador de teste → os boards dos dados de exemplo.
2. Criar um board "Escola"; tentar criar outro "escola" → erro de nome repetido.
3. Abrir "Escola", criar uma tarefa com título, prioridade Alta e data limite → aparece em *A fazer*.
4. Tentar guardar uma tarefa sem título → o botão fica desativado e o campo assinalado.
5. Mover a tarefa para *Em curso* e depois para *Concluído*; puxar para atualizar → continua lá.
6. Editar a tarefa e apagar com confirmação; cancelar a primeira vez, confirmar a segunda.
7. Ativar o modo avião → os boards e as tarefas continuam visíveis; criar uma tarefa → mensagem de sem ligação, sem perder o que se escreveu.
8. Apagar o board "Escola" → aviso de que as tarefas também são apagadas.

**Porquê nesta ordem.** O formulário de tarefa é reaproveitado pelo ecrã de confirmação de voz (ADR-0012), por isso tem de existir antes da Fase 5.

### Fase 4 — Calendário e eventos

**Objetivo:** Na app, o utilizador vê o seu calendário mensal e cria, edita e apaga eventos.

**Precisa de:** Fase 2 (pode correr em paralelo com a Fase 3).

- **[4.1] Repositório de eventos.** Juntar a API de eventos e o Room. *(P0, S)*
- **[4.2] Ecrã de calendário.** Vista mensal com os eventos de cada dia. *(P0, M)*
- **[4.3] Formulário de evento (criar e editar).** Formulário reutilizável, também usado pelo ecrã de confirmação de voz. *(P0, M)*
- **[4.4] Detalhe e remoção de evento.** Ver, editar e apagar eventos com confirmação. *(P1, S)*
- **[4.5] Walkthrough da fase 4 (calendário).** Provar à mão que o calendário e os eventos funcionam de ponta a ponta. *(P0, S)*

**Concluída quando:** os eventos aparecem no dia certo; não é possível guardar um evento com fim antes do início; o walkthrough da fase passa.

*Walkthrough:*

1. Abrir o calendário → o mês atual com os eventos de exemplo marcados.
2. Criar um evento amanhã às 15:00 sem hora de fim → fica 15:00–16:00.
3. Tentar um evento com fim às 14:00 → erro junto do campo.
4. Navegar para o mês seguinte e voltar a *Hoje*.
5. Editar o local do evento; apagar com confirmação.

**Porquê nesta ordem.** Tal como o formulário de tarefa, o de evento é reaproveitado pela voz.

### Fase 5 — Voz

**Objetivo:** O utilizador fala um comando, vê o que foi entendido, corrige se for preciso, e a tarefa ou o evento é criado.

**Precisa de:** Fases 3 e 4 (o parser pode começar logo após a Fase 0).

- **[5.1] Criar conta e chave da Groq.** Obter acesso gratuito à API de transcrição. *(P0, XS)*
- **[5.2] Endpoint de transcrição.** Receber o áudio da app e reencaminhá-lo para a Groq. *(P0, M)*
- **[5.3] Permissão do microfone.** Pedir a permissão `RECORD_AUDIO` de forma clara. *(P0, XS)*
- **[5.4] Gravação de áudio.** Gravar o comando de voz com o microfone. *(P0, M)*
- **[5.5] Envio do áudio e receção do texto.** `VoiceRepository` que envia o áudio ao backend e devolve o texto. *(P0, S)*
- **[5.6] Parser: normalização e deteção da ação.** Primeira parte do parser de comandos (Kotlin puro, sem Android). *(P0, S)*
- **[5.7] Parser: extração de campos por palavra-chave.** Extrair os valores de `board:`, `titulo:`, `descricao:`, `prioridade:`, `coluna:`, `data:`, `hora:`, `fim:`, `local:`. *(P0, M)*
- **[5.8] Parser: datas e horas em português.** Reconhecer datas e horas simples com `java.time`. *(P0, M)*
- **[5.9] Testes do parser com transcrições reais.** Validar o parser com frases ditas por pessoas e transcritas pelo Whisper. *(P1, M)*
- **[5.10] Ecrã de confirmação do comando.** Mostrar o que foi entendido e deixar corrigir antes de executar. *(P0, L)*
- **[5.11] Ecrã de ajuda com exemplos de comandos.** Ensinar o formato dos comandos ao utilizador. *(P2, XS)*
- **[5.12] Walkthrough da fase 5 (voz).** Provar à mão que um comando falado cria uma tarefa ou um evento. *(P0, S)*

**Concluída quando:** os testes unitários do parser passam, incluindo os exemplos do ADR-0011; pelo menos 80% dos comandos reais bem formados são interpretados corretamente; nenhum comando é executado sem confirmação; o walkthrough da fase passa num telemóvel físico.

*Walkthrough:*

1. Primeira vez no ecrã de voz → explicação e pedido de permissão do microfone. Recusar → mensagem com o caminho para as definições.
2. Dizer "Cria uma tarefa, board: Pessoal, titulo: estudar arquitetura de software" → confirmação com ação *Criar tarefa*, board Pessoal e o título.
3. Confirmar → abre o board Pessoal com a tarefa nova em *A fazer*.
4. Dizer "Agenda uma reunião para amanhã às 15 horas, titulo: reunião de equipa, board: calendario" → confirmação de evento amanhã 15:00–16:00.
5. Dizer um comando sem título → o campo título aparece assinalado e *Criar* desativado.
6. Dizer um board que não existe → escolher da lista ou criar.
7. Editar o texto transcrito e *Interpretar de novo* → os campos atualizam.
8. Em modo avião, gravar → mensagem de sem ligação.
9. Abrir a ajuda → os exemplos mostrados funcionam quando ditos.

**Porquê nesta ordem.** É a funcionalidade central, mas depende de tudo o resto. O parser é Kotlin puro e pode avançar em paralelo desde o início.

### Fase 6 — Qualidade

**Objetivo:** A app cumpre todas as regras de avaliação da UC: erros claros, usabilidade, código comentado e documentação.

**Precisa de:** Fases 3, 4 e 5.

- **[6.1] Estados de erro, sem rede e servidor a acordar.** Mensagens de erro adequadas em todos os ecrãs, como pedem as regras da UC. *(P0, M)*
- **[6.2] Revisão de usabilidade e acessibilidade.** Rever a app segundo as regras de usabilidade. *(P1, S)*
- **[6.3] Comentários, formatação e referências a código de terceiros.** Cumprir a regra de código formatado e comentado. *(P0, S)*
- **[6.4] README do repositório.** Descrever o projeto para quem o abre no GitHub. *(P1, XS)*
- **[6.5] Teste de ponta a ponta com a lista de regras da UC.** Verificar todas as regras de avaliação antes da entrega. *(P0, S)*

**Concluída quando:** nenhum ecrã fica em branco ou falha sem explicação; todos os requisitos da tabela de ADRs estão verificados; o README permite correr o projeto.

**Porquê nesta ordem.** Agrupa o que só se consegue rever com a app completa.

### Fase 7 — Entrega

**Objetivo:** O backend está alojado no Azure, a app está publicada na Google Play e entregue no e-learning, e o backend fica disponível durante toda a avaliação.

**Precisa de:** Fase 6.

- **[7.1] Deploy no Azure Container Apps com base de dados no Neon.** Pôr o backend acessível na Internet com os créditos do Azure. *(P0, M)*
- **[7.2] Assinatura e builds de release.** Gerar a app assinada para a loja e para o e-learning. *(P0, M)*
- **[7.3] Publicação na Google Play.** Publicar a app com a conta fornecida pelos docentes. *(P0, S)*
- **[7.4] Relatório PDF.** Relatório assinado digitalmente por cada autor. *(P0, S)*
- **[7.5] Disponibilidade durante a avaliação.** Garantir que o backend e os serviços estão sempre disponíveis para avaliação. *(P0, S)*
- **[7.6] Preparar a defesa.** Preparar os 40 minutos de defesa, incluindo alterações de código ao vivo. *(P1, S)*

**Concluída quando:** o URL público do Azure responde em `/actuator/health`; a app está na Google Play; APK, código e relatório PDF entregues no e-learning; o repositório é público; o backend responde no dia da defesa.

**Porquê nesta ordem.** O deploy vem primeiro porque o APK de release e a Google Play precisam do URL público. A revisão da Google Play pode demorar dias, por isso esta fase deve começar com margem antes do prazo.

## Trabalho em paralelo

Com dois membros, há duas frentes que se encontram na Fase 5:

- **Backend:** Fase 1 → tarefas de backend da Fase 2 → [5.1] e [5.2].
- **App:** Fase 0 → tarefas de app da Fase 2 → Fases 3 e 4.
- **Parser** ([5.6] a [5.8]) é Kotlin puro e pode avançar logo após a Fase 0, por quem tiver folga.

Cada membro fica com uma frente, mas ambos fazem tarefas das duas, para os dois saberem explicar todo o projeto na defesa e o GitHub mostrar contributos dos dois lados.

## Deliberadamente fora deste plano

Lembretes e notificações, eventos recorrentes, partilha de boards, colunas configuráveis, integração com o Google Calendar, modo offline com sincronização e interpretação com LLM (ADR-0006, ADR-0008, ADR-0010).

## Riscos em aberto

1. **Deploy só no fim** ([7.1]): os problemas do alojamento aparecem perto da entrega. Antes da Fase 7, correr a imagem do backend no computador com os limites do Azure (backend/README.md, "Alojamento").
2. **Qualidade da transcrição em pt-PT** ([5.9]): gravar comandos reais assim que [5.2] existir, para ajustar o parser cedo.
3. **Login com Google** ([2.4], [2.5], [2.9], [7.2]): depende de configuração externa e das SHA-1. Se o prazo apertar, o login com email cobre a regra da UC e o Google fica para o fim (por isso é P1).
4. **Revisão da Google Play** ([7.3]): pode demorar dias; submeter com margem.
5. **Créditos do Azure** ([7.1], [7.5]): se acabarem ou expirarem, o backend para. Criar um alerta de orçamento e confirmar o saldo antes da avaliação.

## Como julgar este plano

O plano está a funcionar se, no fim de cada fase, qualquer um dos dois membros conseguir pegar num telemóvel e correr o walkthrough sem ajuda. Se uma fase não tiver nada para mostrar num telemóvel, a ordem está errada.
