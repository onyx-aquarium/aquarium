\set u random(1, 100000)
select p.id, p.author_id, p.caption, p.created_at from posts p where p.author_id in (select author_id from follows where follower_id = :u) order by p.created_at desc, p.id desc limit 10;
