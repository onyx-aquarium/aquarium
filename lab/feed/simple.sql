-- Первая версия ленты: найти все посты моих авторов, отсортировать, оставить десять.
select p.* from posts p
where p.author in (select author from follows where follower = :viewer)
order by p.created_at desc, p.id desc limit :limit
