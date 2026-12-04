# Plano de implementação da FlowTask

Este plano transforma as decisões dos [ADRs](../adr/README.md) em trabalho concreto. Cada fase é uma **milestone** no GitHub e cada tarefa (T-01 a T-54) é uma **issue** no board do GitHub Projects. A fonte usada para criar as issues está em [`issues.json`](issues.json).

**Prazo de entrega:** início de janeiro de 2027. As datas abaixo são uma proposta e podem ser ajustadas nas milestones.

## Fases

| Fase | Prazo | Issues | Objetivo |
|---|---|---|---|
| [F0 · Fundações](f0-fundacoes.md) | até 2026-12-08 | 6 | Estrutura da app e do backend, dependências, navegação e ecrã Sobre. |
| [F1 · Backend base](f1-backend-base.md) | até 2026-12-13 | 8 | Base de dados, API REST de boards, tarefas e eventos, deploy no Render com Neon. |
| [F2 · Autenticação](f2-autenticacao.md) | até 2026-12-17 | 9 | Registo, login com email e Google, JWT, controlo de acesso, camada de rede da app. |
| [F3 · Boards e tarefas](f3-boards-e-tarefas.md) | até 2026-12-21 | 6 | Cache Room, lista de boards, board Kanban e formulário de tarefa na app. |
| [F4 · Calendário e eventos](f4-calendario-e-eventos.md) | até 2026-12-23 | 4 | Vista de calendário, formulário e gestão de eventos na app. |
| [F5 · Voz](f5-voz.md) | até 2026-12-30 | 11 | Gravação, transcrição via backend e Groq, parser de comandos e ecrã de confirmação. |
| [F6 · Qualidade](f6-qualidade.md) | até 2027-01-03 | 5 | Erros, estados sem rede, usabilidade, comentários, README e testes finais. |
| [F7 · Entrega](f7-entrega.md) | até 2027-01-06 | 5 | Assinatura, Google Play, APK, relatório e disponibilidade para a avaliação. |

## Trabalho em paralelo

O grupo tem dois membros, por isso o plano está pensado em duas frentes que se encontram na fase de voz:

- **Frente backend** (labels `backend`, `infra`): T-05 → T-06 → T-07 → T-08 → T-10/T-11/T-12 → T-13 → T-16 → T-17 → T-19 → T-34 → T-35.
- **Frente app** (label `app`): T-01 → T-02 → T-03 → T-04 → T-20 → T-21 → T-22 → T-24 → T-25 → T-26 a T-33.
- **Parser** (T-39 a T-41) é Kotlin puro e não depende do backend: pode começar logo após T-01, por quem tiver folga.

A sugestão é que cada membro fique com uma frente, mas que ambos façam issues das duas, para que os dois saibam explicar todo o projeto na defesa e o GitHub mostre contributos dos dois lados.

## Caminho crítico

T-05 → T-07 → T-08 → T-16 → T-17 → T-35 → T-38 → T-43 → T-49 → T-50 → T-51.

Se o backend atrasar, a voz e a entrega atrasam. Os riscos principais são:

1. **Spring Boot em 512 MB no Render** (T-13): fazer o deploy cedo, logo na fase F1, para descobrir problemas de memória a tempo.
2. **Qualidade da transcrição em pt-PT** (T-42): gravar comandos reais assim que T-35 existir, para ajustar o parser cedo.
3. **Login com Google** (T-18, T-23, T-50): depende de configuração externa e das SHA-1; se apertar o tempo, o login com email cobre a regra da UC e o Google pode ficar para o fim.
4. **Publicação na Google Play** (T-51): a revisão da Google pode demorar dias; submeter com margem antes da data de entrega.

## Labels

| Label | Uso |
|---|---|
| `app` | Código da app Android |
| `backend` | Código do backend Spring Boot |
| `infra` | Contas, configuração, deploy, assinatura |
| `docs` | Documentação, README, relatório |
| `ui` | Ecrãs e componentes visuais |
| `auth` | Autenticação e controlo de acesso |
| `kanban` | Boards e tarefas |
| `calendario` | Calendário e eventos |
| `voz` | Gravação e transcrição |
| `parser` | Interpretação dos comandos |
| `testes` | Testes automáticos e manuais |
| `entrega` | Requisitos de entrega da UC |

## Board no GitHub Projects

- **Colunas (Status):** Todo, In Progress, Done.
- **Agrupamento:** por milestone (fase), para ver o progresso de cada fase.
- Cada issue fecha-se com um pull request (`Closes #N`), como definido no [ADR-0014](../adr/0014-fluxo-de-trabalho-github-e-entrega.md).
