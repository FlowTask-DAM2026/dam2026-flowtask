# ADR-0006: Interpretação dos comandos com um parser próprio de palavras-chave

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

Depois de transcrito, o texto tem de ser convertido numa ação: criar uma tarefa num board, ou agendar um evento no calendário. A visão do produto propõe palavras-chave como `board:` e `titulo:` para estruturar os comandos. O orçamento é zero e o prazo é curto.

## Opções consideradas

1. Parser próprio e determinístico, baseado em palavras-chave.
2. Um LLM (OpenAI, Gemini, Claude) que devolve JSON estruturado.
3. Híbrido: parser primeiro, LLM para frases livres.

## Decisão

Usamos um **parser próprio e determinístico de palavras-chave**, sem LLM.

- O parser corre **na app**, em Kotlin puro, sem dependências do Android, para poder ter testes unitários.
- Recebe o texto transcrito e devolve um comando estruturado (ação, board, título e outras propriedades) ou uma lista de campos em falta.
- A transcrição do Whisper pode trazer variações (maiúsculas, acentos, pontuação, "título" com ou sem acento, "dois pontos" escrito por extenso). O parser normaliza o texto antes de procurar as palavras-chave.
- O formato definitivo dos comandos (lista de palavras-chave, datas e horas) está no ADR-0011.

## Consequências

- Positivas: custo zero e sem dependência extra; comportamento previsível e fácil de explicar e testar na defesa; funciona mesmo que o texto seja escrito à mão em vez de falado.
- Negativas: o utilizador tem de seguir um formato; frases livres ("amanhã à tarde") só são entendidas se o parser as suportar explicitamente.
- Impacto no plano de implementação: módulo de parsing com testes unitários extensos; ecrã de confirmação que mostra o que foi entendido e permite corrigir antes de executar.
