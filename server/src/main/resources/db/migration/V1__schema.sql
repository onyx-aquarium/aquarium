create table accounts (
  username varchar(32) primary key,
  password_hash text not null,
  demo boolean not null
);
create table topics (name text primary key);
insert into topics values ('коты'), ('еда'), ('природа'), ('город'), ('спорт'), ('техника');

create table posts (
  id bigint generated always as identity primary key,
  author text not null references accounts(username),
  caption varchar(280) not null,
  topic text not null references topics(name),
  second_topic text references topics(name),
  check (topic <> second_topic),
  source varchar(500) not null,
  license varchar(120) not null,
  photo uuid unique not null,
  thumbnail uuid unique not null,
  created_at timestamptz not null default clock_timestamp()
);
create index posts_chronology on posts(created_at desc, id desc);
