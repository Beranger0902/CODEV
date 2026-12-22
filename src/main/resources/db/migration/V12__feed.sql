-- Tableau de bord, fil d'actualité et réseau (catalogue §3).
-- Les identifiants de comptes et de projets référencent d'autres modules SANS contrainte FK.

create table feed_posts (
    id                  uuid          primary key,
    author_id           uuid          not null,
    type                varchar(20)   not null,
    category            varchar(20)   not null default 'GENERAL',
    visibility          varchar(20)   not null default 'PUBLIC',
    status              varchar(20)   not null,
    body                varchar(5000),
    link_url            varchar(500),
    link_title          varchar(300),
    link_description    varchar(500),
    link_site_name      varchar(120),
    project_id          uuid,
    shared_post_id      uuid          references feed_posts (id) on delete set null,
    reaction_count      integer       not null default 0,
    comment_count       integer       not null default 0,
    share_count         integer       not null default 0,
    pinned_at           timestamptz,
    hidden_by_moderation boolean      not null default false,
    created_at          timestamptz   not null,
    published_at        timestamptz,
    edited_at           timestamptz,
    version             bigint        not null default 0,
    constraint ck_feed_posts_type check (type in ('TEXT', 'LINK', 'IMAGE', 'PROJECT', 'SHARE')),
    constraint ck_feed_posts_category check (category in
        ('GENERAL', 'SHOWCASE', 'RESOURCE', 'NEWS', 'CAREER', 'EVENT')),
    constraint ck_feed_posts_visibility check (visibility in ('PUBLIC', 'MEMBERS_ONLY')),
    constraint ck_feed_posts_status check (status in ('DRAFT', 'PUBLISHED')),
    constraint ck_feed_posts_published check (status = 'DRAFT' or published_at is not null)
);

-- Fil chronologique (chargement progressif par curseur sur published_at).
create index idx_feed_posts_timeline on feed_posts (published_at desc) where status = 'PUBLISHED';
create index idx_feed_posts_author on feed_posts (author_id, published_at desc);

create table feed_post_technologies (
    post_id       uuid not null references feed_posts (id) on delete cascade,
    technology_id uuid not null,
    primary key (post_id, technology_id)
);

-- Images téléversées avant la publication ; rattachées à un post, ou purgées si orphelines.
create table feed_post_images (
    id          uuid         primary key,
    uploader_id uuid         not null,
    post_id     uuid         references feed_posts (id) on delete cascade,
    storage_key varchar(80)  not null,
    position    integer      not null default 0,
    width       integer      not null,
    height      integer      not null,
    created_at  timestamptz  not null
);

create index idx_feed_post_images_post on feed_post_images (post_id, position);
create index idx_feed_post_images_orphans on feed_post_images (created_at) where post_id is null;

create table feed_comments (
    id         uuid          primary key,
    post_id    uuid          not null references feed_posts (id) on delete cascade,
    author_id  uuid          not null,
    parent_id  uuid          references feed_comments (id) on delete cascade,
    body       varchar(2000) not null,
    created_at timestamptz   not null,
    edited_at  timestamptz
);

create index idx_feed_comments_post on feed_comments (post_id, created_at);
create index idx_feed_comments_author on feed_comments (author_id);

create table feed_reactions (
    post_id    uuid        not null references feed_posts (id) on delete cascade,
    user_id    uuid        not null,
    type       varchar(20) not null,
    created_at timestamptz not null,
    primary key (post_id, user_id),
    constraint ck_feed_reactions_type check (type in ('LIKE', 'CELEBRATE', 'INSIGHTFUL', 'SUPPORT', 'CURIOUS'))
);

create index idx_feed_reactions_user on feed_reactions (user_id);

create table feed_bookmarks (
    user_id    uuid        not null,
    post_id    uuid        not null references feed_posts (id) on delete cascade,
    created_at timestamptz not null,
    primary key (user_id, post_id)
);

create index idx_feed_bookmarks_user on feed_bookmarks (user_id, created_at desc);

create table feed_follows (
    follower_id uuid        not null,
    followee_id uuid        not null,
    created_at  timestamptz not null,
    primary key (follower_id, followee_id),
    constraint ck_feed_follows_self check (follower_id <> followee_id)
);

create index idx_feed_follows_followee on feed_follows (followee_id, created_at desc);

-- Modération : publications et commentaires du fil deviennent signalables.
alter table moderation_cases drop constraint ck_moderation_cases_target;
alter table moderation_cases add constraint ck_moderation_cases_target check (target_type in
    ('QUESTION', 'ANSWER', 'QA_COMMENT', 'PROJECT', 'PROFILE', 'POST', 'POST_COMMENT'));
