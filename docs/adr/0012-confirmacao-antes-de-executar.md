# ADR-0012: Confirmação antes de executar comandos de voz

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

A transcrição e o parser podem errar ou deixar campos em falta. As regras de DAM exigem validar os dados introduzidos, tanto ao inserir como ao editar, e mostrar mensagens de erro adequadas.

## Opções consideradas

1. Executar logo, sem confirmação, e deixar o utilizador corrigir depois.
2. Mostrar sempre um ecrã de confirmação, editável, antes de executar.
3. Confirmar só quando faltam campos.

## Decisão

Mostramos **sempre um ecrã de confirmação** antes de executar um comando de voz.

- O ecrã mostra o texto transcrito e a ação entendida (criar tarefa ou criar evento), com um formulário já preenchido com os campos reconhecidos.
- Todos os campos são editáveis; é o mesmo formulário usado para criar ou editar manualmente, com as mesmas validações.
- Campos obrigatórios em falta (por exemplo, o título ou a hora de um evento) aparecem assinalados e o botão "Criar" fica desativado até estarem preenchidos.
- Se não for dito nenhum board numa tarefa, usa-se o **último board usado** (ou o board "Pessoal", ADR-0010); se o board dito não existir, o utilizador escolhe um da lista ou cria-o.
- O utilizador pode cancelar, gravar de novo ou confirmar.

## Consequências

- Positivas: nenhum erro de transcrição cria dados errados sem o utilizador ver; reaproveita os formulários manuais; cumpre a regra de validação de dados.
- Negativas: mais um toque por comando, o que torna o fluxo um pouco mais lento.
- Impacto no plano de implementação: os formulários de tarefa e evento são construídos para receber valores iniciais; o "último board usado" é guardado no DataStore.
