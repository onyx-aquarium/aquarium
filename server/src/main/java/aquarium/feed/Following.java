package aquarium.feed;

import aquarium.post.PostService;

public final class Following implements FeedStrategy {
    private final PostService posts;
    public Following(PostService posts) { this.posts = posts; }

    public Page page(String viewer, String cursor, int limit) {
        var from = Cursor.parse(cursor);
        return Cursor.page("following", "Вы подписаны на автора",
                posts.following(viewer, from.before(), from.id(), limit + 1), limit);
    }
}
