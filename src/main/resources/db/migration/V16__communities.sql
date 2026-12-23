-- Communautés et réseau thématique (catalogue §6).
-- Les identifiants de comptes, technologies et domaines référencent d'autres modules SANS contrainte FK.

create table communities (
    id                   uuid          primary key,
    slug                 varchar(80)   not null,
    name                 varchar(100)  not null,
    description          varchar(2000),
    rules                varchar(5000),
    kind                 varchar(20)   not null,
    parent_id            uuid          references communities (id) on delete set null,
    country_code         varchar(2),
    city                 varchar(80),
    institution          varchar(150),
    join_policy          varchar(20)   not null default 'OPEN',
    visibility           varchar(20)   not null default 'PUBLIC',
    owner_id             uuid          not null,
    member_count         integer       not null default 0,
    hidden_by_moderation boolean       not null default false,
    created_at           timestamptz   not null,
    updated_at           timestamptz   not null,
    version              bigint        not null default 0,
    constraint uk_communities_slug unique (slug),
    constraint ck_communities_kind check (kind in ('TOPIC', 'LOCAL_CHAPTER', 'INSTITUTION')),
    constraint ck_communities_join check (join_policy in ('OPEN', 'APPROVAL', 'INVITE_ONLY')),
    constraint ck_communities_visibility check (visibility in ('PUBLIC', 'PRIVATE'))
);

create index idx_communities_parent on communities (parent_id);
create index idx_communities_popular on communities (member_count desc);

create table community_technologies (
    community_id  uuid not null references communities (id) on delete cascade,
    technology_id uuid not null,
    primary key (community_id, technology_id)
);

create table community_domains (
    community_id uuid not null references communities (id) on delete cascade,
    domain_id    uuid not null,
    primary key (community_id, domain_id)
);

create table community_members (
    id           uuid        primary key,
    community_id uuid        not null references communities (id) on delete cascade,
    user_id      uuid        not null,
    role         varchar(20) not null,
    status       varchar(20) not null,
    joined_at    timestamptz not null,
    constraint uk_community_members unique (community_id, user_id),
    constraint ck_community_members_role check (role in ('OWNER', 'MODERATOR', 'MEMBER')),
    constraint ck_community_members_status check (status in ('ACTIVE', 'PENDING', 'BANNED'))
);

create index idx_community_members_user on community_members (user_id);

create table community_invitations (
    id           uuid        primary key,
    community_id uuid        not null references communities (id) on delete cascade,
    inviter_id   uuid        not null,
    invitee_id   uuid        not null,
    status       varchar(20) not null,
    created_at   timestamptz not null,
    responded_at timestamptz,
    constraint ck_community_invitations_status check (status in ('PENDING', 'ACCEPTED', 'DECLINED', 'REVOKED'))
);

create unique index uk_community_invitations_pending on community_invitations (community_id, invitee_id)
    where status = 'PENDING';
create index idx_community_invitations_invitee on community_invitations (invitee_id, status);

create table community_posts (
    id                   uuid          primary key,
    community_id         uuid          not null references communities (id) on delete cascade,
    author_id            uuid          not null,
    kind                 varchar(20)   not null,
    title                varchar(200)  not null,
    body                 varchar(10000),
    link_url             varchar(500),
    pinned_at            timestamptz,
    comment_count        integer       not null default 0,
    hidden_by_moderation boolean       not null default false,
    created_at           timestamptz   not null,
    edited_at            timestamptz,
    version              bigint        not null default 0,
    constraint ck_community_posts_kind check (kind in ('DISCUSSION', 'RESOURCE', 'ANNOUNCEMENT'))
);

create index idx_community_posts_feed on community_posts (community_id, created_at desc);
create index idx_community_posts_author on community_posts (author_id);

create table community_comments (
    id         uuid          primary key,
    post_id    uuid          not null references community_posts (id) on delete cascade,
    author_id  uuid          not null,
    body       varchar(2000) not null,
    created_at timestamptz   not null,
    edited_at  timestamptz
);

create index idx_community_comments_post on community_comments (post_id, created_at);
create index idx_community_comments_author on community_comments (author_id);

-- Modération déléguée : un dossier peut appartenir au périmètre d'une communauté (ses responsables le traitent).
alter table moderation_cases add column scope_id uuid;
create index idx_moderation_cases_scope on moderation_cases (scope_id, status) where scope_id is not null;

alter table moderation_cases drop constraint ck_moderation_cases_target;
alter table moderation_cases add constraint ck_moderation_cases_target check (target_type in
    ('QUESTION', 'ANSWER', 'QA_COMMENT', 'PROJECT', 'PROFILE', 'POST', 'POST_COMMENT', 'MESSAGE',
     'COMMUNITY', 'COMMUNITY_POST', 'COMMUNITY_COMMENT'));
