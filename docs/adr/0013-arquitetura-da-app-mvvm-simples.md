# ADR-0013: Arquitetura da app: MVVM simples com bibliotecas Jetpack

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

A app precisa de chamar a API REST, guardar uma cache local, navegar entre ecrãs e gravar áudio. A equipa quer usar soluções existentes ("não reinventar a roda"), mas **tem de conseguir explicar todo o código na defesa**, onde pode ter de o alterar ao vivo. As regras de DAM pedem justificação e referência para todo o código de terceiros.

## Opções consideradas

1. Clean Architecture completa (camadas UI, domínio com casos de uso e dados) com Hilt.
2. MVVM simples, com camadas UI e dados, e injeção de dependências manual.
3. Sem arquitetura definida (lógica nas Activities e Composables).

## Decisão

Usamos **MVVM simples, em duas camadas**, seguindo o [guia de arquitetura de apps da Google](https://developer.android.com/topic/architecture), sem a camada de domínio opcional e **sem Hilt**.

- **UI:** ecrãs em Compose; cada ecrã tem um `ViewModel` que expõe um `StateFlow` com o estado do ecrã e recebe eventos do utilizador.
- **Dados:** repositórios (`AuthRepository`, `BoardRepository`, `TaskRepository`, `EventRepository`, `VoiceRepository`) que juntam a API remota e o Room (ADR-0008).
- **Parser de comandos:** classe Kotlin pura, fora das camadas, usada pelo ViewModel do ecrã de voz (ADR-0006).
- **Injeção de dependências manual:** uma classe `AppContainer`, criada na `Application`, que constrói os repositórios uma vez e os entrega aos ViewModels através de uma `ViewModelProvider.Factory`. É o padrão usado nos codelabs oficiais do Android e não precisa de anotações nem geração de código.

**Bibliotecas** (todas gratuitas e de código aberto):

| Biblioteca | Para quê |
|---|---|
| Jetpack Compose + Material 3 | Interface (já no projeto) |
| Navigation Compose | Navegação entre ecrãs |
| Lifecycle ViewModel Compose | ViewModels ligados aos ecrãs |
| Retrofit + OkHttp | Chamadas à API REST e interceptor do token |
| kotlinx.serialization | Conversão de JSON |
| Room | Cache local |
| DataStore + Android Keystore | Tokens e preferências |
| Credential Manager + Google Identity | Login com Google (ADR-0007) |
| Kotlin Coroutines + Flow | Trabalho assíncrono e estado |
| `MediaRecorder` (Android) | Gravação de áudio, sem biblioteca extra |

## Consequências

- Positivas: poucas peças e todas oficiais ou muito usadas; cada ligação entre classes é código visível, o que facilita a explicação na defesa; é fácil passar a Hilt mais tarde se a app crescer.
- Negativas: a injeção manual exige escrever a `AppContainer` e as factories à mão; sem camada de domínio, alguma lógica fica nos ViewModels.
- Impacto no plano de implementação: criar a estrutura de pacotes (`ui/`, `data/remote`, `data/local`, `data/repository`, `parser/`, `di/`); cada biblioteca entra no ecrã "Sobre" e num comentário junto do código onde é usada.
