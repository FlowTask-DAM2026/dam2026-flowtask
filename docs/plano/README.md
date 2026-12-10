# Plano de implementação da FlowTask

- **[FlowTask-Plan-1](FlowTask-Plan-1-implementacao.md):** as 8 fases (0 a 7), as tarefas `[N.M]` de cada uma, a prioridade e o tamanho, os walkthroughs, as dependências e os riscos.
- **[issues.json](issues.json):** a mesma informação no formato usado para criar os épicos e as issues no GitHub. Se o plano mudar, atualiza-se este ficheiro e volta-se a gerar o board.
- **Board:** [FlowTask no GitHub Projects](https://github.com/users/GabrielPuga321/projects/4).

O modelo segue o board *Authentication* do Thoth ([ADR-0015](../adr/0015-board-branches-e-pull-requests.md)):

| No plano | No GitHub |
|---|---|
| Fase N | Issue épica `Fase N — Nome`, label `epic` |
| Tarefa `[N.M]` | Sub-issue do épico, com título `[N.M] Descrição` |
| Prioridade P0/P1/P2 e tamanho XS–L | Campos *Priority* e *Size* do board |
| Dependências | Secção *Dependências* (`Bloqueada por #…`) |
| Prazo de entrega | Milestone *Entrega DAM — janeiro 2027* |

Cada tarefa é feita numa branch `<tipo>/<número-da-issue>-<descrição-curta>` e integrada por um PR que a fecha (`Closes #N`).
