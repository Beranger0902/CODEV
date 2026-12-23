-- Projets collaboratifs (catalogue §7) : disponibilités des rôles, livrables, invitations, espace de
-- discussion et documents de référence de l'équipe.

-- Disponibilité attendue pour un rôle (ex. « 5 h par semaine, soirs et week-ends »).
alter table project_roles add column commitment varchar(120);

create table project_deliverables (
    id            uuid          primary key,
    project_id    uuid          not null references projects (id) on delete cascade,
    title         varchar(150)  not null,
    url           varchar(500),
    description   varchar(1000),
    delivered_on  date,
    display_order integer       not null default 0
);

create index idx_project_deliverables_project on project_deliverables (project_id, display_order);

create table project_invitations (
    id           uuid          primary key,
    project_id   uuid          not null references projects (id) on delete cascade,
    inviter_id   uuid          not null,
    invitee_id   uuid          not null,
    role_id      uuid,
    message      varchar(1000),
    status       varchar(20)   not null,
    created_at   timestamptz   not null,
    responded_at timestamptz,
    constraint ck_project_invitations_status check (status in ('PENDING', 'ACCEPTED', 'DECLINED', 'REVOKED'))
);

create unique index uk_project_invitations_pending on project_invitations (project_id, invitee_id)
    where status = 'PENDING';
create index idx_project_invitations_invitee on project_invitations (invitee_id, status);

-- Espace de discussion réservé à l'équipe.
create table project_threads (
    id               uuid           primary key,
    project_id       uuid           not null references projects (id) on delete cascade,
    author_id        uuid           not null,
    title            varchar(200)   not null,
    body             varchar(10000),
    comment_count    integer        not null default 0,
    created_at       timestamptz    not null,
    last_activity_at timestamptz    not null,
    edited_at        timestamptz
);

create index idx_project_threads_project on project_threads (project_id, last_activity_at desc);

create table project_thread_comments (
    id         uuid          primary key,
    thread_id  uuid          not null references project_threads (id) on delete cascade,
    author_id  uuid          not null,
    body       varchar(4000) not null,
    created_at timestamptz   not null,
    edited_at  timestamptz
);

create index idx_project_thread_comments_thread on project_thread_comments (thread_id, created_at);

-- Documents de référence (liens) : cahier des charges, maquettes, guide de contribution, comptes rendus.
create table project_documents (
    id         uuid          primary key,
    project_id uuid          not null references projects (id) on delete cascade,
    title      varchar(150)  not null,
    url        varchar(500)  not null,
    kind       varchar(20)   not null,
    added_by   uuid          not null,
    created_at timestamptz   not null,
    constraint ck_project_documents_kind check (kind in
        ('SPEC', 'DESIGN', 'GUIDE', 'MEETING_NOTES', 'DECISION', 'OTHER'))
);

create index idx_project_documents_project on project_documents (project_id, created_at desc);
