package aquarium.feed;

import aquarium.post.PostService;

public final class Chronological implements FeedStrategy {
    private final PostService posts;
    public Chronological(PostService posts) { this.posts = posts; }

    public Page page(String viewer, String cursor, int limit) {
        var from = Cursor.parse(cursor);
        return Cursor.page("chronological", "По времени публикации",
                posts.recent(from.before(), from.id(), limit + 1), limit);
    }
}
