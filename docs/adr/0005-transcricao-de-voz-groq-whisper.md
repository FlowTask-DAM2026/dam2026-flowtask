# ADR-0005: Transcrição de voz com Whisper na Groq, através do backend

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

A funcionalidade central da FlowTask é transformar fala em ações. O projeto obriga a usar uma API externa, em especial para o processamento de voz. As regras de DAM exigem o uso de um componente de hardware que faça sentido para o tema: aqui é o **microfone**. O orçamento é zero, mesmo que a qualidade não seja a melhor.

## Opções consideradas

1. Reconhecimento de voz do próprio Android (`SpeechRecognizer`): grátis e sem chave, mas não é uma API externa da equipa e a qualidade em pt-PT varia por dispositivo.
2. Groq, modelos Whisper (`whisper-large-v3-turbo` e `whisper-large-v3`): plano grátis sem cartão, com cerca de 2000 pedidos por dia e 8 horas de áudio por dia, ficheiros até 25 MB, endpoint compatível com a API da OpenAI e parâmetro `language=pt`.
3. Deepgram ou AssemblyAI: créditos iniciais gratuitos, mas que acabam.
4. Google Cloud Speech-to-Text ou Azure: exigem conta com faturação.

## Decisão

Usamos a **API de transcrição da Groq com o modelo Whisper**, sempre **através do backend**:

1. A app grava o áudio com o microfone (`MediaRecorder`, formato m4a/AAC, máximo de cerca de 30 segundos por comando).
2. A app envia o áudio por `multipart/form-data` para o backend (`POST /api/voice/transcribe`), com o token do utilizador.
3. O backend reencaminha para `https://api.groq.com/openai/v1/audio/transcriptions` com `model=whisper-large-v3-turbo` e `language=pt`, usando a chave guardada numa variável de ambiente.
4. O backend devolve o texto transcrito à app, que o interpreta (ver ADR-0006).

O modelo é configurável no backend, para se poder trocar para `whisper-large-v3` se a precisão em pt-PT não for suficiente.

## Consequências

- Positivas: custo zero; transcrição de boa qualidade em português; a chave nunca fica na APK; só o backend precisa de mudar se trocarmos de fornecedor.
- Negativas / riscos:
  - Dependência de um serviço externo gratuito cujos limites podem mudar.
  - Latência maior (gravação, envio para o backend, envio para a Groq).
  - O áudio do utilizador sai do dispositivo, o que deve ser dito numa nota de privacidade na app.
- Impacto no plano de implementação: permissão `RECORD_AUDIO` com pedido em tempo de execução e mensagem a explicar o porquê; ecrã de gravação com indicador visual; endpoint de transcrição no backend; tratamento de erros (sem rede, limite atingido, áudio vazio). O texto transcrito deve poder ser editado antes de ser interpretado.
