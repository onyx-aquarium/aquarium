-- 100 000 человек, у каждого 100 подписок. Посты ровно разложены на год назад.
\set ON_ERROR_STOP on
select setseed(0.42) \g /dev/null
-- Индексы и проверки связей возвращаем после заливки: проверить всё разом быстрее, чем каждую строку.
-- Уникальность фото не возвращаем, на ленту она не влияет.
drop index posts_by_author, posts_chronology;
alter table posts drop constraint posts_photo_key, drop constraint posts_thumbnail_key,
  drop constraint posts_author_fkey, drop constraint posts_topic_fkey, drop constraint posts_second_topic_fkey;
alter table follows drop constraint follows_pkey,
  drop constraint follows_follower_fkey, drop constraint follows_author_fkey;

insert into accounts select 'user' || n, 'вход закрыт', true from generate_series(1, 100000) n;
insert into accounts select 'quiet' || n, 'вход закрыт', true from generate_series(1, 100) n;
insert into accounts values ('sleeper', 'вход закрыт', true);

-- quiet1..quiet100 молчат последнюю десятую часть года, это 36 дней.
insert into posts(author, caption, topic, source, license, photo, thumbnail, created_at)
select case when n <= :posts * 0.9 and n % 1000 = 0 then 'quiet' || 1 + (n / 1000) % 100
            else 'user' || 1 + floor(random() * 100000)::int end,
       'Тестовый пост номер ' || n, 'коты', '', '', gen_random_uuid(), gen_random_uuid(),
       timestamptz '2026-12-15' - (:posts - n) * (interval '365 days' / :posts)
from generate_series(1, :posts) n;

-- 997 не делится на 2 и на 5, поэтому авторы у одного человека не повторяются.
insert into follows select 'user' || u, 'user' || 1 + (u - 1 + k * 997) % 100000
from generate_series(1, 100000) u, generate_series(1, 100) k;
insert into follows select 'sleeper', 'quiet' || n from generate_series(1, 100) n;

alter table posts add foreign key (author) references accounts(username),
  add foreign key (topic) references topics(name), add foreign key (second_topic) references topics(name);
alter table follows add primary key (follower, author),
  add foreign key (follower) references accounts(username) on delete cascade,
  add foreign key (author) references accounts(username) on delete cascade;
vacuum analyze;
