# FlowTask — Contexto do Projeto

## 1. Visão geral

A **FlowTask** é uma aplicação de produtividade que permite transformar comandos de voz em tarefas e eventos de forma rápida e intuitiva.

A ideia central é permitir que o utilizador organize o seu trabalho e compromissos através da fala, sem precisar de navegar manualmente pela aplicação para criar cada tarefa ou evento.

A aplicação utilizará o microfone do telemóvel para captar a voz do utilizador, transcrever o conteúdo falado e interpretar a intenção, identificando as informações necessárias para executar a ação pretendida.

## 2. Objetivo da aplicação

O principal objetivo da FlowTask é simplificar a gestão de tarefas, boards e compromissos através de uma interface orientada por voz.

O utilizador deverá conseguir, por exemplo:

- Criar tarefas através de comandos de voz.
- Definir em que board uma tarefa deverá ser inserida.
- Especificar o título e outras propriedades de uma tarefa.
- Criar e calendarizar eventos.
- Agendar reuniões.
- Organizar automaticamente as informações extraídas da fala.

## 3. Funcionalidade principal: voz para ações

A funcionalidade central da aplicação será a conversão de linguagem falada em ações concretas dentro da aplicação.

O fluxo conceptual será:

1. O utilizador inicia a captação de voz.
2. A aplicação capta o que está a ser dito.
3. O conteúdo é transcrito para texto.
4. A aplicação interpreta o texto e identifica palavras-chave e informações relevantes.
5. A intenção é convertida numa ação.
6. A ação é executada no respetivo board ou calendário.

A aplicação deverá conseguir distinguir entre diferentes intenções, como criar uma tarefa, adicionar uma tarefa a um board ou agendar um evento.

## 4. Reconhecimento de palavras-chave

A FlowTask deverá reconhecer determinadas palavras-chave que permitam ao utilizador especificar como e onde pretende organizar a informação.

**Identificação do board:**
- `board: Kanban`
- `board: calendario`

**Identificação do título:**
- `titulo: exemplo`

Estas expressões representam uma forma de estruturar os comandos de voz.

Exemplo: "Cria uma tarefa, board: Kanban, titulo: estudar arquitetura de software."

A aplicação deverá identificar:
- Ação: criar tarefa.
- Board de destino: Kanban.
- Título: estudar arquitetura de software.

Outro exemplo: "Agenda uma reunião para amanhã às 15 horas, titulo: reunião de equipa, board: calendario."

A aplicação deverá reconhecer que se trata de um evento e extrair as informações necessárias para o calendarizar.

As palavras-chave apresentadas são exemplos iniciais. A lista definitiva e as regras de interpretação serão definidas durante o desenvolvimento.

## 5. Boards e organização

A aplicação deverá disponibilizar diferentes formas de organizar informação:

- **Board Kanban:** organização de tarefas através de colunas e estados.
- **Board Calendário:** organização temporal de eventos, reuniões e compromissos.

O utilizador deverá conseguir indicar verbalmente o destino da informação, permitindo à aplicação encaminhar cada elemento para o local correto.

## 6. Integração obrigatória com uma API externa

A FlowTask deverá utilizar obrigatoriamente uma API externa.

Esta integração será um elemento fundamental da aplicação, especialmente no processamento da voz, transcrição e interpretação da linguagem natural.

A API externa deverá permitir suportar as funcionalidades necessárias para transformar o conteúdo falado em informações estruturadas e utilizáveis pela aplicação.

A escolha do serviço externo e das respetivas responsabilidades será definida durante a fase de planeamento técnico.

## 7. Princípios do produto

- **Simplicidade:** criar tarefas e eventos deve exigir o mínimo de esforço.
- **Rapidez:** a voz deverá permitir executar ações sem navegação desnecessária.
- **Automatização:** a aplicação deverá interpretar a intenção do utilizador e preencher as informações relevantes.
- **Organização:** cada tarefa ou evento deverá ser encaminhado para o board correto.
- **Flexibilidade:** deverá ser possível acrescentar novas palavras-chave, propriedades e tipos de ações.

## 8. Âmbito ainda por definir

- API externa a utilizar.
- Serviço responsável pela transcrição de voz.
- Serviço responsável pela interpretação dos comandos.
- Estrutura e propriedades das tarefas.
- Tipos de eventos e respetivas propriedades.
- Organização e personalização dos boards.
- Formato definitivo dos comandos de voz.
- Tratamento de comandos incompletos ou ambíguos.
- Confirmação das ações antes da sua execução.
- Gestão de datas, horas e lembretes.

---

**Nota:** Este documento representa a visão conceptual inicial da FlowTask. Não define decisões técnicas ou arquiteturais definitivas. Essas decisões deverão ser tomadas numa fase posterior do projeto.
