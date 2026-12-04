# ADR-0003: Backend REST próprio em Spring Boot

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

As regras de DAM exigem a interação com uma API REST que recolha e/ou guarde e altere dados, autenticação quando se justifique e controlo de acesso dos utilizadores aos recursos. O uso de Firebase ou equivalente não é permitido. Uma API desenvolvida pelos alunos é aceite (não é avaliada), mas a base de dados deve ter conteúdos que pareçam reais.

A FlowTask precisa também de chamar uma API externa de transcrição de voz, cuja chave não deve ficar dentro da APK. O orçamento é zero.

## Opções consideradas

1. Usar apenas APIs de terceiros (por exemplo, Google Calendar para eventos), sem backend próprio.
2. Backend próprio em Ktor (Kotlin, leve).
3. Backend próprio em Spring Boot (Kotlin ou Java), com Spring Security e Spring Data.
4. Backend próprio em Node.js com Express.

## Decisão

Criamos um **backend REST próprio em Spring Boot 4.x**, escrito em Kotlin para partilhar a linguagem com a app.

O backend é responsável por:

- Utilizadores, autenticação e emissão de tokens (ver ADR-0007).
- Boards, tarefas e eventos de cada utilizador, com controlo de acesso por dono do recurso.
- Intermediar a transcrição de voz: recebe o áudio da app e reencaminha-o para a API externa (ver ADR-0005), guardando a chave apenas no servidor.
- Validação dos dados recebidos (Bean Validation) e respostas de erro uniformes.

Componentes principais: Spring Web, Spring Security (JWT e OAuth2 Resource Server), Spring Data JPA, Bean Validation e Flyway para migrações e dados de exemplo.

## Consequências

- Positivas: "não reinventar a roda", porque autenticação, validação e acesso a dados já vêm prontos; cumpre as regras de API REST, autenticação e controlo de acesso sem Firebase; as chaves das APIs externas ficam protegidas.
- Negativas: Spring Boot é mais pesado que Ktor; arranca mais devagar e usa mais memória, o que pesa no alojamento gratuito (ver ADR-0004); é um segundo projeto a manter.
- Impacto no plano de implementação: há uma fase própria para o backend (estrutura, base de dados, autenticação, CRUD, proxy de transcrição) que tem de estar pronta antes das funcionalidades da app que dependem dela. É preciso criar dados de exemplo realistas (seed) para a avaliação.
