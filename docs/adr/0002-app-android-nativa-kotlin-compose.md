# ADR-0002: App Android nativa em Kotlin com Jetpack Compose

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

As regras de DAM exigem desenvolvimento em modo nativo, recomendam Kotlin e o Android Studio, e obrigam a publicar a app na Google Play. O projeto já foi criado a partir do template do Android Studio com Kotlin 2.2, Jetpack Compose, Material 3, AGP 9.5, `minSdk 29` e `targetSdk 37`, com o pacote `pt.uptomar.dam2026.flowtask`.

## Opções consideradas

1. Kotlin com Jetpack Compose (UI declarativa).
2. Kotlin com Views e XML (UI clássica).
3. Multiplataforma (Flutter, React Native, Kotlin Multiplatform).

## Decisão

Mantemos a **app Android nativa em Kotlin com Jetpack Compose e Material 3**, tal como o projeto foi criado.

- `minSdk 29` (Android 10) mantém-se: cobre a grande maioria dos dispositivos e simplifica permissões e armazenamento.
- A interface é toda em português, como exigem as regras. Os textos ficam em `strings.xml` para facilitar outras línguas no futuro.

## Consequências

- Positivas: segue diretamente as recomendações da UC; Compose é o padrão atual do Android e reduz código de UI; o projeto já está configurado.
- Negativas: só Android (iOS fica fora de âmbito); Compose exige aprender o modelo de estado declarativo.
- Impacto no plano de implementação: a fase inicial inclui a estrutura de navegação, o tema e o ecrã "Sobre" obrigatório.
