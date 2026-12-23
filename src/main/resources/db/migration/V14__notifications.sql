-- Centre de notifications (catalogue §9) : notifications internes, marquées lues, conservées en historique.
create table notifications (
    id           uuid          primary key,
    recipient_id uuid          not null,
    actor_id     uuid,
    type         varchar(40)   not null,
    title        varchar(200)  not null,
    message      varchar(500),
    link         varchar(300),
    created_at   timestamptz   not null,
    read_at      timestamptz
);

create index idx_notifications_recipient on notifications (recipient_id, created_at desc);
create index idx_notifications_unread on notifications (recipient_id) where read_at is null;

-- Rappels d'échéance (projets) : envoyés une seule fois par tâche et par jalon.
alter table tasks add column due_reminder_sent_at timestamptz;
alter table milestones add column due_reminder_sent_at timestamptz;
