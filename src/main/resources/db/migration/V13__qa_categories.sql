-- Questions et réponses (catalogue §4) : catégorie de la question, distincte des mots-clés libres.
alter table qa_questions add column category varchar(20) not null default 'OTHER';
alter table qa_questions add constraint ck_qa_questions_category check (category in
    ('BUG', 'CONCEPT', 'DESIGN', 'BEST_PRACTICE', 'PERFORMANCE', 'SECURITY', 'TOOLING', 'OTHER'));

create index idx_qa_questions_category on qa_questions (category, created_at desc);
