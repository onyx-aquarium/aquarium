-- Лента подписок. Этот же файл выполняет замер в lab/feed.
-- На странице limit мест, поэтому от одного автора никогда не понадобится больше limit постов.
-- lateral берёт у каждого автора только его последние посты по индексу posts_by_author.
select p.* from follows f cross join lateral (
    select * from posts where author = f.author /* older */
    order by created_at desc, id desc limit :limit
) p
where f.follower = :viewer
order by p.created_at desc, p.id desc limit :limit
