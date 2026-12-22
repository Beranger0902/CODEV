-- Cycle de vie des comptes (catalogue §1) : modification, désactivation, suppression différée.

-- DELETED : compte anonymisé après le délai de grâce (les contributions publiques restent, sans identité).
alter table user_accounts drop constraint ck_user_accounts_status;
alter table user_accounts add constraint ck_user_accounts_status check (status in
    ('PENDING_VERIFICATION', 'ACTIVE', 'SUSPENDED', 'DEACTIVATED', 'DELETED'));

alter table user_accounts
    add column pending_email         varchar(254),
    add column username_changed_at   timestamptz,
    add column deactivated_at        timestamptz,
    add column deletion_scheduled_at timestamptz;

-- Purge périodique des suppressions arrivées à échéance.
create index idx_user_accounts_deletion on user_accounts (deletion_scheduled_at)
    where deletion_scheduled_at is not null;

-- Changement d'adresse : le lien de confirmation part sur la nouvelle adresse.
alter table one_time_tokens drop constraint ck_one_time_tokens_purpose;
alter table one_time_tokens add constraint ck_one_time_tokens_purpose check (purpose in
    ('EMAIL_VERIFICATION', 'PASSWORD_RESET', 'EMAIL_CHANGE'));
