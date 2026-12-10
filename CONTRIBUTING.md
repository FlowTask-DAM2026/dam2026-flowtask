# Como contribuir para a FlowTask

Resumo prático do fluxo de trabalho. As regras completas e a justificação estão no [ADR-0015](docs/adr/0015-board-branches-e-pull-requests.md) (board, branches e pull requests). As regras sobre segredos e entrega continuam no [ADR-0014](docs/adr/0014-fluxo-de-trabalho-github-e-entrega.md).

## Branches

GitHub Flow: a única branch permanente é a `main`, que compila sempre e tem os testes verdes. Todo o trabalho é feito em branches curtas, criadas a partir da `main` e integradas por pull request. Ninguém faz push direto para a `main`.

```
<tipo>/<número-da-issue>-<descrição-curta>
```

| Tipo | Para quê | Exemplo |
|---|---|---|
| `feat/` | Tarefa do board que acrescenta ou muda comportamento | `feat/22-login-register-screens` |
| `fix/` | Correção de um erro em código que já está na `main` | `fix/40-keyword-without-colon` |
| `chore/` | Build, dependências, infraestrutura, CI, testes; sem mudar comportamento | `chore/2-base-dependencies` |
| `docs/` | Só documentação, README ou comentários | `docs/48-repository-readme` |

- A descrição curta é em **inglês**, em `kebab-case`, com 3 a 5 palavras.
- Uma issue = uma branch = um pull request. Trabalho sem issue (raro, sobretudo `chore/` e `docs/`) omite o número: `chore/ignore-ide-files`.
- Não há branches por fase nem `develop`, `release/` ou `hotfix/`: uma fase é um épico no board.

## Passo a passo

1. Escolher **uma** tarefa do board e passá-la para *In progress*.
2. Criar a branch a partir da `main` atualizada:
   ```sh
   git switch main && git pull
   git switch -c feat/10-boards-api
   ```
3. Fazer commits pequenos, com testes, em português, no formato Conventional Commits:
   ```
   feat: adicionar API REST de boards
   fix: aceitar palavra-chave sem dois pontos
   chore: atualizar dependências
   docs: documentar arranque do backend
   ```
4. Manter a branch atualizada com rebase sobre a `main`. `--force-with-lease` só na própria branch, nunca na `main`:
   ```sh
   git fetch && git rebase origin/main
   git push --force-with-lease
   ```
5. Abrir o pull request quando os critérios de aceitação estiverem cumpridos, com o [template](.github/pull_request_template.md):
   - **Título:** a tarefa, por exemplo `[1.4] API REST de boards`.
   - **Descrição:** o que mudou, como foi testado e `Closes #N`, para o board se atualizar sozinho.
6. O outro membro revê. Se não estiver disponível, o autor lê o diff completo no GitHub antes do merge.
7. **Squash merge** para a `main` e apagar a branch.

## Tarefas que dependem de outras

Quando uma tarefa está bloqueada por outra que ainda não foi integrada (por exemplo, #2 bloqueada por #1), a branch nova pode partir da branch da dependência. O pull request só é integrado depois de mudar o destino para a `main`, quando a dependência já lá estiver.

Como o squash merge cria um commit novo na `main`, a branch dependente tem de ser reposicionada antes de mudar de destino:

```sh
git fetch
git rebase --onto origin/main feat/1-package-structure-appcontainer chore/2-base-dependencies
git push --force-with-lease
```

## Segredos

Chaves, palavras-passe, o ficheiro `.env` e a keystore de assinatura nunca vão para o repositório (ADR-0014). Ver [backend/README.md](backend/README.md#configuração-e-segredos).
