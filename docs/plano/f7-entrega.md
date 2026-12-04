# F7 · Entrega

- **Prazo:** 2027-01-06
- **ADRs:** ADR-0004, ADR-0014
- **Objetivo:** Assinatura, Google Play, APK, relatório e disponibilidade para a avaliação.

## T-50 · Assinatura e builds de release

Labels: `infra`, `entrega`

### Objetivo
Gerar a app assinada para a loja e para o e-learning.

### Tarefas
- [ ] Criar a keystore de upload e guardá-la fora do repositório (configuração em `local.properties`)
- [ ] Gerar `.aab` para a Google Play e `.apk` assinado
- [ ] Juntar a SHA-1 da chave de assinatura da Google Play no Google Cloud Console (login Google)

### Critérios de aceitação
- O APK de release instala e faz login (email e Google) num dispositivo real

### Depende de
- T-49 (Teste de ponta a ponta com a lista de regras da UC)

## T-51 · Publicação na Google Play

Labels: `infra`, `entrega`

### Objetivo
Publicar a app com a conta fornecida pelos docentes.

### Tarefas
- [ ] Ficha da loja em português: descrição, capturas, ícone
- [ ] Política de privacidade (o áudio é enviado para transcrição na Groq)
- [ ] Formulários de segurança dos dados e classificação de conteúdo
- [ ] Publicar na faixa indicada pelos docentes

### Critérios de aceitação
- A app está disponível na Google Play

### Depende de
- T-50 (Assinatura e builds de release)

## T-52 · Relatório PDF

Labels: `docs`, `entrega`

### Objetivo
Relatório assinado digitalmente por cada autor.

### Tarefas
- [ ] Dados da app, arquitetura (resumo dos ADRs) e funcionalidades
- [ ] Credenciais dos utilizadores de teste
- [ ] Assinatura digital de cada autor

### Critérios de aceitação
- O PDF está entregue no e-learning com o código e o APK

### Depende de
- T-14 (Dados de exemplo realistas e utilizadores de teste)
- T-49 (Teste de ponta a ponta com a lista de regras da UC)

## T-53 · Disponibilidade durante a avaliação

Labels: `infra`, `entrega`

### Objetivo
Garantir que o backend e os serviços estão sempre disponíveis para avaliação.

### Tarefas
- [ ] Confirmar que o Neon e a Groq continuam dentro dos limites grátis
- [ ] Acordar o backend antes da defesa
- [ ] Opcional: monitor gratuito (ex.: UptimeRobot) a chamar `/actuator/health`
- [ ] Tornar o repositório público

### Critérios de aceitação
- O backend responde no dia da defesa

### Depende de
- T-13 (Deploy no Render com base de dados no Neon)

## T-54 · Preparar a defesa

Labels: `docs`, `entrega`

### Objetivo
Preparar os 40 minutos de defesa, incluindo alterações de código ao vivo.

### Tarefas
- [ ] Lista de perguntas prováveis por ADR e respostas
- [ ] Cada membro sabe explicar a app e o backend, incluindo o parser
- [ ] Ensaio de uma pequena alteração ao vivo (ex.: nova palavra-chave no parser)

### Critérios de aceitação
- Os dois membros fizeram um ensaio completo

### Depende de
- T-49 (Teste de ponta a ponta com a lista de regras da UC)
