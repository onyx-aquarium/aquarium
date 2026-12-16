"""Замеры для ролика о выборе базы. Каждый этап пишет сырой JSON в results/."""
import json, re, statistics as st, subprocess, sys, time
from pathlib import Path
import psycopg

OUT = Path('/lab/results')
USERS, POSTS, FOLLOWS = 100_000, 10_000_000, 100
PRIMARY = 'host=primary user=postgres dbname=lab'
REPLICA = 'host=replica user=postgres dbname=lab'
BOTH = 'host=primary,replica user=postgres dbname=lab load_balance_hosts=random'
AUTHOR_INDEX = 'create index posts_author on posts(author_id, created_at desc, id desc)'
TIME_INDEX = 'create index posts_time on posts(created_at desc, id desc)'
COLS = 'p.id, p.author_id, p.caption, p.created_at'
SIMPLE = f'''select {COLS} from posts p where p.author_id in
 (select author_id from follows where follower_id = %s) order by p.created_at desc, p.id desc limit 10'''
PER_AUTHOR = f'''select {COLS} from follows f cross join lateral (select * from posts
 where author_id = f.author_id order by created_at desc, id desc limit 10) p
 where f.follower_id = %s order by p.created_at desc, p.id desc limit 10'''

def connect(dsn=PRIMARY): return psycopg.connect(dsn, autocommit=True)
def save(name, data):
    (OUT / f'{name}.json').write_text(json.dumps(data, ensure_ascii=False, indent=1, default=str), 'utf-8')

def seed():
    with connect() as db:
        db.execute('drop table if exists likes, follows, posts, accounts')
        db.execute('''create table accounts(id int primary key, name text unique not null);
          create table posts(id bigint generated always as identity primary key,
            author_id int not null references accounts(id), caption text not null,
            created_at timestamptz not null default clock_timestamp());
          create table follows(follower_id int references accounts(id), author_id int references accounts(id),
            primary key(follower_id, author_id), check(follower_id <> author_id));
          create table likes(account_id int references accounts(id), post_id bigint references posts(id),
            primary key(account_id, post_id))''')
        t = time.time()
        db.execute('select setseed(0.42)')
        db.execute("insert into accounts select i, 'user' || i from generate_series(1, %s) i" % USERS)
        db.execute("""insert into posts(author_id, caption, created_at)
          select 1 + floor(random() * %d)::int, 'Сгенерированный пост номер ' || i,
          timestamptz '2026-12-15' - (%d - i) * interval '3 seconds' from generate_series(1, %d) i""" % (USERS, POSTS, POSTS))
        # Шаг 997 взаимно прост со 100 000: авторы у человека не повторяются и не совпадают с ним.
        db.execute(f"""insert into follows select u, 1 + (u - 1 + k * 997) % {USERS}
          from generate_series(1, {USERS}) u, generate_series(1, {FOLLOWS}) k""")
        db.execute('vacuum analyze')
        counts = {n: db.execute(f'select count(*) from {n}').fetchone()[0] for n in ('accounts', 'posts', 'follows')}
        size = db.execute("select pg_size_pretty(pg_database_size('lab'))").fetchone()[0]
        save('seed', {'counts': counts, 'size': size, 'seconds': time.time() - t,
                      'version': db.execute('select version()').fetchone()[0]})
        print(counts, size)

def relations():
    tries = [('пост от автора, которого нет', "insert into posts(author_id, caption) values (999999999, 'Привет')"),
             ('первый лайк', 'insert into likes values (1, 1)'),
             ('второй лайк того же человека', 'insert into likes values (1, 1)'),
             ('удалить автора, у которого есть посты', 'delete from accounts where id = (select author_id from posts where id = 1)')]
    log = []
    with connect() as db:
        db.execute('truncate likes')
        for what, sql in tries:
            try: db.execute(sql); result = 'принято'
            except psycopg.Error as e: result = f'{type(e).__name__}: {e.diag.message_primary}'
            log.append({'what': what, 'sql': sql, 'result': result}); print(what, '->', result)
    save('relations', log)

def rows_read(node):
    own = 0
    if 'Scan' in node['Node Type'] and node.get('Relation Name') == 'posts':
        own = (node['Actual Rows'] + node.get('Rows Removed by Filter', 0)) * node['Actual Loops']
    return own + sum(rows_read(c) for c in node.get('Plans', []))

def index():
    result = []
    with connect() as db:
        people = [1 + i * 9973 % USERS for i in range(1, 11)]
        def measure(label, sql):
            for u in people: db.execute(sql, (u,)).fetchall()
            runs = []
            for u in people:
                p = db.execute('explain (analyze, buffers, format json) ' + sql, (u,)).fetchone()[0][0]
                runs.append({'user': u, 'ms': p['Execution Time'], 'rows': rows_read(p['Plan']), 'plan': p})
            m, r = st.median(x['ms'] for x in runs), st.median(x['rows'] for x in runs)
            result.append({'label': label, 'sql': sql, 'median_ms': m, 'median_rows': r, 'runs': runs})
            print(f'{label}: {m:.2f} мс, прочитано постов {r:,.0f}')
        db.execute('drop index if exists posts_author, posts_time')
        measure('без индекса', SIMPLE)
        answers = [db.execute(SIMPLE, (u,)).fetchall() for u in people]
        db.execute(TIME_INDEX); db.execute('analyze posts'); measure('индекс по времени', SIMPLE)
        db.execute('drop index posts_time')
        t = time.time(); db.execute(AUTHOR_INDEX); built = time.time() - t
        db.execute('analyze posts'); measure('индекс по автору, простой запрос', SIMPLE)
        measure('индекс по автору, по 10 от каждого', PER_AUTHOR)
        same = answers == [db.execute(PER_AUTHOR, (u,)).fetchall() for u in people]
        assert same, 'Запросы вернули разные ленты'
    save('index', {'same_answers': same, 'index_build_seconds': built, 'variants': result})

