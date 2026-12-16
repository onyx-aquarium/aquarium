"""Отчего простой запрос не успевает: соединения, диск или работа самой базы?"""
import sys; sys.argv = ['x']
from run import *
def reads():
    with connect() as db:
        return db.execute("select blks_read, blks_hit, blk_read_time from pg_stat_database where datname='lab'").fetchone()
out = []
with connect() as db:
    print(db.execute("select pg_size_pretty(pg_table_size('posts')), pg_size_pretty(pg_relation_size('posts_author')), current_setting('shared_buffers')").fetchone())
bench(PRIMARY, 4, 40, 'feed-simple.sql')
for rep in range(2):
    for c in (2, 4, 8, 16, 64):
        a = reads(); w = subprocess.Popen(['pgbench','-n','-M','prepared','-f','/lab/write.sql','-c','2','-R','12','-T','40',PRIMARY], stdout=-3, stderr=-3)
        r = bench(PRIMARY, c, 40, 'feed-simple.sql', ('-R', '120')); w.terminate(); w.wait(); time.sleep(1); b = reads()
        r |= {'rep': rep, 'read_per_feed': (b[0]-a[0])/r['n'], 'hit_per_feed': (b[1]-a[1])/r['n'], 'read_ms_per_feed': (b[2]-a[2])/r['n']}
        out.append(r); print(f"c={c} {r['tps']:.0f}/с p50={r['p50']:.1f} p95={r['p95']:.1f} мимо кеша={r['read_per_feed']:.0f} блоков, {r['read_ms_per_feed']:.1f} мс", flush=True)
save('target-check', out)
