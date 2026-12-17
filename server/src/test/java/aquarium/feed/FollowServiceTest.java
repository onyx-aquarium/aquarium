package aquarium.feed;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

/** Правила подписок без Spring и без базы. */
class FollowServiceTest {
    private static class Memory implements FollowRepository {
        final Set<String> accounts = Set.of("alice", "bob");
        final Set<List<String>> pairs = new TreeSet<>(Comparator.comparing(Object::toString));
        public List<String> authors(String follower) {
            return pairs.stream().filter(p -> p.get(0).equals(follower)).map(p -> p.get(1)).sorted().toList();
        }
        public boolean add(String follower, String author) {
            if (!accounts.contains(author)) return false;
            pairs.add(List.of(follower, author));
            return true;
        }
        public void remove(String follower, String author) { pairs.remove(List.of(follower, author)); }
    }

    private final Memory store = new Memory();
    private final FollowService follows = new FollowService(store);

    @Test void followingTwiceKeepsOneRow() {
        follows.follow("alice", "bob");
        follows.follow("alice", "bob");
        assertEquals(List.of("bob"), follows.list("alice"));
    }

    @Test void cannotFollowYourself() {
        assertThrows(CannotFollowSelf.class, () -> follows.follow("alice", "alice"));
    }

    @Test void cannotFollowSomeoneWhoDoesNotExist() {
        assertThrows(AuthorNotFound.class, () -> follows.follow("alice", "nobody"));
        assertTrue(follows.list("alice").isEmpty());
    }

    @Test void unfollowRemoves() {
        follows.follow("alice", "bob");
        follows.unfollow("alice", "bob");
        assertTrue(follows.list("alice").isEmpty());
    }
}
