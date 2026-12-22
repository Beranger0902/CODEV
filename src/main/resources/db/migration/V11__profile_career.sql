-- Profil développeur (catalogue §2) : photo, formation, expériences et certifications déclarées.

-- Photo facultative : clé dans le stockage de fichiers (jamais un chemin fourni par l'utilisateur).
alter table profiles
    add column avatar_key        varchar(80),
    add column avatar_updated_at timestamptz;

create table profile_education (
    id             uuid          primary key,
    profile_id     uuid          not null references profiles (id) on delete cascade,
    school         varchar(120)  not null,
    degree         varchar(120),
    field_of_study varchar(120),
    started_on     date,
    ended_on       date,
    description    varchar(1000),
    display_order  integer       not null default 0,
    constraint ck_profile_education_dates check (ended_on is null or started_on is null or ended_on >= started_on)
);

create index idx_profile_education_profile on profile_education (profile_id, display_order);

create table profile_experiences (
    id              uuid          primary key,
    profile_id      uuid          not null references profiles (id) on delete cascade,
    title           varchar(120)  not null,
    organization    varchar(120)  not null,
    location        varchar(120),
    employment_type varchar(20)   not null,
    started_on      date          not null,
    ended_on        date,
    description     varchar(2000),
    display_order   integer       not null default 0,
    constraint ck_profile_experiences_type check (employment_type in
        ('FULL_TIME', 'PART_TIME', 'INTERNSHIP', 'APPRENTICESHIP', 'FREELANCE', 'VOLUNTEER', 'OTHER')),
    constraint ck_profile_experiences_dates check (ended_on is null or ended_on >= started_on)
);

create index idx_profile_experiences_profile on profile_experiences (profile_id, display_order);

-- Certifications officielles DÉCLARÉES par le membre (la plateforme ne les vérifie pas : affichées comme telles).
create table profile_certifications (
    id             uuid          primary key,
    profile_id     uuid          not null references profiles (id) on delete cascade,
    name           varchar(150)  not null,
    issuer         varchar(120)  not null,
    issued_on      date,
    expires_on     date,
    credential_id  varchar(100),
    credential_url varchar(300),
    display_order  integer       not null default 0,
    constraint ck_profile_certifications_dates check (expires_on is null or issued_on is null or expires_on >= issued_on)
);

create index idx_profile_certifications_profile on profile_certifications (profile_id, display_order);
