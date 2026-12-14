-- Dados de exemplo: dois utilizadores de teste com boards, tarefas e eventos realistas, como pedem
-- as regras da UC. Só corre com o perfil demo (application-demo.yml).
--
-- É uma migração "repetível" do Flyway (R__): volta a correr quando este ficheiro, a password ou a
-- data de referência mudam. Ao repetir, os boards e os eventos dos utilizadores de teste voltam ao
-- estado inicial; os outros utilizadores não são tocados.
--
-- As datas são relativas à data de referência (DEMO_DATE ou, sem ela, o dia em que a migração
-- corre), para haver sempre eventos nas semanas seguintes.

-- crypt() e gen_salt('bf') criam hashes BCrypt, iguais aos do Spring Security (ADR-0007).
create extension if not exists pgcrypto;

-- A password e as datas de referência, usadas no resto do ficheiro; a tabela desaparece no fim.
create temporary table demo_settings on commit drop as
select password,
       day,
       -- Segunda-feira dessa semana, para uma reunião de trabalho não calhar a um domingo.
       date_trunc('week', day)::date as monday
from (select
          -- Texto entre $senha$ em vez de plicas, para a password poder ter qualquer carácter. O
          -- espaço, que o substr retira, separa esse $ do marcador lido pelo Flyway.
          substr($senha$ ${demo-password}$senha$, 2) as password,
          coalesce(nullif('${demo-date}', '')::date, (now() at time zone 'Europe/Lisbon')::date) as day) as reference;

do
$$
    begin
        if (select length(password) < 8 from demo_settings) then
            raise exception 'A DEMO_PASSWORD tem de ter pelo menos 8 caracteres.';
        end if;
    end
$$;

-- Se o utilizador já existir fica com o mesmo id e só muda a password.
insert into users (email, password_hash)
select demo.email, crypt(demo_settings.password, gen_salt('bf', 10))
from (values ('ana.martins@example.com'), ('rui.almeida@example.com')) as demo (email)
cross join demo_settings
on conflict (lower(email)) do update set email = excluded.email, password_hash = excluded.password_hash, updated_at = now();

delete from boards where user_id in (select id from users where email in ('ana.martins@example.com', 'rui.almeida@example.com'));
delete from events where user_id in (select id from users where email in ('ana.martins@example.com', 'rui.almeida@example.com'));

-- A API lista os boards e as tarefas pela data de criação, por isso ela é diferente em cada linha.
insert into boards (user_id, name, created_at, updated_at)
select users.id, demo.name, demo_settings.day - demo.days_ago, demo_settings.day - demo.days_ago
from (values
    ('ana.martins@example.com', 'Pessoal', 60),
    ('ana.martins@example.com', 'Universidade', 58),
    ('ana.martins@example.com', 'Projeto de DAM', 30),
    ('rui.almeida@example.com', 'Pessoal', 45),
    ('rui.almeida@example.com', 'Trabalho', 44),
    ('rui.almeida@example.com', 'Casa nova', 20)
) as demo (email, name, days_ago)
join users on users.email = demo.email
cross join demo_settings;

-- due_in: dias entre a data de referência e a data limite (negativo: já passou; null: sem data).
insert into tasks (board_id, title, description, priority, kanban_column, due_date, created_at, updated_at)
select boards.id, demo.title, demo.description, demo.priority, demo.kanban_column,
       demo_settings.day + demo.due_in, demo_settings.day - demo.days_ago, demo_settings.day - demo.days_ago
