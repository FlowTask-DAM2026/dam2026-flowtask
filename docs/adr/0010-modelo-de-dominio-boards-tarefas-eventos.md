# ADR-0010: Modelo de domínio: boards Kanban, tarefas, calendário e eventos

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

A visão do produto prevê dois tipos de organização: boards Kanban para tarefas e um calendário para eventos e reuniões. É preciso fixar a estrutura e as propriedades de cada elemento antes de desenhar a base de dados, a API e o parser de comandos. A equipa decidiu não incluir extras (sem lembretes nem partilha).

## Opções consideradas

1. Um só board Kanban e um calendário por utilizador.
2. Vários boards Kanban criados livremente pelo utilizador e um só calendário.
3. Boards e calendários múltiplos e partilháveis entre utilizadores.

## Decisão

Cada utilizador tem **vários boards Kanban, criados à vontade**, e **um único calendário**. Nada é partilhado entre utilizadores.

**Board Kanban**
- Nome (obrigatório, único por utilizador, até 50 caracteres).
- Colunas **fixas**: A fazer, Em curso, Concluído.
- Apagar um board apaga as suas tarefas, depois de uma confirmação explícita.
- Um utilizador novo começa com um board "Pessoal", para o primeiro comando de voz funcionar sem configuração.

**Tarefa** (pertence a um board)
- Título (obrigatório, até 100 caracteres).
- Descrição (opcional, até 1000 caracteres).
- Prioridade: Baixa, Média (por omissão) ou Alta.
- Data limite (opcional, não pode estar no passado ao criar).
- Coluna: A fazer (por omissão), Em curso ou Concluído.
- Datas de criação e de atualização, preenchidas pelo backend.

**Evento** (pertence ao calendário do utilizador)
- Título (obrigatório, até 100 caracteres). "Reunião" é apenas um evento; se o comando disser "agenda uma reunião" sem título, o título por omissão é "Reunião".
- Data (obrigatória).
- Hora de início (obrigatória) e hora de fim (opcional; por omissão, 1 hora depois do início; tem de ser posterior ao início).
- Local (opcional, até 100 caracteres).
- Descrição (opcional, até 1000 caracteres).

**Fora de âmbito:** lembretes e notificações, eventos recorrentes, partilha de boards ou eventos, colunas configuráveis, integração com o Google Calendar.

## Consequências

- Positivas: modelo pequeno e fácil de explicar; o calendário único simplifica os comandos (eventos vão sempre para o mesmo sítio); colunas fixas evitam um ecrã de configuração.
- Negativas: utilizadores que queiram colunas próprias ou lembretes não os têm nesta versão.
- Impacto no plano de implementação: tabelas `users`, `boards`, `tasks` e `events` (e `refresh_tokens`, ADR-0007); endpoints REST de CRUD para boards, tarefas e eventos; as mesmas regras de validação na app (com mensagens em português) e no backend; dados de exemplo realistas no seed.
