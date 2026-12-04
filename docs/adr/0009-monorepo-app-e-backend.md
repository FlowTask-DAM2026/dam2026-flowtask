# ADR-0009: App e backend no mesmo repositório

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

A FlowTask tem dois projetos: a app Android (ADR-0002) e o backend Spring Boot (ADR-0003). As regras de DAM obrigam a usar o GitHub para mostrar a evolução do trabalho e o contributo de cada membro, e o repositório tem de ser público na entrega. O projeto Android já está na raiz do repositório.

## Opções consideradas

1. Um só repositório, com o backend numa pasta `backend/`.
2. Dois repositórios separados.
3. Um só repositório, com a app movida para `android/` e o backend em `backend/`.

## Decisão

Usamos **um só repositório**. O projeto Android **fica na raiz**, como está, e o backend vive em **`backend/`**, com o seu próprio build Gradle independente.

```
dam2026-flowtask/
├── app/                 # app Android (módulo :app)
├── backend/             # Spring Boot (build Gradle próprio, Dockerfile)
├── docs/
│   └── adr/             # decisões de arquitetura
├── build.gradle.kts     # build da app
└── settings.gradle.kts  # inclui só :app
```

O `backend/` **não** é incluído no `settings.gradle.kts` da raiz, para o Android Studio e o Gradle da app não o tentarem compilar. Abre-se em separado (por exemplo, no IntelliJ IDEA ou noutra janela do Android Studio).

## Consequências

- Positivas: histórico, issues e contributos num só sítio; o GitHub Projects liga issues da app e do backend ao mesmo repositório; alterações que tocam nos dois lados podem ir no mesmo pull request.
- Negativas: dois builds no mesmo repositório; o Render tem de ser configurado com `backend/` como diretório raiz.
- Impacto no plano de implementação: criar o esqueleto do backend em `backend/`; configurar o Render com o caminho correto; usar labels `app` e `backend` nas issues.
