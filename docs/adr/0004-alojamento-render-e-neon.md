# ADR-0004: Alojamento gratuito no Render (backend) e Neon (PostgreSQL)

- **Estado:** Substituído por [ADR-0016](0016-alojamento-azure-container-apps.md)
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

O backend (ADR-0003) e a sua base de dados precisam de estar acessíveis pela Internet e disponíveis durante toda a fase de avaliação, que decorre depois da entrega no início de janeiro de 2027. O orçamento é zero, por isso só servem planos gratuitos, de preferência sem cartão de crédito.

Limites verificados em dezembro de 2026:

- **Render, web service grátis:** 512 MB de RAM, 750 horas por mês, adormece após 15 minutos sem pedidos e demora cerca de 1 minuto a acordar. Suporta deploy por Docker a partir do GitHub.
- **Render, PostgreSQL grátis:** expira 30 dias após a criação e é apagado depois de 14 dias de carência. Não serve para a avaliação.
- **Neon, PostgreSQL grátis:** 1 GB por projeto, 100 CU-hora por mês, suspende a computação após 5 minutos de inatividade e não tem prazo de expiração.
- Alternativas como Fly.io, Railway ou Google Cloud Run exigem cartão ou dão crédito apenas temporário.

## Opções consideradas

1. Render para o backend e a base de dados.
2. Render para o backend e Neon para a base de dados.
3. Fly.io, Railway ou Google Cloud Run.
4. Servidor local num computador da equipa.

## Decisão

Alojamos o **backend no Render (web service grátis, via Docker)** e a **base de dados PostgreSQL no Neon (plano grátis)**.

## Consequências

- Positivas: custo zero e sem cartão; deploy automático a partir do GitHub; a base de dados não expira antes da avaliação.
- Negativas / riscos:
  - O primeiro pedido depois de um período parado pode demorar cerca de 1 minuto (backend a acordar) mais alguns segundos (Neon a acordar). A app deve mostrar um estado de carregamento claro e usar timeouts generosos no primeiro pedido.
  - 512 MB de RAM é apertado para Spring Boot: é preciso limitar a memória da JVM (por exemplo, `-XX:MaxRAMPercentage=75`) e evitar dependências desnecessárias.
  - Antes da defesa convém "acordar" o backend com um pedido, para a demonstração não arrancar a frio.
- Impacto no plano de implementação: tarefas de Dockerfile, configuração do Render e do Neon, variáveis de ambiente (URL da base de dados, segredo JWT, chave da Groq) e um endpoint de saúde (`/actuator/health`).
