# ADR-0001: Registar as decisões de arquitetura com ADRs

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

A FlowTask tem várias decisões técnicas em aberto (API externa, transcrição, interpretação de comandos, persistência, autenticação). Estas decisões vão alimentar um plano de implementação e, a partir dele, um board Kanban no GitHub Projects com issues e fases.

As regras de avaliação de DAM exigem que o GitHub mostre a evolução do trabalho e o contributo de cada membro, e a defesa (cerca de 40 minutos) inclui perguntas sobre as escolhas feitas e a justificação do código de terceiros usado.

## Opções consideradas

1. Não documentar decisões (ficam implícitas no código).
2. Um único documento de arquitetura.
3. ADRs: um ficheiro curto por decisão, versionado com o código.

## Decisão

Usamos **ADRs no formato MADR simplificado**, escritos em português (PT-PT), em `docs/adr/`.

- Nome do ficheiro: `NNNN-titulo-em-kebab-case.md`, numerado sequencialmente.
- Secções: Contexto, Opções consideradas, Decisão, Consequências.
- Estados possíveis: Proposto, Aceite, Substituído por ADR-XXXX, Descontinuado.
- Uma decisão aceite não é reescrita: se mudar, cria-se um novo ADR que a substitui.
- O índice está em `docs/adr/README.md` e o modelo em `0000-template.md`.

## Consequências

- Positivas: cada escolha fica justificada por escrito, o que ajuda na defesa e no relatório final; o histórico de decisões fica visível no GitHub.
- Negativas: exige disciplina para manter os ADRs atualizados quando uma decisão muda.
- Impacto no plano de implementação: cada ADR aceite dá origem a uma ou mais issues no GitHub Projects.
