-- Modération (espace transverse) : signalements regroupés en dossiers, décisions des modérateurs,
-- suspension de comptes et masquage de projets.

-- identity : suspension temporaire (suspended_until renseigné) ou sans échéance (null).
alter table user_accounts
    add column suspended_until   timestamptz,
    add column suspension_reason varchar(500);

-- project : projet masqué par la modération (visible de son équipe seulement, qui ne peut pas le republier).
alter table projects
    add column moderation_hidden boolean not null default false;

-- Un dossier regroupe les signalements d'un même contenu tant qu'il est ouvert.
-- target_id référence un contenu d'un autre module SANS contrainte FK (modules indépendants côté
-- schéma) ; le titre et l'extrait conservent la preuve même si le contenu est supprimé ensuite.
create table moderation_cases (
    id                 uuid          primary key,
    target_type        varchar(20)   not null,
    target_id          uuid          not null,
    target_author_id   uuid,
    content_title      varchar(200),
    content_excerpt    varchar(1000),
    status             varchar(20)   not null default 'OPEN',
    report_count       integer       not null default 0,
    first_reported_at  timestamptz   not null,
    last_reported_at   timestamptz   not null,
    decided_by         uuid,
    decided_at         timestamptz,
    content_action     varchar(20),
    suspension         varchar(20),
    suspended_until    timestamptz,
    author_warned      boolean       not null default false,
    escalated          boolean       not null default false,
    decision_note      varchar(1000),
    version            bigint        not null default 0,
    constraint ck_moderation_cases_target check (target_type in
        ('QUESTION', 'ANSWER', 'QA_COMMENT', 'PROJECT', 'PROFILE')),
    constraint ck_moderation_cases_status check (status in ('OPEN', 'RESOLVED', 'DISMISSED')),
    constraint ck_moderation_cases_action check (content_action is null or content_action in
        ('DELETED', 'HIDDEN', 'RESTORED')),
    constraint ck_moderation_cases_suspension check (suspension is null or suspension in
        ('TEMPORARY', 'PERMANENT'))
);

-- Au plus un dossier ouvert par contenu.
create unique index uk_moderation_cases_open on moderation_cases (target_type, target_id) where status = 'OPEN';
create index idx_moderation_cases_queue on moderation_cases (status, report_count desc, last_reported_at desc);
create index idx_moderation_cases_author on moderation_cases (target_author_id, status);

create table moderation_reports (
    id          uuid          primary key,
    case_id     uuid          not null references moderation_cases (id) on delete cascade,
    reporter_id uuid          not null,
    reason      varchar(20)   not null,
    details     varchar(1000),
    created_at  timestamptz   not null,
    constraint uk_moderation_reports unique (case_id, reporter_id),
    constraint ck_moderation_reports_reason check (reason in
        ('SPAM', 'HARASSMENT', 'HATE', 'INAPPROPRIATE', 'MISINFORMATION', 'PLAGIARISM', 'OTHER'))
);

create index idx_moderation_reports_reporter on moderation_reports (reporter_id, created_at desc);
