# Architecture Decision Records (ADRs) da FlowTask

Cada ficheiro regista uma decisão de arquitetura, com o contexto, as opções consideradas e as consequências. O formato está descrito no [ADR-0001](0001-registar-decisoes-com-adrs.md) e o modelo em [0000-template.md](0000-template.md).

## Índice

| ADR | Decisão | Estado |
|---|---|---|
| [0001](0001-registar-decisoes-com-adrs.md) | Registar as decisões de arquitetura com ADRs | Aceite |
| [0002](0002-app-android-nativa-kotlin-compose.md) | App Android nativa em Kotlin com Jetpack Compose | Aceite |
| [0003](0003-backend-rest-proprio-spring-boot.md) | Backend REST próprio em Spring Boot (Kotlin) | Aceite |
| [0004](0004-alojamento-render-e-neon.md) | Alojamento gratuito no Render e Neon (PostgreSQL) | Substituído pelo 0016 |
| [0005](0005-transcricao-de-voz-groq-whisper.md) | Transcrição de voz com Whisper na Groq, através do backend | Aceite |
| [0006](0006-interpretacao-por-palavras-chave.md) | Interpretação com um parser próprio de palavras-chave | Aceite |
| [0007](0007-autenticacao-email-google-jwt.md) | Autenticação com email/password ou Google, com JWT do backend | Aceite |
| [0008](0008-dados-locais-online-primeiro-com-room.md) | Dados locais com Room, online primeiro | Aceite |
| [0009](0009-monorepo-app-e-backend.md) | App e backend no mesmo repositório | Aceite |
| [0010](0010-modelo-de-dominio-boards-tarefas-eventos.md) | Modelo de domínio: boards, tarefas, calendário e eventos | Aceite |
| [0011](0011-formato-dos-comandos-de-voz.md) | Formato dos comandos de voz | Aceite |
| [0012](0012-confirmacao-antes-de-executar.md) | Confirmação antes de executar comandos de voz | Aceite |
| [0013](0013-arquitetura-da-app-mvvm-simples.md) | Arquitetura da app: MVVM simples com bibliotecas Jetpack | Aceite |
| [0014](0014-fluxo-de-trabalho-github-e-entrega.md) | Fluxo de trabalho no GitHub e entrega | Parcialmente substituído pelo 0015 |
| [0015](0015-board-branches-e-pull-requests.md) | Board, branches e pull requests no modelo do Thoth | Aceite |
| [0016](0016-alojamento-azure-container-apps.md) | Alojamento no Azure Container Apps, na fase final | Aceite |

## Visão geral

```
[App Android]                                   [Backend @ Azure Container Apps]      [Serviços externos]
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
| API REST que guarda/altera dados, sem Firebase | ADR-0003, ADR-0016 |
| Dados guardados localmente | ADR-0008 |
| Autenticação e controlo de acesso | ADR-0007 |
| Validação na inserção e edição, confirmação de remoções, mensagens de erro | ADR-0010, ADR-0012 |
| Código de terceiros justificado e referenciado; ecrã "Sobre" | ADR-0013, ADR-0014 |
| GitHub com evolução e contributos, repositório público | ADR-0014, ADR-0015 |
| Publicação na Google Play, APK, relatório, recursos disponíveis na avaliação | ADR-0014, ADR-0016 |

## Plano de implementação

As fases e as tarefas estão no [FlowTask-Plan-1](../plano/FlowTask-Plan-1-implementacao.md). Cada fase é um épico no board do GitHub Projects e cada tarefa `[N.M]` é uma sub-issue desse épico ([ADR-0015](0015-board-branches-e-pull-requests.md)).
