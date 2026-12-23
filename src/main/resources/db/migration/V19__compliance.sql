-- Confidentialité et conformité (catalogue §21).

-- Âge minimal confirmé à l'inscription (règles pour les mineurs).
alter table user_accounts add column age_confirmed_at timestamptz;

-- Atteinte aux droits d'auteur, distincte du plagiat entre membres.
alter table moderation_reports drop constraint ck_moderation_reports_reason;
alter table moderation_reports add constraint ck_moderation_reports_reason check (reason in
    ('SPAM', 'HARASSMENT', 'HATE', 'INAPPROPRIATE', 'MISINFORMATION', 'PLAGIARISM', 'COPYRIGHT', 'OTHER'));

-- Licence sous laquelle le code d'un projet est publié (identifiant SPDX).
alter table projects add column license varchar(40);