from (values
    ('ana.martins@example.com', 'Pessoal', 'Renovar o cartão de cidadão', 'Marcar no site do IRN. Levar o cartão antigo.', 'ALTA', 'A_FAZER', 12, 9),
    ('ana.martins@example.com', 'Pessoal', 'Comprar prenda para a Marta', 'Ela falou num livro de fotografia.', 'MEDIA', 'A_FAZER', 5, 7),
    ('ana.martins@example.com', 'Pessoal', 'Marcar consulta no dentista', null, 'BAIXA', 'EM_CURSO', null, 6),
    ('ana.martins@example.com', 'Pessoal', 'Pagar a mensalidade do ginásio', null, 'MEDIA', 'CONCLUIDO', -3, 10),
    ('ana.martins@example.com', 'Pessoal', 'Organizar as fotografias do verão', 'Copiar do telemóvel para o disco externo e apagar as repetidas.', 'BAIXA', 'A_FAZER', null, 5),

    ('ana.martins@example.com', 'Universidade', 'Estudar para o exame de Sistemas Operativos', 'Capítulos 4 a 7: escalonamento, memória virtual e sistemas de ficheiros. Refazer os exercícios das aulas práticas.', 'ALTA', 'EM_CURSO', 18, 14),
    ('ana.martins@example.com', 'Universidade', 'Entregar o relatório de Redes', 'Falta a parte das sub-redes e a conclusão.', 'ALTA', 'A_FAZER', 4, 12),
    ('ana.martins@example.com', 'Universidade', 'Resolver a ficha 6 de Estatística', null, 'MEDIA', 'A_FAZER', 8, 6),
    ('ana.martins@example.com', 'Universidade', 'Devolver os livros à biblioteca', 'São três e o prazo já foi renovado uma vez.', 'MEDIA', 'A_FAZER', -1, 15),
    ('ana.martins@example.com', 'Universidade', 'Inscrever-me nos exames', null, 'ALTA', 'CONCLUIDO', -6, 20),

    ('ana.martins@example.com', 'Projeto de DAM', 'Desenhar os ecrãs no papel', 'Lista de boards, board Kanban e calendário.', 'MEDIA', 'CONCLUIDO', -15, 28),
    ('ana.martins@example.com', 'Projeto de DAM', 'Ligar a app à API', 'Retrofit com o token em cada pedido.', 'ALTA', 'EM_CURSO', 6, 13),
    ('ana.martins@example.com', 'Projeto de DAM', 'Testar num telemóvel mais antigo', 'Pedir emprestado o do Tiago.', 'BAIXA', 'A_FAZER', 15, 8),
    ('ana.martins@example.com', 'Projeto de DAM', 'Escrever a introdução do relatório', null, 'MEDIA', 'A_FAZER', 20, 4),

    ('rui.almeida@example.com', 'Pessoal', 'Levar o carro à inspeção', 'Verificar antes as luzes e a pressão dos pneus.', 'ALTA', 'A_FAZER', 9, 11),
    ('rui.almeida@example.com', 'Pessoal', 'Planear as férias da Páscoa', 'Comparar preços para os Açores.', 'BAIXA', 'EM_CURSO', null, 8),
    ('rui.almeida@example.com', 'Pessoal', 'Renovar o seguro do carro', null, 'MEDIA', 'CONCLUIDO', -4, 16),

    ('rui.almeida@example.com', 'Trabalho', 'Preparar a apresentação para o cliente', 'Máximo de 10 diapositivos, com os resultados do trimestre.', 'ALTA', 'EM_CURSO', 3, 9),
    ('rui.almeida@example.com', 'Trabalho', 'Rever a proposta de orçamento', 'Confirmar os valores com a Sofia antes de enviar.', 'ALTA', 'A_FAZER', 7, 7),
    ('rui.almeida@example.com', 'Trabalho', 'Atualizar a lista de contactos', null, 'BAIXA', 'A_FAZER', null, 6),
    ('rui.almeida@example.com', 'Trabalho', 'Entregar as despesas do mês', 'Faltam os recibos da viagem ao Porto.', 'MEDIA', 'A_FAZER', -2, 12),
    ('rui.almeida@example.com', 'Trabalho', 'Enviar a ata da última reunião', null, 'MEDIA', 'CONCLUIDO', -7, 13),

    ('rui.almeida@example.com', 'Casa nova', 'Mudar o contrato da eletricidade', 'Levar a leitura do contador do dia da mudança.', 'ALTA', 'A_FAZER', 10, 15),
    ('rui.almeida@example.com', 'Casa nova', 'Pintar o quarto', 'Duas demãos de branco; comprar fita e plástico.', 'MEDIA', 'EM_CURSO', 14, 12),
    ('rui.almeida@example.com', 'Casa nova', 'Comprar candeeiros para a sala', null, 'BAIXA', 'A_FAZER', 25, 5),
    ('rui.almeida@example.com', 'Casa nova', 'Medir as janelas para os estores', 'Sala 1,60 m; quarto 1,20 m.', 'MEDIA', 'CONCLUIDO', null, 18)
) as demo (email, board, title, description, priority, kanban_column, due_in, days_ago)
join users on users.email = demo.email
join boards on boards.user_id = users.id and boards.name = demo.board
cross join demo_settings;

