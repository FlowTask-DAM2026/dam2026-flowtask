# ADR-0015: Board, branches e pull requests no modelo do Thoth

- **Estado:** Aceite
- **Data:** 2026-12-05
- **Decisores:** Equipa FlowTask
- **Substitui parcialmente:** ADR-0014 (as partes sobre issues, milestones, branches e pull requests)

## Contexto

O ADR-0014 definiu uma issue por tarefa, uma milestone por fase e branches `feat/12-login-email`. A equipa já usa no projeto Thoth um modelo que funciona bem (o board *Authentication*, com fases como épicos e tarefas `[N.M]` como sub-issues, e o GitHub Flow descrito no `BACKEND.md` do Thoth), e quer usar o mesmo na FlowTask para não ter duas formas de trabalhar.

## Opções consideradas

1. Manter o ADR-0014: milestones por fase e branches livres.
2. Usar o modelo do Thoth: épicos por fase, tarefas `[N.M]`, campos de prioridade e tamanho no board, GitHub Flow com squash merge.

## Decisão

Usamos o **modelo do Thoth**.

### Board

- O plano é o [FlowTask-Plan-1](../plano/FlowTask-Plan-1-implementacao.md). Cada **fase** é uma issue **épica** (`Fase N — Nome`, label `epic`) e as suas **tarefas** são **sub-issues** com o título `[N.M] Descrição`.
- O corpo de cada tarefa segue sempre a mesma estrutura: cabeçalho (tarefa, épico, prioridade, tamanho, fonte), Contexto, Âmbito, Critérios de aceitação, Dependências (`Bloqueada por #…`), Referências e Definição de pronto.
- O board tem os campos **Status**, **Prioridade** (P0, P1, P2) e **Tamanho** (XS, S, M, L).
- Uma única milestone marca a data de entrega da UC; as fases não são milestones.
- A última tarefa de cada fase da app é um **walkthrough** manual no emulador e num telemóvel físico.

### Branches

**GitHub Flow:** uma branch permanente, `main`, e branches curtas integradas por pull request.

| Tipo | Para quê | Criada a partir de | Integrada em | Apagada |
|---|---|---|---|---|
| `main` | Trabalho integrado: compila sempre, testes verdes | — | — | Nunca |
| `feat/` | Uma tarefa do board que acrescenta ou muda comportamento | `main` | `main` via PR | Logo após o merge |
| `fix/` | Correção de um erro em código já na `main` | `main` | `main` via PR | Logo após o merge |
| `chore/` | Build, dependências, infraestrutura, testes; sem mudar comportamento | `main` | `main` via PR | Logo após o merge |
| `docs/` | Documentação, README ou comentários apenas | `main` | `main` via PR | Logo após o merge |

Nome: `<tipo>/<número-da-issue>-<descrição-curta>`, em `kebab-case`, em inglês, com 3 a 5 palavras. Trabalho sem issue omite o número. Exemplos:

```
feat/10-boards-api
feat/22-login-register-screens
chore/2-base-dependencies
docs/adrs
```

Não há branches por fase, por módulo nem `develop`, `release/` ou `hotfix/`. Uma fase é um épico no board, não uma branch.

### Fluxo de trabalho

1. Escolher **uma** tarefa do board (uma issue = uma branch = um PR) e passá-la para *In progress*.
2. Criar a branch a partir de uma `main` atualizada (`git switch main && git pull`, depois `git switch -c feat/10-boards-api`).
3. Fazer commits pequenos com testes, no formato Conventional Commits em português (`feat:`, `fix:`, `chore:`, `docs:`).
4. Manter a branch atualizada com rebase sobre a `main` (`git fetch && git rebase origin/main`; `git push --force-with-lease` só na própria branch). Nunca reescrever a `main`.
5. Abrir o PR quando os critérios de aceitação estiverem cumpridos, com o [modelo de PR](../../.github/pull_request_template.md).
6. **Squash merge** para a `main` e apagar a branch.

### Regras dos pull requests

- Toda a alteração chega à `main` por PR. Sem push direto (regra da equipa, mesmo sem proteção de branch).
- **Título:** a tarefa, por exemplo `[1.4] API REST de boards`.
- **Descrição:** o que mudou, como foi testado e `Closes #N`, para o board se atualizar sozinho.
- **Revisão:** o outro membro revê. Se não estiver disponível, o autor lê o diff completo no GitHub antes do merge.
- Um PR é integrado na `main`, nunca noutra branch de funcionalidade. Se uma tarefa depende de outra ainda não integrada, o segundo PR muda de destino para a `main` depois de o primeiro ser integrado.
- Mudanças no contrato da API são assinaladas na descrição do PR.

## Consequências

- Positivas: a mesma forma de trabalhar nos dois projetos da equipa; a `main` lê-se como o board (um commit por tarefa, com o número do PR); o progresso de cada fase vê-se no épico; o contributo de cada membro fica visível nos PRs.
- Negativas: mais cerimónia por tarefa do que commits diretos, num prazo curto; o squash merge esconde os commits intermédios na `main`.
- Impacto no plano de implementação: as issues passam a seguir o formato `[N.M]` com épicos por fase; o modelo de PR fica em `.github/pull_request_template.md`.
