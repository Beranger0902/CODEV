-- Questions et réponses techniques (catalogue §4).
-- Références inter-modules (author_id, voter_id, closed_by, technology_id) sans FK : modules indépendants.
-- Les compteurs (score, answer_count, view_count) sont dénormalisés et modifiés par des UPDATE atomiques.

create table qa_questions (
    id                 uuid           primary key,
    author_id          uuid           not null,
    title              varchar(200)   not null,
    body               varchar(10000) not null,
    code_snippet       varchar(10000),
    error_message      varchar(5000),
    expected_result    varchar(1000),
    attempts           varchar(2000),
    status             varchar(20)    not null default 'OPEN',
    close_reason       varchar(300),
    closed_by          uuid,
    accepted_answer_id uuid,
    score              integer        not null default 0,
    answer_count       integer        not null default 0,
    view_count         bigint         not null default 0,
    last_activity_at   timestamptz    not null,
    created_at         timestamptz    not null,
    updated_at         timestamptz    not null,
    version            bigint         not null default 0,
    constraint ck_qa_questions_status check (status in ('OPEN', 'RESOLVED', 'CLOSED')),
    constraint ck_qa_questions_answer_count check (answer_count >= 0)
);

create index idx_qa_questions_created on qa_questions (created_at desc);
create index idx_qa_questions_author on qa_questions (author_id);
create index idx_qa_questions_unanswered on qa_questions (created_at desc) where answer_count = 0;

create table qa_question_technologies (
    question_id   uuid not null references qa_questions (id) on delete cascade,
    technology_id uuid not null,
    primary key (question_id, technology_id)
);

create index idx_qa_question_technologies_tech on qa_question_technologies (technology_id);

-- Mots-clés libres, normalisés en minuscules par l'application.
create table qa_question_tags (
    question_id uuid        not null references qa_questions (id) on delete cascade,
    tag         varchar(30) not null,
    primary key (question_id, tag)
);

create index idx_qa_question_tags_tag on qa_question_tags (tag);

create table qa_answers (
    id          uuid           primary key,
    question_id uuid           not null references qa_questions (id) on delete cascade,
    author_id   uuid           not null,
    body        varchar(10000) not null,
    source_url  varchar(300),
    score       integer        not null default 0,
    accepted    boolean        not null default false,
    created_at  timestamptz    not null,
    updated_at  timestamptz    not null,
    version     bigint         not null default 0
);

create index idx_qa_answers_question on qa_answers (question_id);
create index idx_qa_answers_author on qa_answers (author_id);

-- Au plus une solution acceptée par question.
create unique index uk_qa_answers_accepted on qa_answers (question_id) where accepted;

alter table qa_questions
    add constraint fk_qa_questions_accepted_answer
    foreign key (accepted_answer_id) references qa_answers (id) on delete set null;

-- Commentaires courts sur une question ou une réponse (demande de précision, remerciement…).
-- question_id permet de charger tous les commentaires d'une page en une requête.
create table qa_comments (
    id          uuid          primary key,
    question_id uuid          not null references qa_questions (id) on delete cascade,
    target_type varchar(10)   not null,
    target_id   uuid          not null,
    author_id   uuid          not null,
    body        varchar(1000) not null,
    created_at  timestamptz   not null,
    constraint ck_qa_comments_target check (target_type in ('QUESTION', 'ANSWER'))
);

create index idx_qa_comments_question on qa_comments (question_id);
create index idx_qa_comments_target on qa_comments (target_type, target_id);

-- Un vote (+1 ou -1) par membre et par contenu. On ne vote pas pour soi (contrôlé par le code).
create table qa_votes (
    id          uuid        primary key,
    question_id uuid        not null references qa_questions (id) on delete cascade,
    target_type varchar(10) not null,
    target_id   uuid        not null,
    voter_id    uuid        not null,
    direction   integer     not null,
    created_at  timestamptz not null,
    updated_at  timestamptz not null,
    version     bigint      not null default 0,
    constraint uk_qa_votes unique (target_type, target_id, voter_id),
    constraint ck_qa_votes_target check (target_type in ('QUESTION', 'ANSWER')),
    constraint ck_qa_votes_direction check (direction in (-1, 1))
);

create index idx_qa_votes_question_voter on qa_votes (question_id, voter_id);
