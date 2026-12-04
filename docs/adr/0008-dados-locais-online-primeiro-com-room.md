# ADR-0008: Dados locais com Room, numa abordagem online primeiro

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

As regras de DAM exigem guardar localmente os dados considerados necessários. A fonte de verdade dos dados é o backend (ADR-0003), que pode demorar a responder quando acorda (ADR-0004). O prazo é o início de janeiro de 2027.

## Opções consideradas

1. Online primeiro: o backend é a fonte de verdade e a base de dados local (Room) serve de cache para leitura.
2. Offline primeiro: tudo é criado localmente e sincronizado depois, com resolução de conflitos.
3. Sem base de dados local, apenas preferências.

## Decisão

Seguimos uma abordagem **online primeiro, com Room como cache local**.

- Os ecrãs leem sempre da base de dados Room (fonte única para a UI, com `Flow`).
- Ao abrir um ecrã ou puxar para atualizar, a app pede os dados ao backend e atualiza o Room.
- Criar, editar e apagar exige ligação: a operação vai primeiro ao backend e, se tiver sucesso, é refletida no Room. Sem rede, a app mostra uma mensagem clara e não perde o que o utilizador escreveu.
- Preferências e tokens ficam no DataStore (ADR-0007).
- No logout, a cache local é apagada.

## Consequências

- Positivas: cumpre a regra de guardar dados localmente; a app mostra os dados mesmo sem rede ou enquanto o backend acorda; não há conflitos de sincronização para resolver.
- Negativas: não é possível criar tarefas sem ligação; podem ser mostrados dados desatualizados até à próxima atualização.
- Impacto no plano de implementação: entidades e DAOs Room que espelham os DTOs do backend; repositórios que juntam a fonte remota e a local; estados de carregamento, erro e "sem ligação" em cada ecrã.
