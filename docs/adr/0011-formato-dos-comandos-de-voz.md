# ADR-0011: Formato dos comandos de voz

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

O parser de palavras-chave (ADR-0006) precisa de uma gramática definida. O texto vem do Whisper (ADR-0005), que normalmente escreve números em algarismos mas pode variar na pontuação, nos acentos e nas maiúsculas. Os exemplos da visão do produto são:

- "Cria uma tarefa, board: Kanban, titulo: estudar arquitetura de software."
- "Agenda uma reunião para amanhã às 15 horas, titulo: reunião de equipa, board: calendario."

## Opções consideradas

1. Só palavras-chave, sem nenhuma frase livre.
2. Um verbo de ação no início, palavras-chave para os campos, e reconhecimento de datas e horas simples em qualquer parte da frase.
3. Linguagem natural completa.

## Decisão

Usamos a **opção 2**. Um comando tem **uma ação**, seguida de **campos com palavras-chave**.

**1. Normalização** (antes de tudo): minúsculas, remoção de acentos para a comparação (o valor guardado mantém os acentos originais), "dois pontos" escrito por extenso passa a `:`.

**2. Ação** (no início da frase):

| Ação | Expressões reconhecidas |
|---|---|
| Criar tarefa | "cria/criar/nova tarefa", "adiciona/adicionar tarefa" |
| Criar evento | "agenda/agendar/marca/marcar/cria/criar" + "evento" ou "reunião" |

Se não houver ação reconhecida mas existir `board: calendario`, assume-se "criar evento"; se existir outro board, assume-se "criar tarefa".

**3. Campos** (palavra-chave seguida de `:`; o valor vai até à próxima palavra-chave ou ao fim da frase; vírgulas e ponto final no fim do valor são removidos):

| Palavra-chave | Campo | Aplica-se a |
|---|---|---|
| `board:` | Board de destino; `calendario` significa o calendário | Tarefa / evento |
| `titulo:` | Título | Tarefa / evento |
| `descricao:` | Descrição | Tarefa / evento |
| `prioridade:` | baixa, media, alta | Tarefa |
| `coluna:` | a fazer, em curso, concluido | Tarefa |
| `data:` | Data limite (tarefa) ou data (evento) | Tarefa / evento |
| `hora:` | Hora de início | Evento |
| `fim:` | Hora de fim | Evento |
| `local:` | Local | Evento |

O nome do board é comparado sem acentos nem maiúsculas com os boards do utilizador.

**4. Datas e horas**, aceites no valor de `data:`/`hora:`/`fim:` ou em qualquer parte do texto antes das palavras-chave:

- Datas: "hoje", "amanhã", "depois de amanhã", "dia 15" (o próximo dia 15), "15 de dezembro", "15/12", e dias da semana ("segunda", "na sexta") para a próxima ocorrência.
- Horas: "às 15 horas", "15h", "15h30", "15:30", "às 3 da tarde".
- Os cálculos usam `java.time` com o fuso horário do dispositivo; nenhuma biblioteca externa de datas é necessária.

**Exemplos de resultado:**

- "Cria uma tarefa, board: Kanban, titulo: estudar arquitetura de software." → criar tarefa no board "Kanban", título "estudar arquitetura de software".
- "Agenda uma reunião para amanhã às 15 horas, titulo: reunião de equipa, board: calendario." → criar evento amanhã, 15:00 a 16:00, título "reunião de equipa".

## Consequências

- Positivas: gramática curta, fácil de ensinar ao utilizador (pode haver um ecrã de ajuda com exemplos) e de testar com testes unitários.
- Negativas / riscos: frases fora do formato não são entendidas; números por extenso ("quinze horas") só funcionam se forem suportados explicitamente; o Whisper pode transcrever as palavras-chave de forma inesperada, o que deve ser testado cedo com gravações reais.
- Impacto no plano de implementação: o parser é desenvolvido com testes unitários a partir de uma lista de frases reais transcritas; ecrã de ajuda com exemplos de comandos; novas palavras-chave podem ser acrescentadas numa tabela sem mudar a estrutura.
