"""Почему индекс по автору, а не по времени: одна лента у человека, чьи подписки давно молчат.

Все изменения идут в одной транзакции и откатываются, данные стенда остаются прежними.
Запуск: docker compose exec runner python3 /lab/quiet.py
"""
import json, statistics as st
from run import connect, save, rows_read, SIMPLE, PER_AUTHOR, AUTHOR_INDEX, TIME_INDEX, USERS

VIEWER, DAYS, REPEATS = USERS + 101, 30, 10

with connect() as db:
    db.autocommit = False
    before = db.execute('select count(*) from posts').fetchone()[0]
    newest = db.execute('select max(created_at) from posts').fetchone()[0]
    # 100 новых авторов по 100 постов, самый свежий вышел DAYS дней назад
    db.execute("insert into accounts select i, 'quiet' || i from generate_series(%s::int, %s::int) i", (USERS + 1, VIEWER))
    db.execute("""insert into posts(author_id, caption, created_at)
        select a, 'Тихий автор', %s::timestamptz - interval '1 day' * (%s + k) - interval '1 second' * (a - %s)
        from generate_series(%s::int, %s::int) a, generate_series(0, 99) k""", (newest, DAYS, USERS, USERS + 1, USERS + 100))
    db.execute('insert into follows select %s, a from generate_series(%s::int, %s::int) a', (VIEWER, USERS + 1, USERS + 100))
    people = {'обычные подписки': 9974, 'молчат 30 дней': VIEWER}
    result, answers = [], {}
    def measure(label, sql):
        for who, u in people.items():
            db.execute(sql, (u,)).fetchall()
            plans = [db.execute('explain (analyze, buffers, format json) ' + sql, (u,)).fetchone()[0][0] for _ in range(REPEATS)]
            ids = [r[0] for r in db.execute(sql, (u,)).fetchall()]
            assert answers.setdefault(who, ids) == ids and len(ids) == 10, 'Ленты разошлись'
            r = {'label': label, 'who': who, 'median_ms': st.median(p['Execution Time'] for p in plans),
                 'rows': st.median(rows_read(p['Plan']) for p in plans), 'plan': plans[0]}
            result.append(r); print(f"{label} | {who}: {r['median_ms']:.2f} мс, прочитано {r['rows']:,.0f}", flush=True)
    db.execute('drop index if exists posts_author, posts_time')
    db.execute(TIME_INDEX); db.execute('analyze posts'); db.execute('analyze follows')
    measure('индекс по времени', SIMPLE)
    db.execute('drop index posts_time'); db.execute(AUTHOR_INDEX); db.execute('analyze posts')
    measure('индекс по автору, простой запрос', SIMPLE)
    measure('индекс по автору, по 10 от каждого', PER_AUTHOR)
    db.rollback()
    assert db.execute('select count(*) from posts').fetchone()[0] == before
save('quiet', result)
