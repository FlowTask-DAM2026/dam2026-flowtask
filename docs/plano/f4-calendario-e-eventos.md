# F4 · Calendário e eventos

- **Prazo:** 2026-12-23
- **ADRs:** ADR-0008, ADR-0010
- **Objetivo:** Vista de calendário, formulário e gestão de eventos na app.

## T-30 · Repositório de eventos

Labels: `app`, `calendario`

### Objetivo
Juntar a API de eventos e o Room.

### Tarefas
- [ ] Carregar eventos por intervalo (mês visível)
- [ ] Criar, editar e apagar online primeiro

### Critérios de aceitação
- Os eventos já vistos aparecem sem rede

### Depende de
- T-20 (Camada de rede com Retrofit e OkHttp)
- T-24 (Base de dados Room)

## T-31 · Ecrã de calendário

Labels: `app`, `calendario`, `ui`

### Objetivo
Vista mensal com os eventos de cada dia.

### Tarefas
- [ ] Vista mensal com marcação dos dias com eventos e lista dos eventos do dia selecionado
- [ ] Avaliar a biblioteca kizitonwose/Calendar (Compose) antes de fazer à mão; se for usada, referenciar no ecrã Sobre
- [ ] Navegar entre meses e voltar a hoje

### Critérios de aceitação
- Os eventos aparecem no dia certo

### Depende de
- T-30 (Repositório de eventos)

## T-32 · Formulário de evento (criar e editar)

Labels: `app`, `calendario`, `ui`

### Objetivo
Formulário reutilizável, também usado pelo ecrã de confirmação de voz.

### Tarefas
- [ ] Campos: título, data, hora de início, hora de fim, local, descrição (DatePicker e TimePicker Material 3)
- [ ] Hora de fim por omissão = início + 1 hora
- [ ] Validações: obrigatórios, fim depois do início
- [ ] Aceita valores iniciais

### Critérios de aceitação
- Não é possível guardar um evento com fim antes do início

### Depende de
- T-31 (Ecrã de calendário)

## T-33 · Detalhe e remoção de evento

Labels: `app`, `calendario`, `ui`

### Objetivo
Ver, editar e apagar eventos com confirmação.

### Tarefas
- [ ] Detalhe do evento
- [ ] Apagar com diálogo de confirmação

### Critérios de aceitação
- Apagar exige confirmação

### Depende de
- T-32 (Formulário de evento (criar e editar))
