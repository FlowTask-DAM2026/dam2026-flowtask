# F6 · Qualidade

- **Prazo:** 2027-01-03
- **ADRs:** ADR-0012, ADR-0013
- **Objetivo:** Erros, estados sem rede, usabilidade, comentários, README e testes finais.

## T-45 · Estados de erro, sem rede e servidor a acordar

Labels: `app`, `ui`

### Objetivo
Mensagens de erro adequadas em todos os ecrãs, como pedem as regras da UC.

### Tarefas
- [ ] Componente comum para carregamento, erro com botão tentar de novo e estado vazio
- [ ] Aviso quando se está sem rede a ver dados em cache
- [ ] Mensagem específica quando o servidor demora a responder

### Critérios de aceitação
- Nenhum ecrã fica em branco ou falha sem explicação

### Depende de
- T-26 (Ecrã de lista de boards)
- T-31 (Ecrã de calendário)
- T-43 (Ecrã de confirmação do comando)

## T-46 · Revisão de usabilidade e acessibilidade

Labels: `app`, `ui`

### Objetivo
Rever a app segundo as regras de usabilidade.

### Tarefas
- [ ] Todos os textos em português e em `strings.xml`
- [ ] `contentDescription` em ícones e botões, áreas de toque de 48 dp
- [ ] Tema claro e escuro
- [ ] Ícone da app e nome

### Critérios de aceitação
- Revisão feita pelos dois membros com uma lista de verificação

### Depende de
- T-45 (Estados de erro, sem rede e servidor a acordar)

## T-47 · Comentários, formatação e referências a código de terceiros

Labels: `app`, `backend`, `docs`

### Objetivo
Cumprir a regra de código formatado e comentado.

### Tarefas
- [ ] KDoc nas classes públicas (ViewModels, repositórios, parser, controllers, serviços)
- [ ] Formatação consistente (ktlint ou o formatador do IDE)
- [ ] Comentário com origem junto de qualquer código ou biblioteca de terceiros

### Critérios de aceitação
- Cada ficheiro tem comentários que explicam o que faz

## T-48 · README do repositório

Labels: `docs`

### Objetivo
Descrever o projeto para quem o abre no GitHub.

### Tarefas
- [ ] Descrição, capturas de ecrã, arquitetura (link para os ADRs)
- [ ] Como correr a app e o backend localmente
- [ ] Autores

### Critérios de aceitação
- Um colega consegue correr o projeto seguindo o README

## T-49 · Teste de ponta a ponta com a lista de regras da UC

Labels: `testes`

### Objetivo
Verificar todas as regras de avaliação antes da entrega.

### Tarefas
- [ ] Percorrer a tabela "Requisitos da UC cobertos" em `docs/adr/README.md`
- [ ] Testar num dispositivo real com o backend de produção
- [ ] Abrir issues para o que falhar

### Critérios de aceitação
- Todos os requisitos estão cumpridos e verificados

### Depende de
- T-45 (Estados de erro, sem rede e servidor a acordar)
- T-46 (Revisão de usabilidade e acessibilidade)
