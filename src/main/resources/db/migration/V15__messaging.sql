-- Messagerie privée entre membres (catalogue §9).
-- Une conversation relie deux membres ; participant_a < participant_b garantit l'unicité de la paire.
create table conversations (
    id              uuid        primary key,
    participant_a   uuid        not null,
    participant_b   uuid        not null,
    started_by      uuid        not null,
    created_at      timestamptz not null,
    last_message_at timestamptz not null,
    a_last_read_at  timestamptz,
    b_last_read_at  timestamptz,
    a_archived      boolean     not null default false,
    b_archived      boolean     not null default false,
    version         bigint      not null default 0,
    constraint uk_conversations_pair unique (participant_a, participant_b),
    constraint ck_conversations_order check (participant_a < participant_b)
);

create index idx_conversations_a on conversations (participant_a, last_message_at desc);
create index idx_conversations_b on conversations (participant_b, last_message_at desc);
create index idx_conversations_starter on conversations (started_by, created_at desc);

create table messages (
    id                    uuid          primary key,
    conversation_id       uuid          not null references conversations (id) on delete cascade,
    sender_id             uuid          not null,
    body                  varchar(4000) not null,
    link_url              varchar(500),
    project_id            uuid,
    created_at            timestamptz   not null,
    removed_by_moderation boolean       not null default false
);

create index idx_messages_conversation on messages (conversation_id, created_at desc);
create index idx_messages_sender on messages (sender_id, created_at desc);

-- Blocage : le membre bloqué ne peut plus écrire à celui qui l'a bloqué (et réciproquement).
create table user_blocks (
    blocker_id uuid        not null,
    blocked_id uuid        not null,
    created_at timestamptz not null,
    primary key (blocker_id, blocked_id),
    constraint ck_user_blocks_self check (blocker_id <> blocked_id)
);

alter table moderation_cases drop constraint ck_moderation_cases_target;
alter table moderation_cases add constraint ck_moderation_cases_target check (target_type in
    ('QUESTION', 'ANSWER', 'QA_COMMENT', 'PROJECT', 'PROFILE', 'POST', 'POST_COMMENT', 'MESSAGE'));
