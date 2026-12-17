package aquarium.post.adapter.persistence;

import aquarium.post.Post;
import aquarium.post.PostDraft;
import aquarium.post.PostRepository;
import aquarium.media.MediaService.Images;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPostRepository implements PostRepository {
    private final JdbcClient db;
    private final String following;

    JdbcPostRepository(JdbcClient db, @Value("classpath:feed/following.sql") Resource following) throws IOException {
        this.db = db;
        this.following = following.getContentAsString(StandardCharsets.UTF_8);
    }

    public List<String> topics() {
        return db.sql("select name from topics order by name").query(String.class).list();
    }

    public Post insert(String author, PostDraft draft, Images images) {
        return db.sql("""
                insert into posts(author,caption,topic,second_topic,source,license,photo,thumbnail)
                values (?,?,?,?,?,?,?,?) returning *
                """).params(author, draft.caption(), draft.topics().getFirst(),
                        draft.topics().size() == 2 ? draft.topics().getLast() : null,
                        draft.source(), draft.license(), images.photo(), images.thumbnail())
                .query(this::map).single();
    }

    public Optional<Images> removeToPending(long id, String author) {
        return db.sql("""
                with removed as (
                    delete from posts where id=? and author=? returning photo,thumbnail
                )
                insert into pending_deletions select * from removed returning photo,thumbnail
                """).params(id, author).query(this::images).optional();
    }

    public List<Images> pending() {
        return db.sql("select photo,thumbnail from pending_deletions").query(this::images).list();
    }

    public void clearPending(UUID photo) {
        db.sql("delete from pending_deletions where photo=?").param(photo).update();
    }

    public List<Post> recent(Instant before, long id, int limit) {
        if (before == null)
            return db.sql("select * from posts order by created_at desc,id desc limit ?")
                    .param(limit).query(this::map).list();
        return db.sql("""
                select * from posts where (created_at,id) < (?,?)
                order by created_at desc,id desc limit ?
                """).params(Timestamp.from(before), id, limit).query(this::map).list();
    }

    /** Запрос лежит в feed/following.sql: его же выполняет замер из lab/feed. */
    public List<Post> following(String viewer, Instant before, long id, int limit) {
        var query = db.sql(before == null ? following
                        : following.replace("/* older */", "and (created_at,id) < (:before,:id)"))
                .param("viewer", viewer).param("limit", limit);
        if (before != null) query = query.param("before", Timestamp.from(before)).param("id", id);
        return query.query(this::map).list();
    }

    private Images images(ResultSet r, int index) throws SQLException {
        return new Images(r.getObject(1, UUID.class), r.getObject(2, UUID.class));
    }

    private Post map(ResultSet r, int index) throws SQLException {
        var first = r.getString("topic");
        var second = r.getString("second_topic");
        return new Post(r.getLong("id"), r.getString("author"), r.getString("caption"),
                second == null ? List.of(first) : List.of(first, second),
                r.getString("source"), r.getString("license"), r.getObject("photo", UUID.class),
                r.getObject("thumbnail", UUID.class), r.getTimestamp("created_at").toInstant());
    }
}
