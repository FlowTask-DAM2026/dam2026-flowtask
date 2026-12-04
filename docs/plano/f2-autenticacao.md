# F2 · Autenticação

- **Prazo:** 2026-12-17
- **ADRs:** ADR-0007, ADR-0013
- **Objetivo:** Registo, login com email e Google, JWT, controlo de acesso, camada de rede da app.

## T-15 · Testes de integração da API

Labels: `backend`, `testes`

### Objetivo
Garantir que validação e controlo de acesso funcionam.

### Tarefas
- [ ] Testes com MockMvc (ou WebTestClient) para boards, tarefas e eventos
- [ ] Casos: dados inválidos, recurso de outro utilizador, sem autenticação

### Critérios de aceitação
- `./gradlew test` passa no backend

### Depende de
- T-11 (API REST de tarefas)
- T-12 (API REST de eventos)
- T-17 (Spring Security e controlo de acesso)

## T-16 · Registo e login com email e password

Labels: `backend`, `auth`

### Objetivo
Endpoints de autenticação com tokens emitidos pelo backend.

### Tarefas
- [ ] `POST /api/auth/registo`, `/login`, `/refresh`, `/logout`
- [ ] Passwords com BCrypt; validação de email e password com pelo menos 8 caracteres
- [ ] Access token JWT de curta duração (ex.: 15 min) e refresh token guardado na base de dados (ex.: 30 dias), revogado no logout
- [ ] Criar o board "Pessoal" no registo

### Critérios de aceitação
- Registo com email repetido devolve 409
- Refresh com token revogado devolve 401

### Depende de
- T-08 (Entidades JPA e repositórios)
- T-09 (Tratamento de erros uniforme)

## T-17 · Spring Security e controlo de acesso

Labels: `backend`, `auth`

### Objetivo
Proteger todas as rotas e garantir que cada utilizador só acede aos seus recursos.

### Tarefas
- [ ] Validação do JWT com o OAuth2 Resource Server (chave HMAC a partir de `JWT_SECRET`)
- [ ] Rotas públicas: `/api/auth/**` e `/actuator/health`; o resto exige token
- [ ] Obter o utilizador atual a partir do token em todos os serviços

### Critérios de aceitação
- Pedido sem token devolve 401; pedido a recurso de outro utilizador devolve 404

### Depende de
- T-16 (Registo e login com email e password)

## T-18 · Configurar OAuth no Google Cloud Console

Labels: `infra`, `auth`

### Objetivo
Criar as credenciais necessárias para o login com Google.

### Tarefas
- [ ] Criar projeto no Google Cloud Console e configurar o ecrã de consentimento
- [ ] Client ID do tipo Web (usado como `serverClientId` e audience no backend)
- [ ] Client ID Android com o package `pt.uptomar.dam2026.flowtask` e SHA-1 de debug de cada membro
- [ ] Mais tarde, juntar a SHA-1 da chave de assinatura da Google Play (T-50)

### Critérios de aceitação
- Os client IDs estão guardados como variáveis (não no código público)

## T-19 · Login com Google no backend

Labels: `backend`, `auth`

### Objetivo
Validar o ID token da Google e devolver o JWT da FlowTask.

### Tarefas
- [ ] `POST /api/auth/google` com o ID token
- [ ] Validar assinatura, emissor e audience (`GOOGLE_CLIENT_ID`) com as chaves públicas da Google
- [ ] Criar o utilizador se não existir ou associá-lo pelo email; devolver access e refresh token

### Critérios de aceitação
- Um token inválido ou de outro client devolve 401

### Depende de
- T-16 (Registo e login com email e password)
- T-18 (Configurar OAuth no Google Cloud Console)

## T-20 · Camada de rede com Retrofit e OkHttp

Labels: `app`

### Objetivo
Cliente HTTP para o backend com tratamento de tokens e erros.

### Tarefas
- [ ] Interfaces Retrofit para auth, boards, tarefas, eventos e voz
- [ ] Interceptor que junta `Authorization: Bearer` e `Authenticator` que renova o token com o refresh token
- [ ] Timeouts generosos (ex.: 60 s) por causa do backend a acordar
- [ ] Converter o JSON de erro do backend numa classe de erro com mensagem em português
- [ ] URL do backend em `BuildConfig` (debug local, release Render)

### Critérios de aceitação
- Um token expirado é renovado sem o utilizador perceber
- Sem rede, a camada devolve um erro tratável

### Depende de
- T-02 (Adicionar dependências base ao version catalog)
- T-16 (Registo e login com email e password)

## T-21 · Guardar a sessão em segurança

Labels: `app`, `auth`

### Objetivo
Guardar tokens e preferências com DataStore e Android Keystore.

### Tarefas
- [ ] `SessionStore` com DataStore e encriptação por chave do Keystore
- [ ] Guardar também o "último board usado" (ADR-0012)
- [ ] Logout: revogar no backend, apagar tokens e limpar a cache Room

### Critérios de aceitação
- Fechar e abrir a app mantém a sessão; o logout leva ao ecrã de login

### Depende de
- T-20 (Camada de rede com Retrofit e OkHttp)

## T-22 · Ecrãs de login e registo

Labels: `app`, `auth`, `ui`

### Objetivo
Permitir entrar e criar conta com email e password.

### Tarefas
- [ ] Formulários com validação: email válido, password com pelo menos 8 caracteres, confirmar password
- [ ] Mensagens de erro do backend mostradas junto do campo ou numa snackbar
- [ ] Indicador de carregamento com texto "A ligar ao servidor..." no primeiro pedido
- [ ] Redirecionar para os boards se já existir sessão

### Critérios de aceitação
- Não é possível submeter dados inválidos
- Os erros são claros e em português

### Depende de
- T-03 (Navegação e esqueleto dos ecrãs)
- T-21 (Guardar a sessão em segurança)

## T-23 · Login com Google na app

Labels: `app`, `auth`

### Objetivo
Botão "Entrar com Google" usando o Credential Manager.

### Tarefas
- [ ] `GetSignInWithGoogleOption` com o client ID Web como `serverClientId`
- [ ] Enviar o ID token para `/api/auth/google` e guardar a sessão
- [ ] Tratar cancelamento e falta de contas Google no dispositivo

### Critérios de aceitação
- É possível entrar com uma conta Google num dispositivo real

### Depende de
- T-19 (Login com Google no backend)
- T-22 (Ecrãs de login e registo)
