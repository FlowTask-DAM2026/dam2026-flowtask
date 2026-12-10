# ADR-0014: Fluxo de trabalho no GitHub e entrega

- **Estado:** Parcialmente substituído pelo [ADR-0015](0015-board-branches-e-pull-requests.md) (issues, milestones, branches e pull requests). As regras sobre segredos e entrega continuam em vigor.
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

As regras de DAM obrigam a usar o GitHub para mostrar a evolução do trabalho e o contributo de cada membro (a falta de evidência pode levar a reprovação). O repositório tem de ser público na entrega. A app tem de ser publicada na Google Play com a conta fornecida pelos docentes, e entregue também como APK e com um relatório em PDF. O plano de implementação vai ser gerido num board do GitHub Projects com issues e fases.

## Opções consideradas

1. Todos fazem commit diretamente na `main`.
2. Uma branch por issue, com pull request para a `main`.

## Decisão

- **Uma issue por tarefa** no GitHub Projects, organizada por fases (milestones) e com labels `app`, `backend`, `docs`.
- **Uma branch por issue** (`feat/12-login-email`, `fix/20-erro-transcricao`), com **pull request para a `main`** que fecha a issue (`Closes #12`). O outro membro revê antes de fazer merge sempre que possível.
- **Mensagens de commit** em português, no formato Conventional Commits já usado no repositório (`feat:`, `fix:`, `docs:`, `chore:`, `config:`).
- Cada membro faz commits com a sua própria conta, para o contributo ficar visível.
- **Segredos** (chave da Groq, segredo JWT, URL da base de dados, keystore de assinatura) nunca vão para o repositório; ficam em variáveis de ambiente do Render e em `local.properties`, que já está no `.gitignore`.
- **Entrega:** build de release assinado (`.aab` para a Google Play, `.apk` para o e-learning); o ecrã "Sobre" (curso, UC, ano letivo, autores com número, nome e fotografia, bibliotecas e origem) é obrigatório e acessível a partir do ecrã inicial; o relatório inclui as credenciais dos utilizadores de teste.

## Consequências

- Positivas: o histórico mostra claramente quem fez o quê; cada issue do board tem um pull request associado; os segredos ficam protegidos num repositório público.
- Negativas: abrir pull requests é mais lento do que fazer commit direto, o que pesa num prazo curto.
- Impacto no plano de implementação: criar o GitHub Project, as milestones e as labels antes de começar; a última fase inclui assinatura, publicação na Google Play, APK, relatório e verificação de que o backend está disponível durante a avaliação.
