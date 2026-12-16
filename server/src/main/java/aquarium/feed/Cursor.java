package aquarium.feed;

import aquarium.post.PostService.Post;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Место в ленте: последний показанный пост. Клиент передаёт его обратно без изменений. */
record Cursor(Instant before, long id) {
    static Cursor parse(String text) {
        if (text == null) return new Cursor(null, 0);
        try {
            var parts = new String(Base64.getUrlDecoder().decode(text), StandardCharsets.UTF_8).split("/", 2);
            if (parts.length != 2) throw new IllegalArgumentException();
            var before = Instant.parse(parts[0]);
            long id = Long.parseLong(parts[1]);
            if (id <= 0 || before.isBefore(Instant.EPOCH) || before.isAfter(Instant.parse("9999-12-31T23:59:59Z")))
                throw new IllegalArgumentException();
            return new Cursor(before, id);
        } catch (IllegalArgumentException | DateTimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, null, e);
        }
    }

    /** Строк приходит на одну больше страницы: так видно, есть ли продолжение. */
    static FeedStrategy.Page page(String strategy, String reason, List<Post> rows, int limit) {
        String next = null;
        if (rows.size() > limit) {
            var last = rows.get(limit - 1);
            next = Base64.getUrlEncoder().withoutPadding().encodeToString(
                    (last.createdAt() + "/" + last.id()).getBytes(StandardCharsets.UTF_8));
        }
        return new FeedStrategy.Page(strategy, "1", rows.stream().limit(limit)
                .map(p -> new FeedStrategy.Item(p, reason)).toList(), next);
    }
}
