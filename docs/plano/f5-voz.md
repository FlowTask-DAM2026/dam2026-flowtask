# F5 · Voz

- **Prazo:** 2026-12-30
- **ADRs:** ADR-0005, ADR-0006, ADR-0011, ADR-0012
- **Objetivo:** Gravação, transcrição via backend e Groq, parser de comandos e ecrã de confirmação.

## T-34 · Criar conta e chave da Groq

Labels: `infra`, `voz`

### Objetivo
Obter acesso gratuito à API de transcrição.

### Tarefas
- [ ] Criar conta em console.groq.com (plano grátis, sem cartão)
- [ ] Gerar a chave e guardá-la em `GROQ_API_KEY` no Render e no `.env` local
- [ ] Testar com `curl` um áudio em português e `language=pt`

### Critérios de aceitação
- O `curl` devolve o texto transcrito

## T-35 · Endpoint de transcrição

Labels: `backend`, `voz`

### Objetivo
Receber o áudio da app e reencaminhá-lo para a Groq.

### Tarefas
- [ ] `POST /api/voice/transcribe` com `multipart/form-data` (campo `audio`), autenticado
- [ ] Limite de tamanho (ex.: 5 MB) e tipos aceites (m4a, webm, wav)
- [ ] Chamar `https://api.groq.com/openai/v1/audio/transcriptions` com `model` configurável (por omissão `whisper-large-v3-turbo`) e `language=pt`
- [ ] Mapear erros: limite da Groq (429), falha externa (502), áudio vazio (400)

### Critérios de aceitação
- Um áudio de teste devolve `{ "texto": ... }`
- A chave nunca aparece em respostas ou logs

### Depende de
- T-17 (Spring Security e controlo de acesso)
- T-34 (Criar conta e chave da Groq)

## T-36 · Permissão do microfone

Labels: `app`, `voz`

### Objetivo
Pedir a permissão `RECORD_AUDIO` de forma clara.

### Tarefas
- [ ] Declarar a permissão no manifest
- [ ] Explicar porque é precisa antes de pedir
- [ ] Tratar recusa e recusa permanente (abrir as definições)

### Critérios de aceitação
- Sem permissão, a app explica o que fazer e não falha

### Depende de
- T-03 (Navegação e esqueleto dos ecrãs)

## T-37 · Gravação de áudio

Labels: `app`, `voz`, `ui`

### Objetivo
Gravar o comando de voz com o microfone.

### Tarefas
- [ ] `MediaRecorder` em AAC/m4a para um ficheiro na cache
- [ ] Ecrã de voz com botão gravar/parar, indicador de gravação e tempo
- [ ] Paragem automática aos 30 segundos
- [ ] Apagar o ficheiro depois do envio

### Critérios de aceitação
- É possível gravar e ouvir/enviar um comando num dispositivo real

### Depende de
- T-36 (Permissão do microfone)

## T-38 · Envio do áudio e receção do texto

Labels: `app`, `voz`

### Objetivo
`VoiceRepository` que envia o áudio ao backend e devolve o texto.

### Tarefas
- [ ] Pedido multipart para `/api/voice/transcribe`
- [ ] Estados: a enviar, a transcrever, erro
- [ ] Mensagens para sem rede, limite atingido e áudio sem fala

### Critérios de aceitação
- O texto transcrito aparece no ecrã depois de gravar

### Depende de
- T-20 (Camada de rede com Retrofit e OkHttp)
- T-35 (Endpoint de transcrição)
- T-37 (Gravação de áudio)

## T-39 · Parser: normalização e deteção da ação

Labels: `app`, `voz`, `parser`

### Objetivo
Primeira parte do parser de comandos (Kotlin puro, sem Android).

### Tarefas
- [ ] Normalizar: minúsculas, sem acentos para comparação, "dois pontos" para `:`
- [ ] Detetar a ação: criar tarefa ou criar evento (tabela do ADR-0011)
- [ ] Inferir a ação pelo board quando não há verbo

### Critérios de aceitação
- Testes unitários para cada expressão de ação do ADR-0011

### Depende de
- T-01 (Estrutura de pacotes e AppContainer)

## T-40 · Parser: extração de campos por palavra-chave

Labels: `app`, `voz`, `parser`

### Objetivo
Extrair os valores de `board:`, `titulo:`, `descricao:`, `prioridade:`, `coluna:`, `data:`, `hora:`, `fim:`, `local:`.

### Tarefas
- [ ] Segmentar o texto pelas palavras-chave; o valor vai até à próxima palavra-chave
- [ ] Remover pontuação no fim do valor e manter os acentos originais
- [ ] Tabela de palavras-chave fácil de alargar
- [ ] Devolver comando estruturado e lista de campos em falta

### Critérios de aceitação
- Os dois exemplos do ADR-0011 produzem o resultado esperado

### Depende de
- T-39 (Parser: normalização e deteção da ação)

## T-41 · Parser: datas e horas em português

Labels: `app`, `voz`, `parser`

### Objetivo
Reconhecer datas e horas simples com `java.time`.

### Tarefas
- [ ] Datas: hoje, amanhã, depois de amanhã, dia 15, 15 de dezembro, 15/12, dias da semana
- [ ] Horas: às 15 horas, 15h, 15h30, 15:30, às 3 da tarde
- [ ] Procurar dentro de `data:`/`hora:`/`fim:` e no texto livre antes das palavras-chave
- [ ] Data de referência injetável para os testes

### Critérios de aceitação
- Testes unitários com data de referência fixa para cada formato

### Depende de
- T-40 (Parser: extração de campos por palavra-chave)

## T-42 · Testes do parser com transcrições reais

Labels: `app`, `testes`, `parser`

### Objetivo
Validar o parser com frases ditas por pessoas e transcritas pelo Whisper.

### Tarefas
- [ ] Gravar pelo menos 20 comandos (os dois membros, sotaques e ritmos diferentes)
- [ ] Guardar as transcrições como casos de teste
- [ ] Ajustar a normalização às variações encontradas

### Critérios de aceitação
- Pelo menos 80% dos comandos bem formados são interpretados corretamente

### Depende de
- T-38 (Envio do áudio e receção do texto)
- T-41 (Parser: datas e horas em português)

## T-43 · Ecrã de confirmação do comando

Labels: `app`, `voz`, `ui`

### Objetivo
Mostrar o que foi entendido e deixar corrigir antes de executar.

### Tarefas
- [ ] Texto transcrito editável, com botão para interpretar de novo
- [ ] Ação entendida e formulário de tarefa (T-28) ou evento (T-32) pré-preenchido
- [ ] Campos em falta assinalados; board por omissão = último usado ou "Pessoal"
- [ ] Board inexistente: escolher da lista ou criar
- [ ] Botões cancelar, gravar de novo e criar

### Critérios de aceitação
- Nenhum comando é executado sem confirmação
- Após criar, a app abre o board ou o dia do calendário com o novo item

### Depende de
- T-28 (Formulário de tarefa (criar e editar))
- T-32 (Formulário de evento (criar e editar))
- T-38 (Envio do áudio e receção do texto)
- T-40 (Parser: extração de campos por palavra-chave)

## T-44 · Ecrã de ajuda com exemplos de comandos

Labels: `app`, `voz`, `ui`

### Objetivo
Ensinar o formato dos comandos ao utilizador.

### Tarefas
- [ ] Lista de palavras-chave e exemplos do ADR-0011
- [ ] Acessível a partir do ecrã de voz

### Critérios de aceitação
- Os exemplos mostrados funcionam quando ditos

### Depende de
- T-03 (Navegação e esqueleto dos ecrãs)
