# ADR-0016: Alojamento no Azure Container Apps, na fase final

- **Estado:** Aceite
- **Data:** 2027-01-01
- **Decisores:** Equipa FlowTask
- **Substitui:** [ADR-0004](0004-alojamento-render-e-neon.md)

## Contexto

O ADR-0004 escolheu o plano grátis do Render para o backend, com o deploy logo na Fase 1. Entretanto a equipa decidiu usar os créditos do Azure que já tem. O serviço no Render nunca chegou a ser publicado, por isso não há nada para migrar.

Ter o deploy na Fase 1 também fazia as fases seguintes dependerem de um serviço publicado, quando o backend corre todo no computador (`./gradlew bootRun`, com PostgreSQL em Docker).

Limites verificados em janeiro de 2027:

- **Azure Container Apps, plano de consumo:** por mês e por subscrição, são grátis 180 000 vCPU-segundos, 360 000 GiB-segundos e 2 milhões de pedidos ([faturação](https://learn.microsoft.com/en-us/azure/container-apps/billing)). Com 0,5 vCPU e 1 GiB, dá cerca de 100 horas de atividade. Com zero réplicas não há custo de computação.
- **Azure Container Registry:** as subscrições pagas com créditos grátis não podem construir imagens no Azure (ACR Tasks), o que também afeta o `az containerapp up --source` ([relatos](https://learn.microsoft.com/en-us/answers/questions/1684863/acr-tasks-requests-for-the-registry-are-not-permit)).
- **Neon, PostgreSQL grátis:** os limites do ADR-0004 mantêm-se, sem prazo de expiração.

## Opções consideradas

1. Manter o Render (ADR-0004).
2. Azure Container Apps para o backend e Neon para a base de dados.
3. Azure Container Apps para o backend e Azure Database for PostgreSQL para a base de dados.

## Decisão

- **Backend no Azure Container Apps** (plano de consumo), pago com os créditos do Azure, com o [`Dockerfile`](../../backend/Dockerfile) que já existe: 0,5 vCPU, 1 GiB, ingress externo na porta 8080 e health check em `/actuator/health`.
- **Base de dados no Neon**, como no ADR-0004: é grátis, não gasta créditos e não depende da subscrição do Azure.
- **Imagem construída no GitHub Actions** e guardada no GitHub Container Registry, por causa do limite do ACR Tasks.
- **Segredos** (base de dados, JWT, Groq, password de demonstração) nos *secrets* da Container App, nunca no repositório.
- **Réplicas:** mínimo 0 e máximo 1. Durante a avaliação e a defesa o mínimo passa a 1, para o backend não arrancar a frio.
- **O alojamento é a última etapa do desenvolvimento.** O deploy é a primeira tarefa da Fase 7 ([7.1]), porque o APK de release e a Google Play precisam do URL público. Até lá, nenhuma tarefa nem walkthrough depende do backend publicado: tudo se testa contra o backend local, no emulador e num telemóvel físico (`adb reverse`).

## Consequências

- Positivas: as Fases 2 a 6 não esperam por infraestrutura; 1 GiB de memória em vez de 512 MB; os créditos só começam a ser gastos no fim.
- Negativas / riscos:
  - Problemas de memória, arranque ou configuração só aparecem perto da entrega. Para os apanhar antes, a imagem corre no computador com os mesmos limites (ver [backend/README.md](../../backend/README.md#alojamento)).
  - Se os créditos acabarem ou expirarem, o backend para. É preciso um alerta de orçamento e confirmar o saldo antes da avaliação.
  - Com zero réplicas, o primeiro pedido espera pelo arranque do backend. Os timeouts de 60 segundos e a mensagem de carregamento da app continuam a fazer falta.
  - A subscrição pode não permitir todas as regiões. A região escolhe-se na tarefa de deploy, o mais perto possível do Neon (Frankfurt).
- Nos ADRs 0009 e 0014, onde se lê Render passa a ler-se Azure Container Apps.
- Impacto no plano de implementação: a tarefa [1.7] passa a [7.1] e as restantes tarefas da Fase 7 avançam um número; o `render.yaml` é removido; os walkthroughs passam a usar o backend local.
