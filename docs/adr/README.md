# Architecture Decision Records (ADRs) da FlowTask

Cada ficheiro regista uma decisão de arquitetura, com o contexto, as opções consideradas e as consequências. O formato está descrito no [ADR-0001](0001-registar-decisoes-com-adrs.md) e o modelo em [0000-template.md](0000-template.md).

## Índice

| ADR | Decisão | Estado |
|---|---|---|
| [0001](0001-registar-decisoes-com-adrs.md) | Registar as decisões de arquitetura com ADRs | Aceite |
| [0002](0002-app-android-nativa-kotlin-compose.md) | App Android nativa em Kotlin com Jetpack Compose | Aceite |
| [0003](0003-backend-rest-proprio-spring-boot.md) | Backend REST próprio em Spring Boot (Kotlin) | Aceite |
| [0004](0004-alojamento-render-e-neon.md) | Alojamento gratuito no Render e Neon (PostgreSQL) | Aceite |
| [0005](0005-transcricao-de-voz-groq-whisper.md) | Transcrição de voz com Whisper na Groq, através do backend | Aceite |
| [0006](0006-interpretacao-por-palavras-chave.md) | Interpretação com um parser próprio de palavras-chave | Aceite |
| [0007](0007-autenticacao-email-google-jwt.md) | Autenticação com email/password ou Google, com JWT do backend | Aceite |
| [0008](0008-dados-locais-online-primeiro-com-room.md) | Dados locais com Room, online primeiro | Aceite |
| [0009](0009-monorepo-app-e-backend.md) | App e backend no mesmo repositório | Aceite |
| [0010](0010-modelo-de-dominio-boards-tarefas-eventos.md) | Modelo de domínio: boards, tarefas, calendário e eventos | Aceite |
| [0011](0011-formato-dos-comandos-de-voz.md) | Formato dos comandos de voz | Aceite |
| [0012](0012-confirmacao-antes-de-executar.md) | Confirmação antes de executar comandos de voz | Aceite |
| [0013](0013-arquitetura-da-app-mvvm-simples.md) | Arquitetura da app: MVVM simples com bibliotecas Jetpack | Aceite |
| [0014](0014-fluxo-de-trabalho-github-e-entrega.md) | Fluxo de trabalho no GitHub e entrega | Aceite |

## Visão geral

```
[App Android]                                   [Backend Spring Boot @ Render]        [Serviços externos]
 Compose + ViewModels                            REST + Spring Security (JWT)
 Room (cache) + DataStore (tokens)  ── HTTPS ──▶ Boards / Tarefas / Eventos  ───────▶ Neon (PostgreSQL)
 Microfone (MediaRecorder)                       Proxy de transcrição        ───────▶ Groq (Whisper)
 Parser de comandos (Kotlin puro)                Validação de Google ID token ──────▶ Google
```

Fluxo de um comando de voz: gravar áudio → backend → Groq devolve texto → parser na app → ecrã de confirmação → pedido REST ao backend → Room atualizado → UI.

## Requisitos da UC cobertos

| Requisito das regras de DAM | Onde é tratado |
|---|---|
| Desenvolvimento nativo, Kotlin, interface em português | ADR-0002 |
| Componente de hardware com sentido para o tema | Microfone, ADR-0005 |
| API REST que guarda/altera dados, sem Firebase | ADR-0003, ADR-0004 |
| Dados guardados localmente | ADR-0008 |
| Autenticação e controlo de acesso | ADR-0007 |
| Validação na inserção e edição, confirmação de remoções, mensagens de erro | ADR-0010, ADR-0012 |
| Código de terceiros justificado e referenciado; ecrã "Sobre" | ADR-0013, ADR-0014 |
| GitHub com evolução e contributos, repositório público | ADR-0014 |
| Publicação na Google Play, APK, relatório, recursos disponíveis na avaliação | ADR-0004, ADR-0014 |

## Proposta de fases para o plano de implementação

Prazo: início de janeiro de 2027. Cada fase será uma milestone no GitHub Projects.

1. **Fundações:** GitHub Project, labels e milestones; estrutura de pacotes da app (ADR-0013); navegação e tema; ecrã "Sobre"; esqueleto do backend em `backend/` (ADR-0009).
2. **Backend base:** base de dados no Neon, migrações Flyway, entidades e CRUD de boards, tarefas e eventos com validação; deploy no Render (ADR-0003, 0004, 0010).
3. **Autenticação:** registo e login com email, JWT e refresh token, login com Google, controlo de acesso no backend; ecrãs de login e registo na app (ADR-0007).
4. **Boards e tarefas na app:** lista de boards, board Kanban com colunas, formulários de tarefa, cache em Room (ADR-0008, 0010).
5. **Calendário e eventos na app:** vista de calendário, formulário de evento, validações de datas e horas (ADR-0010).
6. **Voz:** permissão e gravação de áudio, endpoint de transcrição, parser com testes unitários, ecrã de confirmação, ecrã de ajuda com exemplos (ADR-0005, 0006, 0011, 0012).
7. **Qualidade:** mensagens de erro, estados sem rede e de backend a acordar, usabilidade, comentários no código, dados de exemplo realistas.
8. **Entrega:** assinatura e publicação na Google Play, APK, relatório PDF com credenciais de teste, verificação da disponibilidade do backend (ADR-0014).
