\set a random(1, 100000)
insert into posts(author_id, caption) values (:a, 'Пост под нагрузкой');
