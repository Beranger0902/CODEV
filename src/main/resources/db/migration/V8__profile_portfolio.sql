-- Portfolio du profil développeur (catalogue §2) : réalisations présentées par le membre.
-- codev_project_id référence un projet du module project SANS contrainte FK (modules indépendants
-- côté schéma) : l'appartenance est vérifiée à l'écriture, et la mention « vérifiée » recalculée à la lecture.

create table profile_portfolio_items (
    id               uuid          primary key,
    profile_id       uuid          not null references profiles (id) on delete cascade,
    title            varchar(100)  not null,
    kind             varchar(20)   not null,
    description      varchar(2000),
    role             varchar(100),
    repo_url         varchar(300),
    demo_url         varchar(300),
    started_on       date,
    ended_on         date,
    codev_project_id uuid,
    display_order    integer       not null default 0,
    created_at       timestamptz   not null,
    updated_at       timestamptz   not null,
    version          bigint        not null default 0,
    constraint ck_portfolio_kind check (kind in
        ('PERSONAL', 'ACADEMIC', 'PROFESSIONAL', 'OPEN_SOURCE', 'HACKATHON')),
    constraint ck_portfolio_dates check (ended_on is null or started_on is null or ended_on >= started_on)
);

create index idx_portfolio_items_profile on profile_portfolio_items (profile_id, display_order);

-- Un même projet CODEV ne figure qu'une fois dans un portfolio.
create unique index uk_portfolio_items_codev_project
    on profile_portfolio_items (profile_id, codev_project_id) where codev_project_id is not null;

create table profile_portfolio_technologies (
    item_id       uuid not null references profile_portfolio_items (id) on delete cascade,
    technology_id uuid not null,
    primary key (item_id, technology_id)
);
