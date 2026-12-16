package aquarium.post;

import aquarium.media.MediaService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PostService {
    public record Post(long id, String author, String caption, List<String> topics, String source,
                       String license, UUID photo, UUID thumbnail, Instant createdAt) {}

    private final JdbcClient db;
    private final MediaService media;
    private final String following;

    PostService(JdbcClient db, MediaService media,
            @Value("classpath:feed/following.sql") Resource following) throws IOException {
        this.db = db;
        this.following = following.getContentAsString(StandardCharsets.UTF_8);
        this.media = media;
    }

    List<String> topics() {
        return db.sql("select name from topics order by name").query(String.class).list();
    }

    Post create(String author, MultipartFile file, String caption, List<String> tags,
                String source, String license) throws IOException {
        if (caption.isBlank() || caption.length() > 280 || source.length() > 500 || license.length() > 120
                || tags.isEmpty() || tags.size() > 2 || new HashSet<>(tags).size() != tags.size()
                || !topics().containsAll(tags) || (caption + source + license).contains("\0"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var ids = media.save(file);
        try {
            return db.sql("""
                    insert into posts(author,caption,topic,second_topic,source,license,photo,thumbnail)
                    values (?,?,?,?,?,?,?,?) returning *
                    """).params(author, caption.strip(), tags.getFirst(), tags.size() == 2 ? tags.getLast() : null,
                            source.strip(), license.strip(), ids.photo(), ids.thumbnail())
                    .query(this::map).single();
        } catch (RuntimeException e) {
            try { media.delete(ids); } catch (IOException cleanup) { e.addSuppressed(cleanup); }
            throw e;
        }
    }

    void delete(long id, String author) throws IOException {
        // Запись на очистку должна пережить остановку между DELETE и удалением файлов.
        var images = db.sql("""
                with removed as (
                    delete from posts where id=? and author=? returning photo,thumbnail
                )
                insert into pending_deletions select * from removed returning photo,thumbnail
                """)
                .params(id, author).query((r, i) -> new MediaService.Images(
                        r.getObject(1, UUID.class), r.getObject(2, UUID.class)))
                .optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        cleanup(images);
    }

    @Scheduled(fixedDelay = 60000)
    void retryDeletions() throws IOException {
        var pending = db.sql("select photo,thumbnail from pending_deletions")
                .query((r,i) -> new MediaService.Images(r.getObject(1,UUID.class),r.getObject(2,UUID.class)))
                .list();
        for (var pair : pending) cleanup(pair);
    }

    private void cleanup(MediaService.Images images) throws IOException {
        media.delete(images);
        db.sql("delete from pending_deletions where photo=?").param(images.photo()).update();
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

    private Post map(ResultSet r, int index) throws SQLException {
        var first = r.getString("topic");
        var second = r.getString("second_topic");
        return new Post(r.getLong("id"), r.getString("author"), r.getString("caption"),
                second == null ? List.of(first) : List.of(first,second),
                r.getString("source"), r.getString("license"), r.getObject("photo", UUID.class),
                r.getObject("thumbnail", UUID.class), r.getTimestamp("created_at").toInstant());
    }
}
