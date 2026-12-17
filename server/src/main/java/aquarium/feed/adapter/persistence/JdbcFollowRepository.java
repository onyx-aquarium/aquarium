package aquarium.feed.adapter.persistence;

import aquarium.feed.FollowRepository;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcFollowRepository implements FollowRepository {
    private final JdbcClient db;
    JdbcFollowRepository(JdbcClient db) { this.db = db; }

    public List<String> authors(String follower) {
        return db.sql("select author from follows where follower=? order by author")
                .param(follower).query(String.class).list();
    }

    public boolean add(String follower, String author) {
        // Проверка автора и подписка используют один снимок данных.
        return db.sql("""
                with target as (select username from accounts where username = ?),
                added as (
                    insert into follows(follower, author)
                    select ?, username from target on conflict do nothing
                )
                select exists(select 1 from target)
                """).params(author, follower).query(Boolean.class).single();
    }

    public void remove(String follower, String author) {
        db.sql("delete from follows where follower=? and author=?").params(follower, author).update();
    }
}