-- week: semanas depois da data de referência; weekday: 0 é segunda-feira e 6 é domingo.
insert into events (user_id, title, event_date, start_time, end_time, location, description)
select users.id, demo.title, demo_settings.monday + demo.week * 7 + demo.weekday,
       demo.start_time::time, demo.end_time::time, demo.location, demo.description
from (values
    ('ana.martins@example.com', 'Reunião do grupo de DAM', 0, 1, '17:30', '18:30', 'Biblioteca, sala 2', 'Dividir as tarefas da semana.'),
    ('ana.martins@example.com', 'Aula de ioga', 0, 3, '19:00', '20:00', 'Ginásio', null),
    ('ana.martins@example.com', 'Jantar de aniversário da Marta', 0, 5, '20:00', '23:00', 'Restaurante Taverna Antiqua', 'Levar a prenda.'),
    ('ana.martins@example.com', 'Reunião do grupo de DAM', 1, 1, '17:30', '18:30', 'Biblioteca, sala 2', null),
    ('ana.martins@example.com', 'Dúvidas de Sistemas Operativos', 1, 2, '11:00', '12:00', 'Gabinete do professor', 'Levar os exercícios de memória virtual.'),
    ('ana.martins@example.com', 'Consulta no dentista', 1, 4, '09:30', '10:15', 'Clínica do Centro', null),
    ('ana.martins@example.com', 'Exame de Sistemas Operativos', 2, 4, '14:00', '16:30', 'Auditório 1', 'Levar o cartão de estudante.'),
    ('ana.martins@example.com', 'Almoço de família', 2, 6, '13:00', '16:00', 'Casa dos avós', null),
    ('ana.martins@example.com', 'Apresentação do projeto de DAM', 3, 2, '10:00', '10:40', 'Sala B2.05', 'Ensaiar a demonstração na véspera.'),
    ('ana.martins@example.com', 'Concerto no Coliseu', 4, 5, '21:30', '23:30', 'Coliseu dos Recreios, Lisboa', 'Os bilhetes estão no email.'),

    ('rui.almeida@example.com', 'Reunião de equipa', 0, 0, '09:30', '10:30', 'Sala de reuniões', 'Ponto de situação semanal.'),
    ('rui.almeida@example.com', 'Apresentação ao cliente', 0, 3, '15:00', '16:30', 'Videochamada', 'Testar o som 10 minutos antes.'),
    ('rui.almeida@example.com', 'Futebol com os amigos', 0, 4, '20:30', '22:00', 'Pavilhão municipal', null),
    ('rui.almeida@example.com', 'Reunião de equipa', 1, 0, '09:30', '10:30', 'Sala de reuniões', 'Ponto de situação semanal.'),
    ('rui.almeida@example.com', 'Inspeção do carro', 1, 2, '08:30', '09:15', 'Centro de inspeções', 'Levar o documento único.'),
    ('rui.almeida@example.com', 'Entrega do sofá', 1, 5, '10:00', '12:00', 'Casa nova', 'O estafeta liga 30 minutos antes.'),
    ('rui.almeida@example.com', 'Reunião de equipa', 2, 0, '09:30', '10:30', 'Sala de reuniões', 'Ponto de situação semanal.'),
    ('rui.almeida@example.com', 'Formação em segurança no trabalho', 2, 3, '14:00', '17:00', 'Auditório da empresa', null),
    ('rui.almeida@example.com', 'Almoço com a Sofia', 3, 1, '12:30', '13:30', 'Mercado Municipal', 'Falar do orçamento do próximo trimestre.'),
    ('rui.almeida@example.com', 'Jantar de inauguração da casa', 4, 5, '19:30', '23:00', 'Casa nova', 'Somos doze.')
) as demo (email, title, week, weekday, start_time, end_time, location, description)
join users on users.email = demo.email
cross join demo_settings;
