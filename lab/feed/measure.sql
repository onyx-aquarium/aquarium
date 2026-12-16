-- Сколько постов база прочитала на самом деле: складываем чтения таблицы posts по всему плану.
create or replace function pg_temp.rows_read(node json) returns numeric language sql as $$
  with recursive nodes(n) as (
    select node union all
    select child from nodes, json_array_elements(n->'Plans') child
  )
  select coalesce(sum(((n->>'Actual Rows')::numeric + coalesce((n->>'Rows Removed by Filter')::numeric, 0))
      * (n->>'Actual Loops')::numeric), 0)
  from nodes where n->>'Relation Name' = 'posts' and n->>'Node Type' like '%Scan'
$$;

-- Каждому читателю открываем ленту дважды: первый раз прогревает память, второй измеряем. Берём медиану.
create or replace function pg_temp.measure(query text, viewers text[]) returns table(read bigint, ms numeric)
language plpgsql as $$
declare viewer text; plan json; reads numeric[]; times numeric[]; sql text;
begin
  foreach viewer in array viewers loop
    sql := replace(replace(query, ':viewer', quote_literal(viewer)), ':limit', '10');
    execute sql;
    execute 'explain (analyze, format json) ' || sql into plan;
    reads := reads || pg_temp.rows_read(plan->0->'Plan');
    times := times || (plan->0->>'Execution Time')::numeric;
  end loop;
  return query select (percentile_cont(0.5) within group (order by r))::bigint,
      round((percentile_cont(0.5) within group (order by t))::numeric, 2) from unnest(reads, times) x(r, t);
end $$;

create or replace function pg_temp.feed(query text, viewer text) returns text language plpgsql as $$
declare ids text;
begin
  execute 'select string_agg(id::text, '','') from (' ||
      replace(replace(query, ':viewer', quote_literal(viewer)), ':limit', '10') || ') page' into ids;
  return ids;
end $$;
