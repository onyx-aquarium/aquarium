\set u random(1, 100000)
select p.id, p.author_id, p.caption, p.created_at from follows f cross join lateral (select * from posts where author_id = f.author_id order by created_at desc, id desc limit 10) p where f.follower_id = :u order by p.created_at desc, p.id desc limit 10;
