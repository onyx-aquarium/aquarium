#!/usr/bin/env bash
# Весь опыт из ролика: залить посты, измерить четыре варианта ленты, найти предел базы.
set -euo pipefail
sql() { psql -X -q -v ON_ERROR_STOP=1 "$@"; }
# Комментарии убираем: psql и pgbench ищут в тексте переменные.
query() { sed '/^--/d' "$1"; }
SIMPLE=$(query /lab/simple.sql)
FAST=$(query /app/feed/following.sql)

if [ "${1:-}" = plan ]; then
  for text in "$SIMPLE" "$FAST"; do
    text=${text//:viewer/\'user1\'}; text=${text//:limit/10}
    echo "$text"; echo
    # Как в ролике: остаётся только индекс «автор + дата». Откат возвращает второй на место.
    sql -At -c 'begin' -c 'drop index posts_chronology' -c "explain (analyze, buffers) $text" -c 'rollback'; echo
  done
  exit
fi

if [ "$(sql -Atc 'select posts from lab_ready' 2>/dev/null || true)" = "$POSTS" ]; then
  echo "Посты уже залиты: $POSTS"
else
  echo "Заливаю тестовые посты: $POSTS. Обычно это несколько минут."
  sql -c 'drop schema public cascade; create schema public;' 2>/dev/null
  for migration in $(ls /app/db/migration/*.sql | sort -V); do sql -f "$migration"; done
  sql -v posts="$POSTS" -f /lab/seed.sql
  sql -c "create table lab_ready as select $POSTS::bigint as posts"
fi

PEOPLE="(select array_agg('user' || 1 + n * 9973 % 100000) from generate_series(1, 10) n)"
measure() { # подпись, запрос, читатели
  sql -At -F '|' -v query="$2" -v label="$1" -f /lab/measure.sql -f - <<SQL |
-- Параллельные процессы отдают округлённое среднее, поэтому оставляем три значащие цифры.
select :'label', round(read, 2 - floor(log(read))::int), ms from pg_temp.measure(:'query', $3);
SQL
    while IFS='|' read -r label read ms; do printf '%s: прочитано около %s, %s мс\n' "$label" "$read" "$ms"; done
}
BY_AUTHOR='create index posts_by_author on posts(author, created_at desc, id desc)'
BY_TIME='create index posts_chronology on posts(created_at desc, id desc)'
limit() { # подпись, запрос: сколько лент в секунду база отдаёт без пауз, восемь соединений
  printf '\\set n random(1, 100000)\n\\set limit 10\n%s;\n' \
    "$(sed "s/:viewer/('user' || :n::text)/" <<<"$2")" >/tmp/feed.sql
  pgbench -n -c 8 -j 2 -T 5 -f /tmp/feed.sql >/dev/null 2>&1
  pgbench -n -c 8 -j 2 -T 15 -f /tmp/feed.sql 2>/dev/null |
    awk -v label="$1" '/^tps/ {printf "%s: %d лент в секунду\n", label, $3}'
}

echo; echo '== Одна лента, медиана десяти человек. Нужно 10 постов'
sql -c 'drop index if exists posts_by_author, posts_chronology' 2>/dev/null
measure 'без индекса' "$SIMPLE" "$PEOPLE"
sql -c "$BY_TIME" -c 'analyze posts'
measure 'индекс по дате' "$SIMPLE" "$PEOPLE"
measure 'индекс по дате, все авторы молчат 36 дней' "$SIMPLE" "array['sleeper']"
sql -c 'drop index posts_chronology' -c "$BY_AUTHOR" -c 'analyze posts'
measure 'индекс автор + дата' "$SIMPLE" "$PEOPLE"
measure 'по десять от каждого' "$FAST" "$PEOPLE"
measure 'по десять от каждого, все авторы молчат 36 дней' "$FAST" "array['sleeper']"
sql -At -v simple="$SIMPLE" -v fast="$FAST" -f /lab/measure.sql -f - <<SQL
select case when bool_and(pg_temp.feed(:'simple', v) = pg_temp.feed(:'fast', v))
  then 'Ленты совпали у всех ' || count(*) || ' человек'
  else 'ОШИБКА: ленты разные' end from unnest($PEOPLE || array['sleeper']) v;
SQL

echo; echo '== Предел базы на двух ядрах. Нужно 120 лент в секунду'
limit 'индекс автор + дата' "$SIMPLE"
limit 'по десять от каждого' "$FAST"

# Возвращаем индексы как в приложении.
sql -c "$BY_TIME"
echo; echo 'Готово. План одной ленты: docker compose run --rm lab plan'
