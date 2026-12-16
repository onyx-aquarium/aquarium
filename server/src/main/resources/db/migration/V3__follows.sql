-- База сама не даст подписаться дважды, на себя или на несуществующего автора.
create table follows (
  follower text not null references accounts(username) on delete cascade,
  author text not null references accounts(username) on delete cascade,
  primary key (follower, author),
  check (follower <> author)
);
-- Сначала автор, потом дата: свежие посты одного автора лежат подряд. id решает при одинаковом времени.
create index posts_by_author on posts(author, created_at desc, id desc);
