package aquarium.feed;

import java.util.List;

public class FollowService {
    private final FollowRepository follows;
    public FollowService(FollowRepository follows) { this.follows = follows; }

    public List<String> list(String follower) { return follows.authors(follower); }

    public void follow(String follower, String author) {
        if (author.equals(follower)) throw new CannotFollowSelf();
        if (!follows.add(follower, author)) throw new AuthorNotFound();
    }

    public void unfollow(String follower, String author) { follows.remove(follower, author); }
}