def bench(dsn, clients, seconds=15, script='feed.sql', extra=()):
    log = f'/tmp/log{time.time_ns()}'
    out = subprocess.run(['pgbench', '-n', '-M', 'prepared', '-f', f'/lab/{script}', '-c', str(clients),
        '-j', str(min(clients, 8)), '-T', str(seconds), '-l', f'--log-prefix={log}', *extra, dsn],
        capture_output=True, text=True)
    lat = sorted(int(line.split()[2]) / 1000 for f in Path('/tmp').glob(Path(log).name + '*')
                 for line in f.read_text().splitlines())
    for f in Path('/tmp').glob(Path(log).name + '*'): f.unlink()
    if out.returncode: raise RuntimeError(out.stderr)
    return {'clients': clients, 'tps': float(re.search(r'tps = ([\d.]+)', out.stdout)[1]),
            'p50': lat[len(lat) // 2], 'p95': lat[int(len(lat) * .95)], 'n': len(lat), 'raw': out.stdout}

def synced():
    with connect() as p, connect(REPLICA) as r:
        target = p.execute('select pg_current_wal_lsn()').fetchone()[0]
        while not r.execute('select pg_last_wal_replay_lsn() >= %s::pg_lsn', (target,)).fetchone()[0]: time.sleep(.5)

def crowd():
    synced(); result = []
    for name, dsn in (('прогрев', PRIMARY), ('прогрев', REPLICA)): bench(dsn, 32, 20)
    for rep in range(3):
        for c in (1, 2, 4, 16, 64, 128, 256):
            for name, dsn in (('одна база', PRIMARY), ('база и копия', BOTH)):
                r = bench(dsn, c) | {'setup': name, 'rep': rep}; result.append(r)
                print(f"{name} c={c} {r['tps']:.0f}/с p50={r['p50']:.1f} p95={r['p95']:.1f}", flush=True)
        save('crowd', result)

def lag():
    synced(); result = []
    def probe(label, n=100):
        waits = []
        with connect() as p, connect(REPLICA) as r:
            for i in range(n):
                new = p.execute("insert into posts(author_id, caption) values (1, 'Мой новый пост') returning id").fetchone()[0]
                t = time.perf_counter(); polls = 0
                while not r.execute('select 1 from posts where id = %s', (new,)).fetchone(): polls += 1
                ms = (time.perf_counter() - t) * 1000
                replay = p.execute('select extract(epoch from replay_lag) * 1000 from pg_stat_replication').fetchone()[0]
                waits.append({'ms': ms, 'missed': polls, 'server_replay_ms': replay and float(replay)}); time.sleep(.05)
        v = sorted(w['ms'] for w in waits)
        row = {'label': label, 'p50': v[n // 2], 'p95': v[int(n * .95)], 'max': v[-1],
               'server_replay_p50': st.median(w['server_replay_ms'] or 0 for w in waits),
               'first_read_missed': sum(w['missed'] > 0 for w in waits), 'n': n, 'raw': waits}
        result.append(row); print({k: x for k, x in row.items() if k != 'raw'}, flush=True)
    probe('покой')
    for label, cmd in (('толпа читает копию', [REPLICA, 'feed.sql']), ('пишут на главную', [PRIMARY, 'write.sql'])):
        load = subprocess.Popen(['pgbench', '-n', '-M', 'prepared', '-f', f'/lab/{cmd[1]}', '-c', '64', '-j', '8', '-T', '60', cmd[0]],
                                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        time.sleep(3); probe(label); load.terminate(); load.wait(); synced()
    save('lag', result)

def target():
    """Открытая нагрузка: расписание не ждёт базу, очередь видна в задержке. Пул 8 соединений на 2 ядра."""
    result = []
    for label, script, indexed, reps in (('индекс, простой запрос', 'feed-simple.sql', True, 3),
            ('индекс, исправленный запрос', 'feed.sql', True, 3), ('без индекса', 'feed-simple.sql', False, 1)):
        with connect() as db:
            db.execute('drop index if exists posts_author')
            if indexed: db.execute(AUTHOR_INDEX)
            db.execute('vacuum analyze posts')
        bench(PRIMARY, 8, 30, script)
        for rep in range(reps):
            writer = subprocess.Popen(['pgbench', '-n', '-M', 'prepared', '-f', '/lab/write.sql', '-c', '2', '-R', '12', '-T', '40', PRIMARY],
                                      stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            for mode, extra, seconds in (('120/с', ('-R', '120'), 40), ('предел', (), 12)):
                r = bench(PRIMARY, 8, seconds, script, extra) | {'label': label, 'mode': mode, 'rep': rep}
                result.append(r)
                print(f"{label}, {mode}: {r['tps']:.1f}/с p50={r['p50']:.1f} p95={r['p95']:.1f} n={r['n']}", flush=True)
            writer.terminate(); writer.wait()
        save('target', result)
    with connect() as db: db.execute(AUTHOR_INDEX)

for step in sys.argv[1:]: print(f'== {step}', flush=True); globals()[step]()
