# F3 · Boards e tarefas

- **Prazo:** 2026-12-21
- **ADRs:** ADR-0008, ADR-0010, ADR-0012
- **Objetivo:** Cache Room, lista de boards, board Kanban e formulário de tarefa na app.

## T-24 · Base de dados Room

Labels: `app`

### Objetivo
Cache local para boards, tarefas e eventos.

### Tarefas
- [ ] Entidades e DAOs para boards, tarefas e eventos
- [ ] Consultas que devolvem `Flow`
- [ ] Conversores para datas (`LocalDate`, `LocalTime`) e enums

### Critérios de aceitação
- Os DAOs têm testes simples (ou são verificados num teste instrumentado)

### Depende de
- T-02 (Adicionar dependências base ao version catalog)

## T-25 · Repositórios de boards e tarefas

Labels: `app`, `kanban`

### Objetivo
Juntar a API e o Room segundo a abordagem online primeiro.

### Tarefas
- [ ] A UI lê do Room; `refresh()` vai ao backend e atualiza o Room
- [ ] Criar, editar, mover e apagar vão ao backend primeiro e só depois ao Room
- [ ] Sem rede: devolver erro sem perder o que o utilizador escreveu

### Critérios de aceitação
- Sem rede, os boards e tarefas já vistos continuam visíveis

### Depende de
- T-20 (Camada de rede com Retrofit e OkHttp)
- T-24 (Base de dados Room)

## T-26 · Ecrã de lista de boards

Labels: `app`, `kanban`, `ui`

### Objetivo
Mostrar, criar, renomear e apagar boards.

### Tarefas
- [ ] Lista com número de tarefas por board, puxar para atualizar e estado vazio
- [ ] Diálogo para criar e renomear com validação do nome
- [ ] Apagar com diálogo de confirmação a avisar que as tarefas também são apagadas

### Critérios de aceitação
- Não é possível criar dois boards com o mesmo nome
- Apagar exige confirmação

### Depende de
- T-25 (Repositórios de boards e tarefas)

## T-27 · Ecrã do board Kanban

Labels: `app`, `kanban`, `ui`

### Objetivo
Mostrar as tarefas de um board pelas três colunas fixas.

### Tarefas
- [ ] Colunas A fazer, Em curso e Concluído (tabs ou scroll horizontal)
- [ ] Cartão de tarefa com título, prioridade e data limite
- [ ] Mover tarefa entre colunas (menu no cartão ou arrastar)

### Critérios de aceitação
- Mover uma tarefa reflete-se no backend e depois de atualizar

### Depende de
- T-25 (Repositórios de boards e tarefas)

## T-28 · Formulário de tarefa (criar e editar)

Labels: `app`, `kanban`, `ui`

### Objetivo
Formulário reutilizável, também usado pelo ecrã de confirmação de voz.

### Tarefas
- [ ] Campos: board, título, descrição, prioridade, data limite (DatePicker Material 3), coluna
- [ ] Aceita valores iniciais (para o fluxo de voz)
- [ ] Validações iguais às do backend, com mensagens junto de cada campo
- [ ] Botão guardar desativado enquanto houver erros

### Critérios de aceitação
- Criar e editar funcionam e rejeitam dados inválidos

### Depende de
- T-27 (Ecrã do board Kanban)

## T-29 · Detalhe e remoção de tarefa

Labels: `app`, `kanban`, `ui`

### Objetivo
Ver todos os dados de uma tarefa, editar e apagar com confirmação.

### Tarefas
- [ ] Ecrã ou bottom sheet de detalhe
- [ ] Apagar com diálogo de confirmação

### Critérios de aceitação
- Apagar exige confirmação e a tarefa desaparece do board

### Depende de
- T-28 (Formulário de tarefa (criar e editar))
