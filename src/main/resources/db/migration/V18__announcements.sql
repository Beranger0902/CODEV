-- Annonces de la plateforme (catalogue §18) : bandeau d'information, maintenance prévue, nouveautés.
create table announcements (
    id          uuid           primary key,
    title       varchar(150)   not null,
    body        varchar(2000),
    level       varchar(20)    not null,
    starts_at   timestamptz    not null,
    ends_at     timestamptz,
    created_by  uuid           not null,
    created_at  timestamptz    not null,
    updated_at  timestamptz    not null,
    constraint ck_announcements_level check (level in ('INFO', 'WARNING', 'MAINTENANCE')),
    constraint ck_announcements_period check (ends_at is null or ends_at > starts_at)
);

create index idx_announcements_period on announcements (starts_at, ends_at);
