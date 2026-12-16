package aquarium.feed;

import aquarium.post.PostService.Post;
import java.util.List;

public interface FeedStrategy {
    record Item(Post post, String reason) {}
    record Page(String strategy, String version, List<Item> items, String next) {}
    Page page(String viewer, String cursor, int limit);
}
