## Issue

Closes #
<!-- Escreve o número da issue depois do # (ex.: Closes #12). O GitHub transforma-o num link para o cartão do board e fecha a issue quando o PR for integrado. Para várias issues, repete a linha. Se o PR só está relacionado com uma issue e não a deve fechar, usa "Refs #". -->

## Detalhes do PR

[Descrição breve das alterações, detalhes de implementação e considerações relevantes.]

<!-- Se este PR muda o contrato da API (pedidos ou respostas de que a app depende), diz aqui o que mudou. Se depende de outro PR, coloca o link: os dois são integrados juntos, nunca um antes do outro. -->

## Testes

- [ ] Testes adicionados ou atualizados para verificar que a tarefa funciona como esperado
- [ ] Os casos limite relevantes estão cobertos
- [ ] Todos os testes passam (`./gradlew test` na raiz para a app, e em `backend/` para o backend)
- [ ] Testado no emulador Android e num telemóvel físico (se mexe na app)

## Checklist do autor

- [ ] Comentários ou documentação adicionados onde é preciso explicar a implementação
- [ ] Não há alterações desnecessárias
- [ ] O código segue as convenções do projeto (nome da branch, commits, formatação)
- [ ] Todos os textos que o utilizador lê estão em português (PT-PT), em `strings.xml`
- [ ] Bibliotecas ou código de terceiros novos estão no ecrã Sobre e referenciados junto do código
- [ ] Nenhum segredo (chaves, passwords, keystore) foi incluído
- [ ] Não foram introduzidos problemas conhecidos nem TODOs
