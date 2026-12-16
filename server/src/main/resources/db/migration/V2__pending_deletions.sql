create table pending_deletions (
    photo uuid primary key,
    thumbnail uuid not null
);
